package com.playgrid.admin.api;

import com.playgrid.ranking.application.RankingService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.outbox.OutboxEventRepository;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.venue.application.VenueAccessService;
import com.playgrid.venue.persistence.VenueRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AdminAndOwnerController {
    private final JdbcTemplate jdbc;
    private final VenueRepository venueRepo;
    private final VenueAccessService venueAccess;
    private final RankingService rankingService;
    private final OutboxEventRepository outboxRepo;
    private final AuditService audit;
    private final Clock clock;

    public AdminAndOwnerController(JdbcTemplate jdbc, VenueRepository venueRepo, VenueAccessService venueAccess,
                                   RankingService rankingService, OutboxEventRepository outboxRepo,
                                   AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.venueRepo = venueRepo;
        this.venueAccess = venueAccess;
        this.rankingService = rankingService;
        this.outboxRepo = outboxRepo;
        this.audit = audit;
        this.clock = clock;
    }

    /** Owner dashboard: confirmed income uses ONLY acknowledged_paise where counts_as_venue_receipt = TRUE. */
    @GetMapping("/owner/venues/{venueId}/dashboard")
    public Map<String, Object> ownerDashboard(@PathVariable UUID venueId) {
        var me = CurrentUser.require();
        venueAccess.requireBookingManager(venueId, me.userId());
        Long upcomingBookings = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE venue_id = ? AND booking_status IN ('HOLD','AWAITING_CONFIRMATION','CONFIRMED') AND end_at > NOW(6)",
                Long.class, venueId);
        Long cancelledBookings = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE venue_id = ? AND booking_status = 'CANCELLED'",
                Long.class, venueId);
        // Strictly acknowledged receipts TO VENUE (never team-to-team share settlements!)
        Long confirmedVenueIncomePaise = jdbc.queryForObject(
                "SELECT COALESCE(SUM(acknowledged_paise), 0) FROM payment_obligations WHERE recipient_venue_id = ? AND counts_as_venue_receipt = TRUE AND status <> 'CANCELLED'",
                Long.class, venueId);
        Long claimedPendingPaise = jdbc.queryForObject(
                "SELECT COALESCE(SUM(GREATEST(0, claimed_paise - acknowledged_paise)), 0) FROM payment_obligations WHERE recipient_venue_id = ? AND counts_as_venue_receipt = TRUE AND status <> 'CANCELLED'",
                Long.class, venueId);
        Long outstandingVenuePaise = jdbc.queryForObject(
                "SELECT COALESCE(SUM(GREATEST(0, amount_paise - acknowledged_paise)), 0) FROM payment_obligations WHERE recipient_venue_id = ? AND counts_as_venue_receipt = TRUE AND status <> 'CANCELLED'",
                Long.class, venueId);

        boolean canViewSecurity = false;
        try { venueAccess.requireSecurityViewer(venueId, me.userId()); canViewSecurity = true; } catch (ApiException ignored) {}
        long camerasOnline = 0, openIncidents = 0;
        if (canViewSecurity) {
            Long co = jdbc.queryForObject("SELECT COUNT(*) FROM cameras WHERE venue_id = ? AND detector_status IN ('ONLINE','DEMO')", Long.class, venueId);
            Long oi = jdbc.queryForObject("SELECT COUNT(*) FROM security_incidents WHERE venue_id = ? AND status IN ('NEW','ACKNOWLEDGED','UNDER_REVIEW')", Long.class, venueId);
            camerasOnline = co == null ? 0 : co;
            openIncidents = oi == null ? 0 : oi;
        }
        return Map.of(
                "venueId", venueId,
                "upcomingBookings", upcomingBookings == null ? 0 : upcomingBookings,
                "cancelledBookings", cancelledBookings == null ? 0 : cancelledBookings,
                "confirmedVenueIncomePaise", confirmedVenueIncomePaise == null ? 0 : confirmedVenueIncomePaise,
                "claimedPendingPaise", claimedPendingPaise == null ? 0 : claimedPendingPaise,
                "outstandingVenuePaise", outstandingVenuePaise == null ? 0 : outstandingVenuePaise,
                "securityCountersVisible", canViewSecurity,
                "camerasOnlineOrDemo", camerasOnline,
                "openSecurityIncidents", openIncidents,
                "accountingNote", "Confirmed income counts acknowledged direct venue receipts only; team-to-team ₹800 match-share transfers are excluded to prevent double-counting."
        );
    }

    @GetMapping(value = "/owner/venues/{venueId}/bookings/export.csv", produces = "text/csv")
    public ResponseEntity<String> exportCsv(@PathVariable UUID venueId) {
        var me = CurrentUser.require();
        venueAccess.requireBookingManager(venueId, me.userId());
        var rows = jdbc.query(
                "SELECT booking_ref, booking_flow, booking_status, payment_summary_status, quoted_total_paise, start_at, end_at FROM bookings WHERE venue_id = ? ORDER BY start_at DESC",
                (rs, i) -> String.join(",",
                        rs.getString("booking_ref"), rs.getString("booking_flow"),
                        rs.getString("booking_status"), rs.getString("payment_summary_status"),
                        String.valueOf(rs.getLong("quoted_total_paise")),
                        rs.getTimestamp("start_at").toInstant().toString(),
                        rs.getTimestamp("end_at").toInstant().toString()),
                venueId
        );
        String csv = "booking_ref,flow,status,payment_status,quoted_total_paise,start_at_utc,end_at_utc\n" + String.join("\n", rows);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=playgrid-bookings-" + venueId + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    // ---- Admin endpoints (no implicit raw CCTV media access!) ----
    @GetMapping("/admin/overview")
    public Map<String, Object> adminOverview() {
        var users = jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        var pendingVenues = jdbc.queryForObject("SELECT COUNT(*) FROM venues WHERE approval_status = 'PENDING'", Long.class);
        var openReports = jdbc.queryForObject("SELECT COUNT(*) FROM content_reports WHERE status = 'OPEN'", Long.class);
        var openDisputes = jdbc.queryForObject("SELECT COUNT(*) FROM result_disputes WHERE status = 'OPEN'", Long.class);
        var openPaymentDisputes = jdbc.queryForObject("SELECT COUNT(*) FROM payment_disputes WHERE status = 'OPEN'", Long.class);
        // Aggregate monitoring health ONLY — zero raw footage or incident details!
        var totalCameras = jdbc.queryForObject("SELECT COUNT(*) FROM cameras", Long.class);
        var onlineCameras = jdbc.queryForObject("SELECT COUNT(*) FROM cameras WHERE detector_status IN ('ONLINE','DEMO')", Long.class);
        var outboxPending = outboxRepo.countByStatus("PENDING");
        return Map.of(
                "totalUsers", users == null ? 0 : users,
                "pendingVenues", pendingVenues == null ? 0 : pendingVenues,
                "openReports", openReports == null ? 0 : openReports,
                "openResultDisputes", openDisputes == null ? 0 : openDisputes,
                "openPaymentDisputes", openPaymentDisputes == null ? 0 : openPaymentDisputes,
                "outboxPending", outboxPending,
                "monitoringHealthAggregate", Map.of(
                        "totalCameras", totalCameras == null ? 0 : totalCameras,
                        "onlineOrDemoCameras", onlineCameras == null ? 0 : onlineCameras,
                        "rawMediaAccessNote", "Platform admins have aggregate health metrics only; raw CCTV media is restricted to authorized venue owners/security staff."
                )
        );
    }

    @GetMapping("/admin/venues")
    public List<Map<String, Object>> adminVenues() {
        return venueRepo.findAll().stream()
                .map(v -> Map.<String, Object>of(
                        "id", v.getId(), "name", v.getName(), "areaLabel", v.getAreaLabel(),
                        "ownerUserId", v.getOwnerUserId(), "approvalStatus", v.getApprovalStatus(),
                        "syntheticData", v.isSyntheticData()
                )).toList();
    }

    @PostMapping("/admin/venues/{venueId}/approval")
    @Transactional
    public Map<String, Object> approveVenue(@PathVariable UUID venueId, @Valid @RequestBody VenueApprovalRequest req) {
        var me = CurrentUser.require();
        if (!me.isAdmin()) throw ApiException.forbidden("ADMIN_REQUIRED", "Only platform admin can approve venues");
        var v = venueAccess.requireVenue(venueId);
        String status = req.status().toUpperCase();
        v.setApproval(status, me.userId(), req.note(), clock.instant());
        venueRepo.save(v);
        audit.record(me.userId(), "VENUE_APPROVAL_" + status, "VENUE", venueId, venueId, null, Map.of("note", req.note() == null ? "" : req.note()));
        return Map.of("venueId", venueId, "approvalStatus", status);
    }

    @GetMapping("/admin/reports")
    public List<Map<String, Object>> adminReports() {
        return jdbc.query(
                """
                SELECT r.id,r.target_type,r.target_id,r.reason_code,r.details,r.status,r.created_at,
                  CASE WHEN r.target_type='POST' THEN (SELECT body FROM posts p WHERE p.id=r.target_id
                      AND p.deleted_at IS NULL AND p.audience IN ('DISTRICT','STATE','NATIONAL'))
                  WHEN r.target_type='MESSAGE' THEN (SELECT body FROM chat_messages m WHERE m.id=r.target_id
                      AND EXISTS(SELECT 1 FROM current_chat_access a WHERE a.user_id=r.reporter_user_id AND a.conversation_id=m.conversation_id))
                  END AS excerpt
                FROM content_reports r WHERE r.status='OPEN' ORDER BY r.created_at DESC LIMIT 50
                """,
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "targetType", rs.getString("target_type"),
                        "excerpt", java.util.Objects.toString(rs.getString("excerpt"),""),
                        "targetId", SqlUuid.get(rs, "target_id"),
                        "reasonCode", rs.getString("reason_code"),
                        "details", rs.getString("details") == null ? "" : rs.getString("details"),
                        "status", rs.getString("status"),
                        "createdAt", rs.getTimestamp("created_at").toInstant().toString()
                )
        );
    }

    public record Review(@NotBlank @jakarta.validation.constraints.Size(max=500) String note, boolean remove) {}

    @PostMapping("/admin/reports/{id}/review")
    @Transactional
    public Map<String,String> review(@PathVariable UUID id, @Valid @RequestBody Review review) {
        var actor = CurrentUser.require();
        if (!actor.isModeratorOrAdmin()) throw ApiException.forbidden("REVIEW","Moderator access required.");
        var reports = jdbc.queryForList("SELECT target_id,target_type,reporter_user_id FROM content_reports WHERE id=? AND status='OPEN' FOR UPDATE", id);
        if (reports.isEmpty()) throw ApiException.conflict("REPORT","Report is closed or unavailable.");
        var entry = reports.get(0);
        var target = SqlUuid.from(entry.get("target_id"));
        if (review.remove()) {
            int changed = switch (entry.get("target_type").toString()) {
                case "POST" -> jdbc.update("UPDATE posts SET deleted_at=UTC_TIMESTAMP(6) WHERE id=? AND deleted_at IS NULL AND audience IN ('DISTRICT','STATE','NATIONAL')",target);
                case "MESSAGE" -> jdbc.update("""
                        UPDATE chat_messages m SET body='[Removed by moderator]',jpeg=NULL WHERE id=? AND EXISTS
                        (SELECT 1 FROM current_chat_access a WHERE a.conversation_id=m.conversation_id AND a.user_id=?)
                        """,target,entry.get("reporter_user_id"));
                default -> 0;
            };
            if (changed!=1) throw ApiException.conflict("REPORT_TARGET","No reviewable content found.");
        }
        String status = review.remove() ? "REMOVED" : "DISMISSED";
        jdbc.update("UPDATE content_reports SET status=?,resolution_note=?,moderator_user_id=?,resolved_at=UTC_TIMESTAMP(6) WHERE id=?",
                status,review.note(),actor.userId(),id);
        audit.record(actor.userId(),"REPORT_REVIEW","REPORT",id,Map.of("decision",status));
        return Map.of("status",status);
    }

    @PostMapping("/admin/rankings/rebuild")
    public Map<String, Object> rebuildRankings() {
        var me = CurrentUser.require();
        if (!me.isAdmin()) throw ApiException.forbidden("ADMIN_REQUIRED", "Only platform admin can trigger ranking rebuild");
        return rankingService.rebuildAllRankings((int) (clock.instant().getEpochSecond() % 100000));
    }

    @GetMapping("/admin/audit")
    public List<Map<String, Object>> auditLog() {
        return jdbc.query(
                "SELECT id, actor_user_id, action, entity_type, entity_id, venue_id, correlation_id, metadata_json, created_at FROM audit_events ORDER BY created_at DESC LIMIT 100",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("action", rs.getString("action")),
                        Map.entry("entityType", rs.getString("entity_type")),
                        Map.entry("correlationId", rs.getString("correlation_id") == null ? "" : rs.getString("correlation_id")),
                        Map.entry("metadataJson", rs.getString("metadata_json")),
                        Map.entry("createdAt", rs.getTimestamp("created_at").toInstant().toString())
                )
        );
    }

    public record VenueApprovalRequest(@NotBlank String status, String note) {}
}
