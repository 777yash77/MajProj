package com.playgrid.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "content_reports")
public class ContentReport {
    @Id private UUID id;
    @Column(name = "reporter_user_id", nullable = false) private UUID reporterUserId;
    @Column(name = "target_type", nullable = false, length = 40) private String targetType;
    @Column(name = "target_id", nullable = false) private UUID targetId;
    @Column(name = "reason_code", nullable = false, length = 50) private String reasonCode;
    @Column(columnDefinition = "text") private String details;
    @Column(nullable = false, length = 30) private String status;
    @Column(name = "moderator_user_id") private UUID moderatorUserId;
    @Column(name = "resolution_note", columnDefinition = "text") private String resolutionNote;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "resolved_at") private Instant resolvedAt;

    protected ContentReport() {}

    public ContentReport(UUID reporterUserId, String targetType, UUID targetId, String reasonCode, String details, Instant now) {
        this.id = UUID.randomUUID();
        this.reporterUserId = reporterUserId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reasonCode = reasonCode;
        this.details = details;
        this.status = "OPEN";
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getReporterUserId() { return reporterUserId; }
    public String getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public String getReasonCode() { return reasonCode; }
    public String getDetails() { return details; }
    public String getStatus() { return status; }
    public UUID getModeratorUserId() { return moderatorUserId; }
    public String getResolutionNote() { return resolutionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    public void resolve(String status, UUID moderatorId, String note, Instant now) {
        this.status = status;
        this.moderatorUserId = moderatorId;
        this.resolutionNote = note;
        this.resolvedAt = now;
    }
}
