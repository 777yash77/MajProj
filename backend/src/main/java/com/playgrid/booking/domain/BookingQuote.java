package com.playgrid.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "booking_quotes")
public class BookingQuote {
    @Id private UUID id;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Column(name = "requested_by_user_id", nullable = false) private UUID requestedByUserId;
    @Column(name = "sport_format_id") private UUID sportFormatId;
    @Column(name = "start_at", nullable = false) private Instant startAt;
    @Column(name = "end_at", nullable = false) private Instant endAt;
    @Column(name = "total_paise", nullable = false) private long totalPaise;
    @Column(nullable = false, length = 10) private String currency;
    @Column(name = "cancellation_cutoff_hours", nullable = false) private int cancellationCutoffHours;
    @Column(name = "terms_snapshot_json", nullable = false, columnDefinition = "text") private String termsSnapshotJson;
    @Column(name = "valid_until", nullable = false) private Instant validUntil;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected BookingQuote() {}

    public BookingQuote(UUID resourceId, UUID requestedByUserId, UUID sportFormatId, Instant startAt, Instant endAt,
                        long totalPaise, int cancellationCutoffHours, String termsSnapshotJson,
                        Instant validUntil, Instant now) {
        this.id = UUID.randomUUID();
        this.resourceId = resourceId; this.requestedByUserId = requestedByUserId;
        this.sportFormatId = sportFormatId; this.startAt = startAt; this.endAt = endAt;
        this.totalPaise = totalPaise; this.currency = "INR";
        this.cancellationCutoffHours = cancellationCutoffHours;
        this.termsSnapshotJson = termsSnapshotJson; this.validUntil = validUntil; this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getResourceId() { return resourceId; }
    public UUID getRequestedByUserId() { return requestedByUserId; }
    public UUID getSportFormatId() { return sportFormatId; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public long getTotalPaise() { return totalPaise; }
    public String getCurrency() { return currency; }
    public int getCancellationCutoffHours() { return cancellationCutoffHours; }
    public String getTermsSnapshotJson() { return termsSnapshotJson; }
    public Instant getValidUntil() { return validUntil; }
}
