package com.playgrid.booking.domain;

import com.playgrid.shared.error.ApiException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "bookings")
public class Booking {
    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "HOLD", Set.of("AWAITING_CONFIRMATION", "CONFIRMED", "CANCELLED", "EXPIRED"),
            "AWAITING_CONFIRMATION", Set.of("CONFIRMED", "CANCELLED"),
            "CONFIRMED", Set.of("COMPLETED", "CANCELLED"),
            "COMPLETED", Set.of(),
            "CANCELLED", Set.of(),
            "EXPIRED", Set.of()
    );

    @Id private UUID id;
    @Column(name = "booking_ref", nullable = false, unique = true, length = 32) private String bookingRef;
    @Column(name = "venue_id", nullable = false) private UUID venueId;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Column(name = "quote_id") private UUID quoteId;
    @Column(name = "booked_by_user_id", nullable = false) private UUID bookedByUserId;
    @Column(name = "team_id") private UUID teamId;
    @Column(name = "sport_format_id") private UUID sportFormatId;
    @Column(name = "start_at", nullable = false) private Instant startAt;
    @Column(name = "end_at", nullable = false) private Instant endAt;
    @Column(name = "booking_flow", nullable = false, length = 25) private String bookingFlow;
    @Column(name = "booking_status", nullable = false, length = 30) private String bookingStatus;
    @Column(name = "payment_summary_status", nullable = false, length = 30) private String paymentSummaryStatus;
    @Column(name = "quoted_total_paise", nullable = false) private long quotedTotalPaise;
    @Column(name = "idempotency_key", length = 100) private String idempotencyKey;
    @Column(name = "hold_expires_at") private Instant holdExpiresAt;
    @Column(columnDefinition = "text") private String notes;
    @Column(name = "cancellation_reason", columnDefinition = "text") private String cancellationReason;
    @Column(name = "cancelled_by_user_id") private UUID cancelledByUserId;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @Column(name = "confirmed_by_user_id") private UUID confirmedByUserId;
    @Column(name = "confirmed_at") private Instant confirmedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Booking() {}

    public Booking(String bookingRef, UUID venueId, UUID resourceId, UUID quoteId, UUID bookedByUserId,
                   UUID teamId, UUID sportFormatId, Instant startAt, Instant endAt, String bookingFlow,
                   String initialStatus, long quotedTotalPaise, String idempotencyKey,
                   Instant holdExpiresAt, String notes, Instant now) {
        this.id = UUID.randomUUID();
        this.bookingRef = bookingRef; this.venueId = venueId; this.resourceId = resourceId;
        this.quoteId = quoteId; this.bookedByUserId = bookedByUserId; this.teamId = teamId;
        this.sportFormatId = sportFormatId; this.startAt = startAt; this.endAt = endAt;
        this.bookingFlow = bookingFlow; this.bookingStatus = initialStatus;
        this.paymentSummaryStatus = "UNPAID"; this.quotedTotalPaise = quotedTotalPaise;
        this.idempotencyKey = idempotencyKey; this.holdExpiresAt = holdExpiresAt;
        this.notes = notes; this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getBookingRef() { return bookingRef; }
    public UUID getVenueId() { return venueId; }
    public UUID getResourceId() { return resourceId; }
    public UUID getQuoteId() { return quoteId; }
    public UUID getBookedByUserId() { return bookedByUserId; }
    public UUID getTeamId() { return teamId; }
    public UUID getSportFormatId() { return sportFormatId; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public String getBookingFlow() { return bookingFlow; }
    public String getBookingStatus() { return bookingStatus; }
    public String getPaymentSummaryStatus() { return paymentSummaryStatus; }
    public long getQuotedTotalPaise() { return quotedTotalPaise; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public String getNotes() { return notes; }
    public String getCancellationReason() { return cancellationReason; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void transitionTo(String target, UUID actorId, String reason, Instant now) {
        if (!ALLOWED_TRANSITIONS.getOrDefault(this.bookingStatus, Set.of()).contains(target)) {
            throw ApiException.conflict("INVALID_BOOKING_TRANSITION",
                    "Cannot transition booking from " + this.bookingStatus + " to " + target);
        }
        this.bookingStatus = target;
        this.updatedAt = now;
        if ("CONFIRMED".equals(target)) {
            this.confirmedByUserId = actorId;
            this.confirmedAt = now;
            this.holdExpiresAt = null;
        } else if ("CANCELLED".equals(target)) {
            this.cancelledByUserId = actorId;
            this.cancelledAt = now;
            this.cancellationReason = reason;
            this.holdExpiresAt = null;
        } else if ("EXPIRED".equals(target)) {
            this.cancellationReason = reason != null ? reason : "Hold expired";
        }
    }

    public void setPaymentSummaryStatus(String status, Instant now) {
        this.paymentSummaryStatus = status;
        this.updatedAt = now;
    }
}
