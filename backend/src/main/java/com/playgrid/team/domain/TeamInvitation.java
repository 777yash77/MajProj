package com.playgrid.team.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "team_invitations")
public class TeamInvitation {
    @Id private UUID id;
    @Column(name = "team_id", nullable = false) private UUID teamId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 20) private String kind; // INVITE, APPLICATION
    @Column(name = "proposed_role", nullable = false, length = 25) private String proposedRole;
    @Column(columnDefinition = "text") private String message;
    @Column(nullable = false, length = 20) private String status; // PENDING, ACCEPTED, REJECTED, WITHDRAWN, EXPIRED
    @Column(name = "initiated_by_id", nullable = false) private UUID initiatedById;
    @Column(name = "responded_by_id") private UUID respondedById;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "responded_at") private Instant respondedAt;

    protected TeamInvitation() {}

    public TeamInvitation(UUID teamId, UUID userId, String kind, String proposedRole,
                          String message, UUID initiatedById, Instant expiresAt, Instant now) {
        this.id = UUID.randomUUID();
        this.teamId = teamId;
        this.userId = userId;
        this.kind = kind;
        this.proposedRole = proposedRole;
        this.message = message;
        this.status = "PENDING";
        this.initiatedById = initiatedById;
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getTeamId() { return teamId; }
    public UUID getUserId() { return userId; }
    public String getKind() { return kind; }
    public String getProposedRole() { return proposedRole; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public UUID getInitiatedById() { return initiatedById; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void respond(String status, UUID responderId, Instant now) {
        this.status = status;
        this.respondedById = responderId;
        this.respondedAt = now;
    }
}
