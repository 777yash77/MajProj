package com.playgrid.payment.application;

import com.playgrid.booking.application.BookingService;
import com.playgrid.booking.domain.Booking;
import com.playgrid.booking.persistence.BookingRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.outbox.OutboxService;
import com.playgrid.venue.application.VenueAccessService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Direct UPI / Test-Manual payment coordination ledger.
 * IMPORTANT: PlayGrid does NOT hold user funds, debit bank accounts, take commissions, or execute real refunds.
 * Venue receipts (counts_as_venue_receipt=TRUE) and team-to-team share transfers (counts_as_venue_receipt=FALSE)
 * are strictly separated so income is never double-counted.
 */
@Service
public class PaymentService {
    private final JdbcTemplate jdbc;
    private final BookingService bookingService;
    private final BookingRepository bookingRepo;
    private final VenueAccessService venueAccess;
    private final AuditService audit;
    private final OutboxService outbox;
    private final Clock clock;

    public PaymentService(JdbcTemplate jdbc, BookingService bookingService, BookingRepository bookingRepo,
                          VenueAccessService venueAccess, AuditService audit, OutboxService outbox, Clock clock) {
        this.jdbc = jdbc;
        this.bookingService = bookingService;
        this.bookingRepo = bookingRepo;
        this.venueAccess = venueAccess;
        this.audit = audit;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public UUID createMatchShareObligation(UUID bookingId, UUID payerUserId, UUID payerTeamId,
                                           UUID recipientUserId, UUID recipientTeamId, long amountPaise,
                                           String purpose, Instant dueAt, String idempotencyKey) {
        var existing = jdbc.queryForList("SELECT id FROM payment_obligations WHERE idempotency_key = ?", UUID.class, idempotencyKey);
        if (!existing.isEmpty()) return existing.get(0);
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        // counts_as_venue_receipt is ALWAYS FALSE for match-share obligations!
        jdbc.update(
                "INSERT INTO payment_obligations (id, booking_id, obligation_type, mode, payer_user_id, payer_team_id, recipient_type, recipient_user_id, recipient_team_id, amount_paise, purpose, status, counts_as_venue_receipt, due_at, idempotency_key, created_at, updated_at) " +
                "VALUES (?, ?, 'MATCH_SHARE', 'TEST_MANUAL_DIRECT', ?, ?, 'TEAM', ?, ?, ?, ?, 'OPEN', FALSE, ?, ?, ?, ?)",
                id, bookingId, payerUserId, payerTeamId, recipientUserId, recipientTeamId,
                amountPaise, purpose, dueAt != null ? java.sql.Timestamp.from(dueAt) : null,
                idempotencyKey, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        appendLedger(bookingId, id, null, "OBLIGATION_CREATED", amountPaise, recipientUserId, false, purpose, now);
        return id;
    }

    @Transactional
    public Map<String, Object> submitEvidence(UUID actorId, UUID obligationId, long claimedAmountPaise,
                                              String method, String externalReference, String idempotencyKey) {
        if (claimedAmountPaise <= 0) {
            throw ApiException.badRequest("INVALID_AMOUNT", "Claimed amount must be positive");
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var dup = jdbc.queryForList("SELECT id FROM payment_evidence WHERE idempotency_key = ?", UUID.class, idempotencyKey.trim());
            if (!dup.isEmpty()) {
                return Map.of("evidenceId", dup.get(0), "duplicate", true);
            }
        }
        ObligationRow ob = requireObligationForUpdate(obligationId);
        if (!ob.payerUserId().equals(actorId)) {
            throw ApiException.forbidden("PAYMENT_SUBMIT_DENIED", "Only the payer may submit payment evidence for this obligation");
        }
        if ("ACKNOWLEDGED".equals(ob.status()) || "CANCELLED".equals(ob.status())) {
            throw ApiException.conflict("OBLIGATION_CLOSED", "Obligation is already closed (" + ob.status() + ")");
        }
        long remainingDue = ob.amountPaise() - ob.acknowledgedPaise();
        if (claimedAmountPaise > remainingDue) {
            throw ApiException.badRequest("AMOUNT_EXCEEDS_BALANCE",
                    "Claimed amount exceeds remaining due balance (" + remainingDue + " paise)");
        }
        Instant now = clock.instant();
        String normMethod = method == null ? "UPI_EXTERNAL" : method.toUpperCase();
        String label = "MOCK_TEST_ADAPTER".equals(normMethod) ? "TEST_SIMULATED" : "UNVERIFIED_CLAIM";
        UUID evId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO payment_evidence (id, obligation_id, submitted_by_user_id, claimed_amount_paise, method, external_reference, verification_label, status, idempotency_key, submitted_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'SUBMITTED', ?, ?)",
                evId, obligationId, actorId, claimedAmountPaise, normMethod, externalReference, label,
                (idempotencyKey == null || idempotencyKey.isBlank()) ? null : idempotencyKey.trim(),
                java.sql.Timestamp.from(now)
        );
        // NOTE: claimed amount increases; acknowledged amount does NOT increase until recipient manually confirms!
        long newClaimed = ob.claimedPaise() + claimedAmountPaise;
        String newStatus = ob.acknowledgedPaise() > 0 ? "PARTIALLY_ACKNOWLEDGED" : "CLAIMED";
        jdbc.update("UPDATE payment_obligations SET claimed_paise = ?, status = ?, updated_at = ? WHERE id = ?",
                newClaimed, newStatus, java.sql.Timestamp.from(now), obligationId);
        appendLedger(ob.bookingId(), obligationId, evId, "CLAIM_SUBMITTED", claimedAmountPaise, actorId,
                ob.countsAsVenueReceipt(), "Payment claim submitted (" + label + "); awaiting recipient confirmation", now);

        if (ob.countsAsVenueReceipt()) {
            jdbc.update("UPDATE bookings SET payment_summary_status = 'CLAIMED', booking_status = IF(booking_status = 'HOLD', 'AWAITING_CONFIRMATION', booking_status), updated_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), ob.bookingId());
            jdbc.update("UPDATE booking_allocations SET allocation_status = 'AWAITING_CONFIRMATION' WHERE booking_id = ? AND allocation_status = 'HOLD'",
                    ob.bookingId());
        }
        audit.record(actorId, "PAYMENT_EVIDENCE_SUBMITTED", "PAYMENT_OBLIGATION", obligationId,
                ob.recipientVenueId(), ob.recipientTeamId(),
                Map.of("claimedPaise", claimedAmountPaise, "label", label));
        return Map.of("evidenceId", evId, "status", "SUBMITTED", "verificationLabel", label, "acknowledgedPaise", ob.acknowledgedPaise());
    }

    @Transactional
    public Map<String, Object> acknowledgeEvidence(UUID actorId, UUID evidenceId, boolean accept, String note) {
        var rows = jdbc.query(
                "SELECT id, obligation_id, claimed_amount_paise, status FROM payment_evidence WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), SqlUuid.get(rs, "obligation_id"),
                        rs.getLong("claimed_amount_paise"), rs.getString("status")},
                evidenceId
        );
        if (rows.isEmpty()) throw ApiException.notFound("EVIDENCE_NOT_FOUND", "Payment evidence not found");
        UUID obId = (UUID) rows.get(0)[1];
        long amount = (Long) rows.get(0)[2];
        String evStatus = (String) rows.get(0)[3];
        if (!"SUBMITTED".equals(evStatus)) {
            return Map.of("evidenceId", evidenceId, "status", evStatus, "idempotent", true);
        }
        ObligationRow ob = requireObligationForUpdate(obId);
        authorizeRecipient(ob, actorId);
        Instant now = clock.instant();

        if (!accept) {
            jdbc.update("UPDATE payment_evidence SET status = 'REJECTED', verification_label = 'DISPUTED', acknowledged_by_user_id = ?, acknowledged_at = ?, review_note = ? WHERE id = ?",
                    actorId, java.sql.Timestamp.from(now), note, evidenceId);
            long newClaimed = Math.max(0L, ob.claimedPaise() - amount);
            String rejectedStatus = ob.acknowledgedPaise() > 0 ? "PARTIALLY_ACKNOWLEDGED" : "DISPUTED";
            jdbc.update("UPDATE payment_obligations SET claimed_paise = ?, status = ?, updated_at = ? WHERE id = ?",
                    newClaimed, rejectedStatus, java.sql.Timestamp.from(now), obId);
            if (ob.countsAsVenueReceipt()) {
                jdbc.update("UPDATE bookings SET payment_summary_status = ?, updated_at = ? WHERE id = ?",
                        rejectedStatus, java.sql.Timestamp.from(now), ob.bookingId());
            }
            jdbc.update("""
                    INSERT INTO notifications (id, recipient_user_id, category, severity, title, body, action_link, reference_type, reference_id, simulated, produced_at, created_at)
                    VALUES (?, ?, 'PAYMENT', 'WARNING', 'Payment claim not confirmed', ?, '/bookings', 'PAYMENT_OBLIGATION', ?, FALSE, ?, ?)
                    """, UUID.randomUUID(), ob.payerUserId(),
                    (note != null && !note.isBlank() ? note : "Recipient could not verify this claim. Review and submit a corrected reference if needed."),
                    obId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
            appendLedger(ob.bookingId(), obId, evidenceId, "DISPUTE_OPENED", amount, actorId, ob.countsAsVenueReceipt(),
                    note != null ? note : "Payment claim rejected by recipient", now);
            return Map.of("evidenceId", evidenceId, "status", "REJECTED", "obligationStatus", rejectedStatus, "claimedPaise", newClaimed);
        }

        jdbc.update("UPDATE payment_evidence SET status = 'ACKNOWLEDGED', verification_label = 'MANUAL_ACKNOWLEDGED', acknowledged_by_user_id = ?, acknowledged_at = ?, review_note = ? WHERE id = ?",
                actorId, java.sql.Timestamp.from(now), note, evidenceId);
        long newAck = Math.min(ob.amountPaise(), ob.acknowledgedPaise() + amount);
        String obStatus = newAck >= ob.amountPaise() ? "ACKNOWLEDGED" : "PARTIALLY_ACKNOWLEDGED";
        jdbc.update("UPDATE payment_obligations SET acknowledged_paise = ?, status = ?, updated_at = ? WHERE id = ?",
                newAck, obStatus, java.sql.Timestamp.from(now), obId);
        appendLedger(ob.bookingId(), obId, evidenceId, "ACKNOWLEDGED", amount, actorId, ob.countsAsVenueReceipt(),
                note != null ? note : "Direct payment manually acknowledged", now);

        if (ob.countsAsVenueReceipt()) {
            jdbc.update("UPDATE bookings SET payment_summary_status = ?, updated_at = ? WHERE id = ?",
                    obStatus, java.sql.Timestamp.from(now), ob.bookingId());
        }
        audit.record(actorId, "PAYMENT_ACKNOWLEDGED", "PAYMENT_OBLIGATION", obId,
                ob.recipientVenueId(), ob.recipientTeamId(),
                Map.of("amountPaise", amount, "countsAsVenueReceipt", ob.countsAsVenueReceipt(), "newStatus", obStatus));
        outbox.enqueue("PAYMENT_ACKNOWLEDGED", "PAYMENT_OBLIGATION", obId, Map.of(
                "bookingId", ob.bookingId().toString(),
                "payerUserId", ob.payerUserId().toString(),
                "amountPaise", amount,
                "status", obStatus
        ));
        return Map.of("evidenceId", evidenceId, "status", "ACKNOWLEDGED", "obligationStatus", obStatus,
                "acknowledgedPaise", newAck, "countsAsVenueReceipt", ob.countsAsVenueReceipt());
    }

    @Transactional
    public Map<String, Object> raiseDispute(UUID actorId, UUID obligationId, String reason) {
        ObligationRow ob = requireObligationForUpdate(obligationId);
        if ("CANCELLED".equals(ob.status())) {
            throw ApiException.conflict("OBLIGATION_CLOSED", "Cancelled obligations cannot be disputed.");
        }
        boolean isPayer = ob.payerUserId().equals(actorId);
        if (!isPayer) {
            authorizeRecipient(ob, actorId);
        }
        Integer openCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_disputes WHERE obligation_id = ? AND status = 'OPEN'",
                Integer.class, obligationId);
        if (openCount != null && openCount > 0) {
            throw ApiException.conflict("DISPUTE_ALREADY_OPEN", "An open dispute already exists for this payment obligation.");
        }
        Instant now = clock.instant();
        UUID dispId = UUID.randomUUID();
        jdbc.update("INSERT INTO payment_disputes (id, obligation_id, raised_by_user_id, reason, status, created_at) VALUES (?, ?, ?, ?, 'OPEN', ?)",
                dispId, obligationId, actorId, reason, java.sql.Timestamp.from(now));
        jdbc.update("UPDATE payment_obligations SET status = 'DISPUTED', updated_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now), obligationId);
        appendLedger(ob.bookingId(), obligationId, null, "DISPUTE_OPENED", ob.amountPaise(), actorId, ob.countsAsVenueReceipt(), reason, now);
        audit.record(actorId, "PAYMENT_DISPUTED", "PAYMENT_OBLIGATION", obligationId, ob.recipientVenueId(), ob.recipientTeamId(), Map.of("reason", reason));
        return Map.of("disputeId", dispId, "status", "DISPUTED");
    }

    /** Records an external manual refund acknowledgement — PlayGrid never executes real bank/UPI refunds. */
    @Transactional
    public Map<String, Object> recordManualRefund(UUID actorId, UUID obligationId, long amountPaise, String referenceNote) {
        ObligationRow ob = requireObligationForUpdate(obligationId);
        authorizeRecipient(ob, actorId);
        if (amountPaise <= 0 || amountPaise > ob.acknowledgedPaise()) {
            throw ApiException.badRequest("INVALID_REFUND_AMOUNT", "Manual refund record cannot exceed acknowledged amount");
        }
        Instant now = clock.instant();
        appendLedger(ob.bookingId(), obligationId, null, "MANUAL_REFUND_ACKNOWLEDGED", -amountPaise, actorId,
                ob.countsAsVenueReceipt(), "External manual refund record (no automated transfer): " + referenceNote, now);
        audit.record(actorId, "MANUAL_REFUND_RECORDED", "PAYMENT_OBLIGATION", obligationId,
                ob.recipientVenueId(), ob.recipientTeamId(), Map.of("amountPaise", amountPaise, "note", referenceNote));
        return Map.of("status", "MANUAL_REFUND_RECORDED", "amountPaise", amountPaise);
    }

    public Map<String, Object> bookingPaymentSummary(UUID actorId, UUID bookingId) {
        Booking b = bookingService.requireBooking(bookingId);
        bookingService.requireBookingViewer(b, actorId);
        // Never expose external_reference (UTR) to uninvolved viewers; mask slightly for non-parties.
        var obligations = jdbc.query(
                "SELECT id, obligation_type, mode, payer_user_id, recipient_type, recipient_venue_id, recipient_user_id, amount_paise, claimed_paise, acknowledged_paise, purpose, status, counts_as_venue_receipt, due_at " +
                "FROM payment_obligations WHERE booking_id = ? ORDER BY created_at",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("obligationType", rs.getString("obligation_type")),
                        Map.entry("mode", rs.getString("mode")),
                        Map.entry("payerUserId", SqlUuid.get(rs, "payer_user_id")),
                        Map.entry("recipientType", rs.getString("recipient_type")),
                        Map.entry("amountPaise", rs.getLong("amount_paise")),
                        Map.entry("claimedPaise", rs.getLong("claimed_paise")),
                        Map.entry("acknowledgedPaise", rs.getLong("acknowledged_paise")),
                        Map.entry("purpose", rs.getString("purpose")),
                        Map.entry("status", rs.getString("status")),
                        Map.entry("countsAsVenueReceipt", rs.getBoolean("counts_as_venue_receipt"))
                ),
                bookingId
        );
        Long venueReceived = jdbc.queryForObject(
                "SELECT COALESCE(SUM(acknowledged_paise), 0) FROM payment_obligations WHERE booking_id = ? AND counts_as_venue_receipt = TRUE",
                Long.class, bookingId);
        Long shareSettled = jdbc.queryForObject(
                "SELECT COALESCE(SUM(acknowledged_paise), 0) FROM payment_obligations WHERE booking_id = ? AND counts_as_venue_receipt = FALSE",
                Long.class, bookingId);
        var pending = jdbc.query("""
                SELECT e.id, e.claimed_amount_paise, e.external_reference, o.purpose, o.recipient_venue_id,
                       o.recipient_user_id, o.recipient_type
                  FROM payment_evidence e JOIN payment_obligations o ON o.id = e.obligation_id
                 WHERE o.booking_id = ? AND e.status = 'SUBMITTED'
                """, (rs, i) -> {
            if ("VENUE".equals(rs.getString("recipient_type"))) {
                try {
                    venueAccess.requireBookingManager(SqlUuid.get(rs, "recipient_venue_id"), actorId);
                } catch (ApiException denied) {
                    return null;
                }
            } else if (!actorId.equals(SqlUuid.get(rs, "recipient_user_id"))) {
                return null;
            }
            return Map.of("id", SqlUuid.get(rs, "id"), "purpose", rs.getString("purpose"),
                    "reference", java.util.Objects.toString(rs.getString("external_reference"), ""),
                    "amountPaise", rs.getLong("claimed_amount_paise"));
        }, bookingId).stream().filter(java.util.Objects::nonNull).toList();
        return Map.of(
                "pendingReview", pending,
                "bookingId", bookingId,
                "bookingRef" , b.getBookingRef(),
                "quotedTotalPaise", b.getQuotedTotalPaise(),
                "venueAcknowledgedReceiptPaise", venueReceived == null ? 0L : venueReceived,
                "teamShareSettledPaise", shareSettled == null ? 0L : shareSettled,
                "notice", "Direct UPI / test-manual coordination only. PlayGrid holds no money and takes no booking commission.",
                "obligations", obligations
        );
    }

    public List<Map<String, Object>> ledgerForBooking(UUID actorId, UUID bookingId) {
        Booking b = bookingService.requireBooking(bookingId);
        bookingService.requireBookingViewer(b, actorId);
        return jdbc.query(
                "SELECT id, obligation_id, entry_type, amount_paise, counts_as_venue_receipt, note, created_at FROM payment_ledger_entries WHERE booking_id = ? ORDER BY created_at",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "entryType", rs.getString("entry_type"),
                        "amountPaise", rs.getLong("amount_paise"),
                        "countsAsVenueReceipt", rs.getBoolean("counts_as_venue_receipt"),
                        "note", rs.getString("note") == null ? "" : rs.getString("note"),
                        "createdAt", rs.getTimestamp("created_at").toInstant().toString()
                ),
                bookingId
        );
    }

