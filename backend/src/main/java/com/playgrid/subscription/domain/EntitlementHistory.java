package com.playgrid.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entitlement_history")
public class EntitlementHistory {
    @Id private UUID id;
    @Column(name = "subscription_id", nullable = false) private UUID subscriptionId;
    @Column(name = "scope_type", nullable = false, length = 20) private String scopeType;
    @Column(name = "scope_id", nullable = false) private UUID scopeId;
    @Column(name = "from_plan_code", length = 30) private String fromPlanCode;
    @Column(name = "to_plan_code", nullable = false, length = 30) private String toPlanCode;
    @Column(name = "old_capacity") private Integer oldCapacity;
    @Column(name = "new_capacity", nullable = false) private int newCapacity;
    @Column(name = "changed_by_user_id") private UUID changedByUserId;
    @Column(columnDefinition = "text") private String note;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected EntitlementHistory() {}

    public EntitlementHistory(UUID subscriptionId, String scopeType, UUID scopeId, String fromPlanCode,
                              String toPlanCode, Integer oldCapacity, int newCapacity,
                              UUID changedByUserId, String note, Instant now) {
        this.id = UUID.randomUUID();
        this.subscriptionId = subscriptionId;
        this.scopeType = scopeType;
        this.scopeId = scopeId;
        this.fromPlanCode = fromPlanCode;
        this.toPlanCode = toPlanCode;
        this.oldCapacity = oldCapacity;
        this.newCapacity = newCapacity;
        this.changedByUserId = changedByUserId;
        this.note = note;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public String getFromPlanCode() { return fromPlanCode; }
    public String getToPlanCode() { return toPlanCode; }
    public Integer getOldCapacity() { return oldCapacity; }
    public int getNewCapacity() { return newCapacity; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
}
