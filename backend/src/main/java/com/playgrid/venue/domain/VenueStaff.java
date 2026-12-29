package com.playgrid.venue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "venue_staff")
public class VenueStaff {
    @Id private UUID id;
    @Column(name = "venue_id", nullable = false) private UUID venueId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "staff_label", nullable = false, length = 80) private String staffLabel;
    @Column(name = "can_manage_bookings", nullable = false) private boolean canManageBookings;
    @Column(name = "can_manage_schedule", nullable = false) private boolean canManageSchedule;
    @Column(name = "can_view_security", nullable = false) private boolean canViewSecurity;
    @Column(name = "can_manage_security", nullable = false) private boolean canManageSecurity;
    @Column(name = "can_view_evidence", nullable = false) private boolean canViewEvidence;
    @Column(name = "invite_status", nullable = false, length = 20) private String inviteStatus;
    @Column(name = "invited_by_user_id") private UUID invitedByUserId;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected VenueStaff() {}

    public VenueStaff(UUID venueId, UUID userId, String staffLabel, boolean canManageBookings,
                      boolean canManageSchedule, boolean canViewSecurity, boolean canManageSecurity,
                      boolean canViewEvidence, UUID invitedByUserId, Instant expiresAt, Instant now) {
        this.id = UUID.randomUUID();
        this.venueId = venueId; this.userId = userId; this.staffLabel = staffLabel;
        this.canManageBookings = canManageBookings; this.canManageSchedule = canManageSchedule;
        this.canViewSecurity = canViewSecurity; this.canManageSecurity = canManageSecurity;
        this.canViewEvidence = canViewEvidence;
        this.inviteStatus = "ACTIVE";
        this.invitedByUserId = invitedByUserId; this.expiresAt = expiresAt;
        this.createdAt = now; this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getVenueId() { return venueId; }
    public UUID getUserId() { return userId; }
    public String getStaffLabel() { return staffLabel; }
    public boolean isCanManageBookings() { return canManageBookings; }
    public boolean isCanManageSchedule() { return canManageSchedule; }
    public boolean isCanViewSecurity() { return canViewSecurity; }
    public boolean isCanManageSecurity() { return canManageSecurity; }
    public boolean isCanViewEvidence() { return canViewEvidence; }
    public String getInviteStatus() { return inviteStatus; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }

    public boolean isActiveAt(Instant now) {
        return "ACTIVE".equals(inviteStatus) && revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    public void updatePermissions(boolean manageBookings, boolean manageSchedule, boolean viewSecurity,
                                  boolean manageSecurity, boolean viewEvidence, Instant now) {
        this.canManageBookings = manageBookings; this.canManageSchedule = manageSchedule;
        this.canViewSecurity = viewSecurity; this.canManageSecurity = manageSecurity;
        this.canViewEvidence = viewEvidence; this.updatedAt = now;
    }

    public void revoke(Instant now) {
        this.inviteStatus = "REVOKED";
        this.revokedAt = now;
        this.updatedAt = now;
    }
}