    private void authorizeRecipient(ObligationRow ob, UUID actorId) {
        if ("VENUE".equals(ob.recipientType()) && ob.recipientVenueId() != null) {
            venueAccess.requireBookingManager(ob.recipientVenueId(), actorId);
        } else if (ob.recipientUserId() != null && ob.recipientUserId().equals(actorId)) {
            return;
        } else {
            throw ApiException.forbidden("PAYMENT_ACK_DENIED", "Only the authorized recipient may acknowledge this payment");
        }
    }

    private ObligationRow requireObligation(UUID id) {
        return fetchObligation(id, false);
    }

    private ObligationRow requireObligationForUpdate(UUID id) {
        return fetchObligation(id, true);
    }

    private ObligationRow fetchObligation(UUID id, boolean lock) {
        var rows = jdbc.query(
                "SELECT id, booking_id, payer_user_id, recipient_type, recipient_venue_id, recipient_user_id, recipient_team_id, amount_paise, claimed_paise, acknowledged_paise, status, counts_as_venue_receipt FROM payment_obligations WHERE id = ?" + (lock ? " FOR UPDATE" : ""),
                (rs, i) -> new ObligationRow(
                        SqlUuid.get(rs, "id"),
                        SqlUuid.get(rs, "booking_id"),
                        SqlUuid.get(rs, "payer_user_id"),
                        rs.getString("recipient_type"),
                        SqlUuid.get(rs, "recipient_venue_id"),
                        SqlUuid.get(rs, "recipient_user_id"),
                        SqlUuid.get(rs, "recipient_team_id"),
                        rs.getLong("amount_paise"),
                        rs.getLong("claimed_paise"),
                        rs.getLong("acknowledged_paise"),
                        rs.getString("status"),
                        rs.getBoolean("counts_as_venue_receipt")
                ),
                id
        );
        if (rows.isEmpty()) throw ApiException.notFound("OBLIGATION_NOT_FOUND", "Payment obligation not found");
        return rows.get(0);
    }

    private void appendLedger(UUID bookingId, UUID obligationId, UUID evidenceId, String type, long amountPaise,
                              UUID actorId, boolean countsAsVenueReceipt, String note, Instant now) {
        jdbc.update(
                "INSERT INTO payment_ledger_entries (id, booking_id, obligation_id, evidence_id, entry_type, amount_paise, actor_user_id, counts_as_venue_receipt, note, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), bookingId, obligationId, evidenceId, type, amountPaise, actorId,
                countsAsVenueReceipt, note, java.sql.Timestamp.from(now)
        );
    }

    private record ObligationRow(UUID id, UUID bookingId, UUID payerUserId, String recipientType,
                                 UUID recipientVenueId, UUID recipientUserId, UUID recipientTeamId,
                                 long amountPaise, long claimedPaise, long acknowledgedPaise,
                                 String status, boolean countsAsVenueReceipt) {}
}
