package com.playgrid.venue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resource_blocks")
public class ResourceBlock {
    @Id private UUID id;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Column(name = "block_type", nullable = false, length = 25) private String blockType; // MAINTENANCE, CLOSURE, MANUAL_HOLD
    @Column(nullable = false, columnDefinition = "text") private String reason;
    @Column(name = "start_at", nullable = false) private Instant startAt;
    @Column(name = "end_at", nullable = false) private Instant endAt;
    @Column(name = "created_by_user_id", nullable = false) private UUID createdByUserId;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected ResourceBlock() {}

    public ResourceBlock(UUID resourceId, String blockType, String reason, Instant startAt, Instant endAt,
                         UUID createdByUserId, Instant now) {
        this.id = UUID.randomUUID();
        this.resourceId = resourceId; this.blockType = blockType; this.reason = reason;
        this.startAt = startAt; this.endAt = endAt; this.createdByUserId = createdByUserId;
        this.active = true; this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getResourceId() { return resourceId; }
    public String getBlockType() { return blockType; }
    public String getReason() { return reason; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
}
