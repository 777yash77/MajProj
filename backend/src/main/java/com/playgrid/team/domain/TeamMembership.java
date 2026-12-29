package com.playgrid.team.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "team_memberships")
public class TeamMembership {
    @Id private UUID id;
    @Column(name = "team_id", nullable = false) private UUID teamId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 25) private String role; // ADMIN, CO_ADMIN, CAPTAIN, MEMBER, GUEST
    @Column(name = "admin_slot") private Integer adminSlot;
    @Column(name = "captain_slot") private Integer captainSlot;
    @Column(name = "is_permanent", nullable = false) private boolean permanent;
    @Column(name = "position_label", length = 50) private String positionLabel;
    @Column(nullable = false, length = 20) private String status; // ACTIVE, LEFT, REMOVED
    @Column(name = "joined_at", nullable = false) private Instant joinedAt;
    @Column(name = "left_at") private Instant leftAt;
    @Column(name = "added_by") private UUID addedBy;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected TeamMembership() {}

    public TeamMembership(UUID teamId, UUID userId, String role, boolean permanent,
                          String positionLabel, UUID addedBy, Instant now) {
        this.id = UUID.randomUUID();
        this.teamId = teamId;
        this.userId = userId;
        this.role = role;
        this.permanent = permanent;
        this.positionLabel = positionLabel;
        this.status = "ACTIVE";
        this.joinedAt = now;
        this.addedBy = addedBy;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTeamId() { return teamId; }
    public UUID getUserId() { return userId; }
    public String getRole() { return role; }
    public boolean isPermanent() { return permanent; }
    public String getPositionLabel() { return positionLabel; }
    public String getStatus() { return status; }
    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLeftAt() { return leftAt; }

    public Integer getAdminSlot() { return adminSlot; }
    public Integer getCaptainSlot() { return captainSlot; }

    public void appointCoAdmin(int slot, Instant now) {
        this.adminSlot = slot;
        this.captainSlot = null;
        this.role = "CO_ADMIN";
        this.updatedAt = now;
    }

    public void appointCaptain(int slot, Instant now) {
        this.adminSlot = null;
        this.captainSlot = slot;
        this.role = "CAPTAIN";
        this.updatedAt = now;
    }

    public void appoint(int slot, Instant now) {
        appointCoAdmin(slot, now);
    }

    public void setRole(String role, Instant now) {
        if (!"CO_ADMIN".equals(role)) adminSlot = null;
        if (!"CAPTAIN".equals(role)) captainSlot = null;
        this.role = role;
        this.updatedAt = now;
    }

    public void leave(String newStatus, Instant now) {
        this.status = newStatus;
        adminSlot = null;
        captainSlot = null;
        this.leftAt = now;
        this.updatedAt = now;
    }
}
