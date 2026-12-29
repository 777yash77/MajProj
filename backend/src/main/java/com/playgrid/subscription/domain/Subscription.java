package com.playgrid.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscriptions")
public class Subscription {
    @Id private UUID id;
    @Column(name = "scope_type", nullable = false, length = 20) private String scopeType; // TEAM, CLUB
    @Column(name = "scope_id", nullable = false) private UUID scopeId;
    @Column(name = "plan_id", nullable = false) private UUID planId;
    @Column(nullable = false, length = 20) private String status;
    @Column(nullable = false, length = 25) private String mode;
    @Column(name = "starts_at", nullable = false) private Instant startsAt;
    @Column(name = "ends_at") private Instant endsAt;
    @Column(name = "created_by_user_id") private UUID createdByUserId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Subscription() {}

    public Subscription(String scopeType, UUID scopeId, UUID planId, UUID createdByUserId, Instant now) {
        this.id = UUID.randomUUID();
        this.scopeType = scopeType;
        this.scopeId = scopeId;
        this.planId = planId;
        this.status = "ACTIVE";
        this.mode = "TEST_DEMO";
        this.startsAt = now;
        this.createdByUserId = createdByUserId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getScopeType() { return scopeType; }
    public UUID getScopeId() { return scopeId; }
    public UUID getPlanId() { return planId; }
    public String getStatus() { return status; }
    public String getMode() { return mode; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void changePlan(UUID newPlanId, Instant now) {
        this.planId = newPlanId;
        this.updatedAt = now;
    }
}
