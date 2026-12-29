package com.playgrid.shared.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {
    @Id
    private UUID id;

    @Column(nullable = false, length = 60)
    private String topic;

    @Column(name = "aggregate_type", nullable = false, length = 40)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "payload_json", nullable = false, columnDefinition = "text")
    private String payloadJson;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @Column(name = "produced_at", nullable = false)
    private Instant producedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected OutboxEvent() {}

    public OutboxEvent(String topic, String aggregateType, UUID aggregateId, String payloadJson, Instant now) {
        this.id = UUID.randomUUID();
        this.topic = topic;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.payloadJson = payloadJson;
        this.status = "PENDING";
        this.attempts = 0;
        this.maxAttempts = 5;
        this.nextAttemptAt = now;
        this.producedAt = now;
    }

    public UUID getId() { return id; }
    public String getTopic() { return topic; }
    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getPayloadJson() { return payloadJson; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getLockedUntil() { return lockedUntil; }
    public String getLastError() { return lastError; }
    public Instant getProducedAt() { return producedAt; }
    public Instant getProcessedAt() { return processedAt; }

    public void markProcessing(Instant lockUntil) {
        this.status = "PROCESSING";
        this.lockedUntil = lockUntil;
        this.attempts++;
    }

    public void markSent(Instant now) {
        this.status = "SENT";
        this.processedAt = now;
        this.lockedUntil = null;
        this.lastError = null;
    }

    public void markRetry(String error, Instant nextAttempt) {
        this.lastError = error;
        this.lockedUntil = null;
        if (this.attempts >= this.maxAttempts) {
            this.status = "FAILED";
        } else {
            this.status = "PENDING";
            this.nextAttemptAt = nextAttempt;
        }
    }
}
