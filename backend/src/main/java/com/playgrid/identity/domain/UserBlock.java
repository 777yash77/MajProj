package com.playgrid.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_blocks")
public class UserBlock {
    @Id private UUID id;
    @Column(name = "blocker_id", nullable = false) private UUID blockerId;
    @Column(name = "blocked_id", nullable = false) private UUID blockedId;
    @Column(columnDefinition = "text") private String reason;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected UserBlock() {}

    public UserBlock(UUID blockerId, UUID blockedId, String reason, Instant now) {
        this.id = UUID.randomUUID();
        this.blockerId = blockerId;
        this.blockedId = blockedId;
        this.reason = reason;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getBlockerId() { return blockerId; }
    public UUID getBlockedId() { return blockedId; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
