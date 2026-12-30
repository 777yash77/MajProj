package com.playgrid.booking.application;

import com.playgrid.booking.domain.Booking;
import com.playgrid.booking.domain.BookingQuote;
import com.playgrid.booking.persistence.BookingQuoteRepository;
import com.playgrid.booking.persistence.BookingRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.outbox.OutboxService;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.venue.application.VenueAccessService;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.persistence.ResourceRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
    private final BookingQuoteRepository quoteRepo;
    private final BookingRepository bookingRepo;
    private final ResourceRepository resourceRepo;
    private final VenueAccessService venueAccess;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final OutboxService outbox;
    private final PlayGridProperties properties;
    private final Clock clock;
    private final com.playgrid.match.application.FixtureSchedule schedule;

    public BookingService(com.playgrid.match.application.FixtureSchedule schedule, BookingQuoteRepository quoteRepo, BookingRepository bookingRepo,
                          ResourceRepository resourceRepo, VenueAccessService venueAccess,
                          JdbcTemplate jdbc, AuditService audit, OutboxService outbox,
                          PlayGridProperties properties, Clock clock) {
        this.quoteRepo = quoteRepo;
        this.bookingRepo = bookingRepo;
        this.resourceRepo = resourceRepo;
        this.venueAccess = venueAccess;
        this.jdbc = jdbc;
        this.audit = audit;
        this.outbox = outbox;
        this.properties = properties;
        this.clock = clock;
        this.schedule = schedule;
    }

    @Transactional
    public BookingQuote createQuote(UUID userId, UUID resourceId, UUID sportFormatId, Instant startAt, Instant endAt) {
        if (!endAt.isAfter(startAt)) {
            throw ApiException.badRequest("INVALID_RANGE", "endAt must be strictly after startAt");
        }
        long minutes = Duration.between(startAt, endAt).toMinutes();
        if (minutes < 30 || minutes > 360 || !startAt.plusSeconds(minutes*60).equals(endAt)) {
            throw ApiException.badRequest("INVALID_DURATION", "Booking duration must be between 30 and 360 minutes");
        }
        Resource res = resourceRepo.findById(resourceId)
                .orElseThrow(() -> ApiException.notFound("RESOURCE_NOT_FOUND", "Resource not found"));
        Venue venue = venueAccess.requireVenue(res.getVenueId());
        if (!"APPROVED".equals(venue.getApprovalStatus())) {
            throw ApiException.conflict("VENUE_NOT_APPROVED", "Venue is not approved for bookings");
        }
        if (!res.isActive()) throw ApiException.conflict("INACTIVE_RESOURCE", "This resource is inactive.");
        if (sportFormatId!=null && jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM resource_sport_formats WHERE resource_id=?)
                   AND NOT EXISTS(SELECT 1 FROM resource_sport_formats WHERE resource_id=? AND sport_format_id=?)
                """,Boolean.class,resourceId,resourceId,sportFormatId))
            throw ApiException.badRequest("RESOURCE_SPORT","This resource is not available for this sport.");
        // Deterministic server-side pricing in integer paise (rounded to exact paise)
        long totalPaise = (res.getBasePricePerHourPaise() * minutes) / 60L;
        Instant now = clock.instant();
        String terms = JsonUtils.toJson(Map.ofEntries(
                Map.entry("venueId", venue.getId().toString()),
                Map.entry("venueName", venue.getName()),
                Map.entry("resourceId", res.getId().toString()),
                Map.entry("resourceName", res.getName()),
                Map.entry("pricePerHourPaise", res.getBasePricePerHourPaise()),
                Map.entry("durationMinutes", minutes),
                Map.entry("totalPaise", totalPaise),
                Map.entry("currency", "INR"),
                Map.entry("cancellationCutoffHours", res.getCancellationCutoffHours()),
                Map.entry("cancellationPolicy", res.getCancellationPolicyText()),
                Map.entry("paymentMode", properties.payment().mode())
        ));
        BookingQuote quote = new BookingQuote(resourceId, userId, sportFormatId, startAt, endAt,
                totalPaise, res.getCancellationCutoffHours(), terms, now.plusSeconds(15 * 60L), now);
        return quoteRepo.save(quote);
    }

    @Transactional
    public Booking createHoldFromQuote(UUID userId, UUID quoteId, UUID teamId, String bookingFlow,
                                       String idempotencyKey, String notes) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = bookingRepo.findByBookedByUserIdAndIdempotencyKey(userId, idempotencyKey.trim());
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        if (teamId!=null && jdbc.queryForList("""
                SELECT id FROM team_memberships WHERE team_id=? AND user_id=? AND status='ACTIVE'
                AND role IN ('ADMIN','CO_ADMIN','CAPTAIN') AND is_permanent FOR UPDATE
                """,teamId,userId).isEmpty()) throw ApiException.forbidden("TEAM_BOOKING","Only a team admin, co-admin, or captain can book for a team.");
        BookingQuote quote = quoteRepo.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("QUOTE_NOT_FOUND", "Quote not found"));
        if (!quote.getRequestedByUserId().equals(userId)) {
            throw ApiException.forbidden("QUOTE_ACCESS_DENIED", "Quote belongs to another user");
        }
        Instant now = clock.instant();
        if (!quote.getValidUntil().isAfter(now)) {
            throw ApiException.conflict("QUOTE_EXPIRED", "Quote has expired; request a new quote");
        }
        // Transactional row lock on ONLY this resource (unrelated resources are never locked).
        Resource resource = resourceRepo.findByIdForUpdate(quote.getResourceId())
                .orElseThrow(() -> ApiException.notFound("RESOURCE_NOT_FOUND", "Resource not found"));
        Venue lockedVenue = venueAccess.requireVenue(resource.getVenueId());
        if (!resource.isActive() || !"APPROVED".equals(lockedVenue.getApprovalStatus())) {
            throw ApiException.conflict("VENUE_UNAVAILABLE", "Venue or court was closed or deactivated after this quote was created");
        }
        // Proactively release any expired holds on this resource before checking conflicts
        releaseExpiredHoldsForResource(resource.getId(), now);

        // Explicit half-open [start, end) overlap check using a locking current read (FOR UPDATE)
        // inside the resource lock so InnoDB REPEATABLE READ never reads a stale snapshot.
        // Complemented by MySQL BEFORE INSERT/UPDATE triggers on booking_allocations.
        assertNoOverlap(resource.getId(), quote.getStartAt(), quote.getEndAt());

        String flow = (bookingFlow == null || bookingFlow.isBlank()) ? "DIRECT_PAYER" : bookingFlow.toUpperCase();
        if (!List.of("DIRECT_PAYER", "CONDITIONAL_SPLIT").contains(flow)) {
            throw ApiException.badRequest("INVALID_BOOKING_FLOW", "Flow must be DIRECT_PAYER or CONDITIONAL_SPLIT");
        }

        Instant holdExp = now.plus(Duration.ofMinutes(properties.booking().holdTtlMinutes()));
        Booking booking = new Booking(HashUtils.shortCode("PG-B"), resource.getVenueId(), resource.getId(),
                quote.getId(), userId, teamId, quote.getSportFormatId(), quote.getStartAt(), quote.getEndAt(),
                flow, "HOLD", quote.getTotalPaise(),
                (idempotencyKey == null || idempotencyKey.isBlank()) ? null : idempotencyKey.trim(),
                holdExp, notes, now);
        booking = bookingRepo.saveAndFlush(booking);

        // Insert half-open [start, end) allocation
        jdbc.update(
                "INSERT INTO booking_allocations (id, resource_id, booking_id, allocation_status, start_at, end_at, created_at) VALUES (?, ?, ?, 'HOLD', ?, ?, ?)",
                UUID.randomUUID(), resource.getId(), booking.getId(),
                java.sql.Timestamp.from(booking.getStartAt()),
                java.sql.Timestamp.from(booking.getEndAt()),
                java.sql.Timestamp.from(now)
        );

        // Create direct venue booking obligation (counts_as_venue_receipt = TRUE!)
        Venue venue = venueAccess.requireVenue(resource.getVenueId());
        if ("DIRECT_PAYER".equals(flow)) {
            jdbc.update(
                    "INSERT INTO payment_obligations (id, booking_id, obligation_type, mode, payer_user_id, payer_team_id, recipient_type, recipient_venue_id, amount_paise, purpose, status, counts_as_venue_receipt, due_at, idempotency_key, created_at, updated_at) " +
                    "VALUES (?, ?, 'VENUE_BOOKING', ?, ?, ?, 'VENUE', ?, ?, ?, 'OPEN', TRUE, ?, ?, ?, ?)",
                    UUID.randomUUID(), booking.getId(), properties.payment().mode(), userId, teamId, venue.getId(),
                    quote.getTotalPaise(), "Turf booking " + booking.getBookingRef() + " (" + resource.getName() + ")",
                    java.sql.Timestamp.from(holdExp), "venue-ob:" + booking.getId(),
                    java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
        }

        audit.record(userId, "BOOKING_HOLD_CREATED", "BOOKING", booking.getId(), venue.getId(), teamId,
                Map.of("ref", booking.getBookingRef(), "totalPaise", quote.getTotalPaise(), "flow", flow));
        outbox.enqueue("BOOKING_HOLD_CREATED", "BOOKING", booking.getId(), Map.of(
                "bookingId", booking.getId().toString(),
                "venueId", venue.getId().toString(),
                "ownerUserId", venue.getOwnerUserId().toString(),
                "bookingRef", booking.getBookingRef()
        ));
        return booking;
    }

    /** Owner/staff offline walk-in booking sharing the exact same resource allocation exclusion constraint. */
    @Transactional
    public Booking createOfflineWalkIn(UUID actorId, UUID venueId, UUID resourceId, Instant startAt, Instant endAt,
                                       long agreedTotalPaise, String customerNote, boolean markPaid) {
        venueAccess.requireBookingManager(venueId, actorId);
        if (!endAt.isAfter(startAt)) {
            throw ApiException.badRequest("INVALID_RANGE", "endAt must be after startAt");
        }
        if (agreedTotalPaise < 0) {
            throw ApiException.badRequest("INVALID_AMOUNT", "Agreed walk-in amount cannot be negative");
        }
        Resource resource = resourceRepo.findByIdForUpdate(resourceId)
                .orElseThrow(() -> ApiException.notFound("RESOURCE_NOT_FOUND", "Resource not found"));
        if (!resource.getVenueId().equals(venueId)) {
            throw ApiException.notFound("RESOURCE_NOT_FOUND", "Resource does not belong to this venue");
        }
        Instant now = clock.instant();
        releaseExpiredHoldsForResource(resourceId, now);
        assertNoOverlap(resourceId, startAt, endAt);
        String status = markPaid ? "CONFIRMED" : "AWAITING_CONFIRMATION";
        Booking b = new Booking(HashUtils.shortCode("PG-W"), venueId, resourceId, null, actorId, null, null,
                startAt, endAt, "OFFLINE_MANUAL", status, agreedTotalPaise, null, null, customerNote, now);
        if (markPaid) {
            b.transitionTo("CONFIRMED", actorId, "Walk-in paid offline", now);
            b.setPaymentSummaryStatus("SETTLED_OFFLINE", now);
        }
        b = bookingRepo.saveAndFlush(b);
        jdbc.update(
                "INSERT INTO booking_allocations (id, resource_id, booking_id, allocation_status, start_at, end_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), resourceId, b.getId(), status,
                java.sql.Timestamp.from(startAt), java.sql.Timestamp.from(endAt), java.sql.Timestamp.from(now)
        );
        jdbc.update(
                "INSERT INTO payment_obligations (id, booking_id, obligation_type, mode, payer_user_id, recipient_type, recipient_venue_id, amount_paise, claimed_paise, acknowledged_paise, purpose, status, counts_as_venue_receipt, idempotency_key, created_at, updated_at) " +
                "VALUES (?, ?, 'VENUE_BOOKING', 'TEST_MANUAL_DIRECT', ?, 'VENUE', ?, ?, ?, ?, ?, ?, TRUE, ?, ?, ?)",
                UUID.randomUUID(), b.getId(), actorId, venueId, agreedTotalPaise,
                markPaid ? agreedTotalPaise : 0L, markPaid ? agreedTotalPaise : 0L,
                "Walk-in booking " + b.getBookingRef(),
                markPaid ? "ACKNOWLEDGED" : "OPEN",
                "walkin-ob:" + b.getId(),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        audit.record(actorId, "WALK_IN_BOOKING_CREATED", "BOOKING", b.getId(), venueId, null,
                Map.of("ref", b.getBookingRef(), "amountPaise", agreedTotalPaise, "markPaid", markPaid));
        return b;
    }

    @Transactional
    public Booking confirmBooking(UUID actorId, UUID bookingId) {
        Booking b = requireBooking(bookingId);
        venueAccess.requireBookingManager(b.getVenueId(), actorId);
        Instant now = clock.instant();
        if ("HOLD".equals(b.getBookingStatus()) && b.getHoldExpiresAt() != null && !b.getHoldExpiresAt().isAfter(now)) {
            expireSingleHold(b, now);
            throw ApiException.conflict("HOLD_EXPIRED", "Hold expired before confirmation");
        }
        if ("CONDITIONAL_SPLIT".equals(b.getBookingFlow())) {
            Long ack = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(acknowledged_paise), 0) FROM payment_obligations WHERE booking_id = ? AND counts_as_venue_receipt = TRUE AND status <> 'CANCELLED'",
                    Long.class, bookingId);
            if (ack == null || ack < b.getQuotedTotalPaise()) {
                throw ApiException.conflict("CONDITIONAL_PAYMENT_INCOMPLETE",
                        "Conditional split booking requires full acknowledged venue amount before confirmation");
            }
        }
        b.transitionTo("CONFIRMED", actorId, null, now);
        bookingRepo.save(b);
        jdbc.update("UPDATE booking_allocations SET allocation_status = 'CONFIRMED' WHERE booking_id = ? AND allocation_status <> 'RELEASED'", bookingId);
        audit.record(actorId, "BOOKING_CONFIRMED", "BOOKING", b.getId(), b.getVenueId(), b.getTeamId(), Map.of("ref", b.getBookingRef()));
        outbox.enqueue("BOOKING_CONFIRMED", "BOOKING", b.getId(), Map.of(
                "bookingId", b.getId().toString(),
                "bookedByUserId", b.getBookedByUserId().toString(),
                "bookingRef", b.getBookingRef()
        ));
        return b;
    }

    @Transactional
    public Booking cancelBooking(UUID actorId, UUID bookingId, String reason) {
        Booking b = requireBooking(bookingId);
        boolean isOwnerOrStaff = false;
        try {
            venueAccess.requireBookingManager(b.getVenueId(), actorId);
            isOwnerOrStaff = true;
        } catch (ApiException ignored) {}
        if (!isOwnerOrStaff && !b.getBookedByUserId().equals(actorId)) {
            throw ApiException.forbidden("BOOKING_CANCEL_DENIED", "Only the booking creator or authorized venue staff can cancel");
        }
        Instant now = clock.instant();
        b.transitionTo("CANCELLED", actorId, reason != null && !reason.isBlank() ? reason : "Cancelled by user", now);
        bookingRepo.save(b);
        jdbc.update("UPDATE booking_allocations SET allocation_status = 'RELEASED', released_at = ? WHERE booking_id = ? AND allocation_status <> 'RELEASED'",
                java.sql.Timestamp.from(now), bookingId);
        // Cancel unstarted linked fixtures and notify participating team leaders so no match is silently orphaned.
        String cancelReason = b.getCancellationReason();
        List<UUID> affectedFixtures = jdbc.queryForList("""
                SELECT id FROM fixtures WHERE booking_id = ?
                  AND status IN ('DRAFT','OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START','SCHEDULED','CHECK_IN_OPEN')
                FOR UPDATE
                """, UUID.class, bookingId);
        if (!affectedFixtures.isEmpty()) {
            jdbc.update("""
                    UPDATE fixtures SET status = 'CANCELLED', updated_at = ?
                    WHERE booking_id = ?
                      AND status IN ('DRAFT','OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START','SCHEDULED','CHECK_IN_OPEN')
                    """, java.sql.Timestamp.from(now), bookingId);
            for (UUID fxId : affectedFixtures) {
                schedule.sync(fxId,"CANCELLED");
                List<UUID> reps = jdbc.queryForList("""
                        SELECT DISTINCT m.user_id FROM fixtures f
                        JOIN team_memberships m ON m.team_id IN (f.home_team_id, f.away_team_id)
                        WHERE f.id = ? AND m.status = 'ACTIVE' AND m.role IN ('ADMIN','CO_ADMIN','CAPTAIN')
                        """, UUID.class, fxId);
                for (UUID rep : reps) {
                    jdbc.update("""
                            INSERT INTO notifications (id, recipient_user_id, category, severity, title, body, action_link, reference_type, reference_id, simulated, produced_at, created_at)
                            VALUES (?, ?, 'MATCH', 'WARNING', 'Match cancelled — booking released', ?, ?, 'FIXTURE', ?, FALSE, ?, ?)
                            """, UUID.randomUUID(), rep, "Booking " + b.getBookingRef() + " was cancelled: " + cancelReason,
                            "/matches?id=" + fxId, fxId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
                }
            }
        }
        // Cancel purely OPEN (unclaimed) payment obligations linked to the cancelled booking.
        jdbc.update("UPDATE payment_obligations SET status = 'CANCELLED', updated_at = ? WHERE booking_id = ? AND status = 'OPEN' AND acknowledged_paise = 0 AND claimed_paise = 0",
                java.sql.Timestamp.from(now), bookingId);
        audit.record(actorId, "BOOKING_CANCELLED", "BOOKING", b.getId(), b.getVenueId(), b.getTeamId(),
                Map.of("ref", b.getBookingRef(), "reason", cancelReason, "cancelledFixtures", affectedFixtures.size()));
        return b;
    }

    @Transactional
    public int releaseAllExpiredHolds() {
        Instant now = clock.instant();
        List<Booking> expired = bookingRepo.findExpiredHolds(now);
        for (Booking b : expired) {
            expireSingleHold(b, now);
        }
        return expired.size();
    }

    @Scheduled(fixedDelayString = "${playgrid.booking.expiry-check-interval-ms:15000}")
    public void scheduledExpireHolds() {
        try {
            releaseAllExpiredHolds();
        } catch (Exception ignored) {
            // Avoid failing scheduler loop on transient startup timing
        }
    }

    public Booking requireBooking(UUID bookingId) {
        return bookingRepo.findById(bookingId).orElseThrow(() -> ApiException.notFound("BOOKING_NOT_FOUND", "Booking not found"));
    }

    public void requireBookingViewer(Booking b, UUID userId) {
        if (b.getBookedByUserId().equals(userId)) return;
        // Opponent team captain in a linked challenge/obligation may also view booking summary
        Integer linked = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_obligations WHERE booking_id = ? AND (payer_user_id = ? OR recipient_user_id = ?)",
                Integer.class, b.getId(), userId, userId);
        if (linked != null && linked > 0) return;
        venueAccess.requireBookingManager(b.getVenueId(), userId);
    }

    private void assertNoOverlap(UUID resourceId, Instant startAt, Instant endAt) {
        // Locking current read (FOR UPDATE) avoids InnoDB REPEATABLE READ stale snapshot reads.
        List<UUID> overlaps = jdbc.queryForList(
                "SELECT id FROM booking_allocations " +
                "WHERE resource_id = ? AND allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE') " +
                "AND start_at < ? AND end_at > ? LIMIT 1 FOR UPDATE",
                UUID.class, resourceId, java.sql.Timestamp.from(endAt), java.sql.Timestamp.from(startAt)
        );
        if (!overlaps.isEmpty()) {
            throw ApiException.conflict("SLOT_ALREADY_ALLOCATED",
                    "Selected time interval overlaps an existing booking, hold, or maintenance block");
        }
    }

    private void releaseExpiredHoldsForResource(UUID resourceId, Instant now) {
        List<UUID> expiredIds = jdbc.queryForList(
                "SELECT id FROM bookings WHERE resource_id = ? AND booking_status = 'HOLD' AND hold_expires_at <= ? FOR UPDATE",
                UUID.class, resourceId, java.sql.Timestamp.from(now));
        for (UUID id : expiredIds) {
            bookingRepo.findById(id).ifPresent(b -> expireSingleHold(b, now));
        }
    }

    private void expireSingleHold(Booking b, Instant now) {
        if (!"HOLD".equals(b.getBookingStatus())) return;
        b.transitionTo("EXPIRED", null, "Hold TTL expired", now);
        bookingRepo.save(b);
        jdbc.update("UPDATE booking_allocations SET allocation_status = 'RELEASED', released_at = ? WHERE booking_id = ? AND allocation_status <> 'RELEASED'",
                java.sql.Timestamp.from(now), b.getId());
    }
}
