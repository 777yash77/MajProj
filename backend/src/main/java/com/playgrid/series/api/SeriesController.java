package com.playgrid.series.api;

import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import com.playgrid.venue.application.VenueAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Multi-date versioned agreements (1 to 5 fixtures).
 * Digital acknowledgements are product records, NOT legally certified e-signatures.
 * Material revisions create a new immutable version and require fresh approvals.
 * Two unused verified no-show strikes in the same series cause exactly ONE administrative team loss,
 * distinct from played losses (no fictitious player losses!).
 */
@RestController
@RequestMapping("/api/v1/series")
public class SeriesController {
    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final VenueAccessService venueAccess;
    private final AuditService audit;
    private final Clock clock;

    public SeriesController(JdbcTemplate jdbc, TeamService teamService, VenueAccessService venueAccess,
                            AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.venueAccess = venueAccess;
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping
    public List<Map<String, Object>> listMine() {
        var me = CurrentUser.require().userId();
        return jdbc.query(
                "SELECT s.id, s.series_ref, s.title, s.home_team_id, ht.name AS home_name, s.away_team_id, at.name AS away_name, s.fixture_count, s.current_version, s.status, s.created_at " +
                "FROM series_agreements s JOIN teams ht ON ht.id = s.home_team_id JOIN teams at ON at.id = s.away_team_id " +
                "WHERE s.created_by_user_id = ? " +
                "   OR s.home_team_id IN (SELECT team_id FROM team_memberships WHERE user_id = ? AND status = 'ACTIVE') " +
                "   OR s.away_team_id IN (SELECT team_id FROM team_memberships WHERE user_id = ? AND status = 'ACTIVE') " +
                "ORDER BY s.created_at DESC LIMIT 50",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "seriesRef", rs.getString("series_ref"),
                        "title", rs.getString("title"),
                        "homeTeamId", SqlUuid.get(rs, "home_team_id"),
                        "homeTeamName", rs.getString("home_name"),
                        "awayTeamId", SqlUuid.get(rs, "away_team_id"),
                        "awayTeamName", rs.getString("away_name"),
                        "fixtureCount", rs.getInt("fixture_count"),
                        "currentVersion", rs.getInt("current_version"),
                        "status", rs.getString("status")
                ), me, me, me
        );
    }

    @GetMapping("/{seriesId}")
    public Map<String, Object> detail(@PathVariable UUID seriesId) {
        var header = jdbc.query(
                "SELECT id, series_ref, title, home_team_id, away_team_id, fixture_count, current_version, reminder_hours_before, grace_period_min, status FROM series_agreements WHERE id = ?",
                (rs, i) -> Map.<String, Object>of(
                        "id", SqlUuid.get(rs, "id"),
                        "seriesRef", rs.getString("series_ref"),
                        "title", rs.getString("title"),
                        "homeTeamId", SqlUuid.get(rs, "home_team_id"),
                        "awayTeamId", SqlUuid.get(rs, "away_team_id"),
                        "fixtureCount", rs.getInt("fixture_count"),
                        "currentVersion", rs.getInt("current_version"),
                        "reminderHoursBefore", rs.getInt("reminder_hours_before"),
                        "gracePeriodMin", rs.getInt("grace_period_min"),
                        "status", rs.getString("status")
                ),
                seriesId
        );
        if (header.isEmpty()) throw ApiException.notFound("SERIES_NOT_FOUND", "Series agreement not found");
        var versions = jdbc.query(
                "SELECT id, version_number, terms_snapshot_json, material_change_note, created_at FROM agreement_versions WHERE series_id = ? ORDER BY version_number DESC",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "versionNumber", rs.getInt("version_number"),
                        "termsSnapshotJson", rs.getString("terms_snapshot_json"),
                        "changeNote", rs.getString("material_change_note") == null ? "" : rs.getString("material_change_note"),
                        "createdAt", rs.getTimestamp("created_at").toInstant().toString()
                ),
                seriesId
        );
        var approvals = jdbc.query(
                "SELECT a.agreement_version_id, v.version_number, a.party_type, a.party_id, a.actor_user_id, a.decision, a.decided_at " +
                "FROM agreement_approvals a JOIN agreement_versions v ON v.id = a.agreement_version_id WHERE v.series_id = ? ORDER BY a.decided_at",
                (rs, i) -> Map.of(
                        "versionNumber", rs.getInt("version_number"),
                        "partyType", rs.getString("party_type"),
                        "partyId", SqlUuid.get(rs, "party_id"),
                        "actorUserId", SqlUuid.get(rs, "actor_user_id"),
                        "decision", rs.getString("decision"),
                        "decidedAt", rs.getTimestamp("decided_at").toInstant().toString()
                ),
                seriesId
        );
        var strikes = jdbc.query(
                "SELECT id, fixture_id, offending_team_id, status, evidence_note, consumed_by_loss_id FROM no_show_strikes WHERE series_id = ? ORDER BY created_at",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "fixtureId", SqlUuid.get(rs, "fixture_id"),
                        "offendingTeamId", SqlUuid.get(rs, "offending_team_id"),
                        "status", rs.getString("status"),
                        "evidenceNote", rs.getString("evidence_note"),
                        "consumedByLossId", SqlUuid.get(rs, "consumed_by_loss_id") == null ? "" : SqlUuid.get(rs, "consumed_by_loss_id").toString()
                ),
                seriesId
        );
        var adminLosses = jdbc.query(
                "SELECT id, team_id, strike_one_id, strike_two_id, reversed_at, created_at FROM administrative_losses WHERE series_id = ?",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "teamId", SqlUuid.get(rs, "team_id"),
                        "reversed", rs.getTimestamp("reversed_at") != null,
                        "createdAt", rs.getTimestamp("created_at").toInstant().toString()
                ),
                seriesId
        );
        return Map.of("series", header.get(0), "versions", versions, "approvals", approvals, "strikes", strikes, "administrativeLosses", adminLosses);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateSeriesRequest req) {
        var me = CurrentUser.require();
        if (req.fixtures() == null || req.fixtures().isEmpty() || req.fixtures().size() > 5) {
            throw ApiException.badRequest("INVALID_FIXTURE_COUNT", "Series agreement must contain between 1 and 5 fixtures");
        }
        Team home = teamService.requireTeam(req.homeTeamId());
        teamService.requireOfficialRepresentative(home, me.userId());
        teamService.requireTeam(req.awayTeamId());
        if (home.getId().equals(req.awayTeamId())) {
            throw ApiException.badRequest("SELF_SERIES", "Home and away teams must be distinct");
        }
        Instant now = clock.instant();
        UUID seriesId = UUID.randomUUID();
        String ref = HashUtils.shortCode("PG-S");
        jdbc.update(
                "INSERT INTO series_agreements (id, series_ref, title, sport_format_id, home_team_id, away_team_id, match_mode, fixture_count, current_version, reminder_hours_before, grace_period_min, status, created_by_user_id, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, 'AWAITING_APPROVAL', ?, ?, ?)",
                seriesId, ref, req.title().trim(), home.getSportFormatId(), home.getId(), req.awayTeamId(),
                req.matchMode() != null ? req.matchMode().toUpperCase() : "FRIENDLY",
                req.fixtures().size(), req.reminderHoursBefore() != null ? req.reminderHoursBefore() : 48,
                req.gracePeriodMin() != null ? req.gracePeriodMin() : 15,
                me.userId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        UUID verId = UUID.randomUUID();
        String snapshot = JsonUtils.toJson(Map.of(
                "title", req.title(),
                "fixtures", req.fixtures(),
                "cancellationTerms", req.cancellationTerms() != null ? req.cancellationTerms() : "Weather closure eligible for reschedule without strike.",
                "disputeTerms", "Disagreements reviewed by venue staff and platform moderator.",
                "disclaimer", "Product acknowledgement record only — not a legally certified e-signature and does not charge any account."
        ));
        jdbc.update(
                "INSERT INTO agreement_versions (id, series_id, version_number, terms_snapshot_json, material_change_note, created_by_user_id, created_at) VALUES (?, ?, 1, ?, 'Initial version', ?, ?)",
                verId, seriesId, snapshot, me.userId(), java.sql.Timestamp.from(now)
        );
        // Create individual independent fixture rows (one failure preserves others)
        for (SeriesFixtureInput f : req.fixtures()) {
            jdbc.update(
                    "INSERT INTO fixtures (id, fixture_ref, series_id, venue_id, resource_id, sport_format_id, home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status, created_at, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'FRIENDLY', FALSE, ?, ?, 'DRAFT', ?, ?)",
                    UUID.randomUUID(), HashUtils.shortCode("PG-F"), seriesId, f.venueId(), f.resourceId(),
                    home.getSportFormatId(), home.getId(), req.awayTeamId(),
                    java.sql.Timestamp.from(Instant.parse(f.startAt())),
                    java.sql.Timestamp.from(Instant.parse(f.endAt())),
                    java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
        }
        audit.record(me.userId(), "SERIES_CREATED", "SERIES", seriesId, null, home.getId(),
                Map.of("ref", ref, "fixtureCount", req.fixtures().size(), "version", 1));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", seriesId, "seriesRef", ref, "versionNumber", 1, "versionId", verId));
    }

    /** Material edit creates an immutable new version and requires fresh captain/venue approvals. */
    @PostMapping("/{seriesId}/versions")
    @Transactional
    public ResponseEntity<Map<String, Object>> reviseVersion(@PathVariable UUID seriesId, @Valid @RequestBody ReviseVersionRequest req) {
        var me = CurrentUser.require();
        var sRows = jdbc.query("SELECT home_team_id, away_team_id, current_version FROM series_agreements WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "home_team_id"), SqlUuid.get(rs, "away_team_id"), rs.getInt("current_version")},
                seriesId);
        if (sRows.isEmpty()) throw ApiException.notFound("SERIES_NOT_FOUND", "Series not found");
        UUID homeTeamId = (UUID) sRows.get(0)[0];
        UUID awayTeamId = (UUID) sRows.get(0)[1];
        if (!teamService.isOfficialRepresentative(homeTeamId, me.userId()) && !teamService.isOfficialRepresentative(awayTeamId, me.userId())) {
            throw ApiException.forbidden("SERIES_ACCESS_DENIED", "Only authorized captain/co-captain may propose a material revision");
        }
        int nextVer = ((Integer) sRows.get(0)[2]) + 1;
        UUID verId = UUID.randomUUID();
        Instant now = clock.instant();
        jdbc.update("INSERT INTO agreement_versions (id, series_id, version_number, terms_snapshot_json, material_change_note, created_by_user_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                verId, seriesId, nextVer, req.termsSnapshotJson(), req.changeNote(), me.userId(), java.sql.Timestamp.from(now));
        jdbc.update("UPDATE series_agreements SET current_version = ?, status = 'AWAITING_APPROVAL', updated_at = ? WHERE id = ?",
                nextVer, java.sql.Timestamp.from(now), seriesId);
        String pre = " WHERE f.series_id=? AND f.status IN ('DRAFT','OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START')";
        jdbc.update("DELETE a FROM fixture_attendance a JOIN fixtures f ON f.id=a.fixture_id"+pre, seriesId);
        jdbc.update("DELETE l FROM fixture_lineups l JOIN fixtures f ON f.id=l.fixture_id"+pre, seriesId);
        jdbc.update("UPDATE fixtures f SET f.status='DRAFT',f.players_per_side=NULL,f.agreement_version=f.agreement_version+1"+pre,seriesId);
        audit.record(me.userId(), "SERIES_VERSION_REVISED", "SERIES", seriesId, null, homeTeamId, Map.of("version", nextVer));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("versionId", verId, "versionNumber", nextVer, "reapprovalRequired", true));
    }

    @PostMapping("/{seriesId}/versions/{versionNumber}/approve")
    @Transactional
    public Map<String, Object> approve(@PathVariable UUID seriesId, @PathVariable int versionNumber, @Valid @RequestBody ApproveRequest req) {
        var me = CurrentUser.require();
        var sRows = jdbc.query("SELECT home_team_id, away_team_id, current_version FROM series_agreements WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "home_team_id"), SqlUuid.get(rs, "away_team_id"), rs.getInt("current_version")},
                seriesId);
        if (sRows.isEmpty()) throw ApiException.notFound("SERIES_NOT_FOUND", "Series not found");
        if ((Integer) sRows.get(0)[2] != versionNumber) {
            throw ApiException.conflict("STALE_VERSION", "Can only approve the current agreement version");
        }
        UUID verId = jdbc.queryForObject("SELECT id FROM agreement_versions WHERE series_id = ? AND version_number = ?", UUID.class, seriesId, versionNumber);
        String partyType = req.partyType().toUpperCase();
        UUID partyId;
        if ("HOME_CAPTAIN".equals(partyType)) {
            partyId = (UUID) sRows.get(0)[0];
            teamService.requireOfficialRepresentative(teamService.requireTeam(partyId), me.userId());
        } else if ("AWAY_CAPTAIN".equals(partyType)) {
            partyId = (UUID) sRows.get(0)[1];
            teamService.requireOfficialRepresentative(teamService.requireTeam(partyId), me.userId());
        } else if ("VENUE_OWNER".equals(partyType)) {
            partyId = req.venueId();
            venueAccess.requireOwner(partyId, me.userId());
        } else {
            throw ApiException.badRequest("INVALID_PARTY", "partyType must be HOME_CAPTAIN, AWAY_CAPTAIN, or VENUE_OWNER");
        }
        Instant now = clock.instant();
        String decision = req.approve() ? "APPROVED" : "REJECTED";
        jdbc.update(
                "INSERT INTO agreement_approvals (id, agreement_version_id, party_type, party_id, actor_user_id, decision, note, decided_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?) AS new_row " +
                "ON DUPLICATE KEY UPDATE decision = new_row.decision, actor_user_id = new_row.actor_user_id, note = new_row.note, decided_at = new_row.decided_at",
                UUID.randomUUID(), verId, partyType, partyId, me.userId(), decision, req.note(), java.sql.Timestamp.from(now)
        );
        // Activate series once both home and away captains approve the current version
        Integer captainApprovals = jdbc.queryForObject(
                "SELECT COUNT(*) FROM agreement_approvals WHERE agreement_version_id = ? AND party_type IN ('HOME_CAPTAIN', 'AWAY_CAPTAIN') AND decision = 'APPROVED'",
                Integer.class, verId);
        String seriesStatus = (captainApprovals != null && captainApprovals >= 2) ? "ACTIVE" : "AWAITING_APPROVAL";
        jdbc.update("UPDATE series_agreements SET status = ?, updated_at = ? WHERE id = ?",
                seriesStatus, java.sql.Timestamp.from(now), seriesId);
        audit.record(me.userId(), "SERIES_APPROVAL_" + decision, "SERIES", seriesId, null, partyId,
                Map.of("partyType", partyType, "version", versionNumber));
        return Map.of("versionNumber", versionNumber, "partyType", partyType, "decision", decision, "seriesStatus", seriesStatus);
    }

    /** Moderator confirms a verified unjustified no-show strike. Two unused confirmed strikes -> 1 administrative team loss (distinct from played losses!). */
    @PostMapping("/{seriesId}/strikes")
    @Transactional
    public ResponseEntity<Map<String, Object>> recordStrike(@PathVariable UUID seriesId, @Valid @RequestBody StrikeRequest req) {
        var me = CurrentUser.require();
        if (!me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("MODERATOR_REQUIRED", "Only a moderator or admin can confirm verified no-show strikes");
        }
        Instant now = clock.instant();
        var existing = jdbc.queryForList("SELECT id FROM no_show_strikes WHERE series_id = ? AND fixture_id = ? AND offending_team_id = ?",
                UUID.class, seriesId, req.fixtureId(), req.offendingTeamId());
        if (!existing.isEmpty()) {
            return ResponseEntity.ok(Map.of("strikeId", existing.get(0), "duplicate", true));
        }
        UUID strikeId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO no_show_strikes (id, series_id, fixture_id, offending_team_id, evidence_note, status, moderator_user_id, created_at, decided_at) " +
                "VALUES (?, ?, ?, ?, ?, 'CONFIRMED', ?, ?, ?)",
                strikeId, seriesId, req.fixtureId(), req.offendingTeamId(), req.evidenceNote(), me.userId(),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        // Check if there are 2 unused confirmed strikes for this team in the same series
        List<UUID> unused = jdbc.queryForList(
                "SELECT id FROM no_show_strikes WHERE series_id = ? AND offending_team_id = ? AND status = 'CONFIRMED' AND consumed_by_loss_id IS NULL ORDER BY created_at ASC FOR UPDATE",
                UUID.class, seriesId, req.offendingTeamId()
        );
        UUID adminLossId = null;
        if (unused.size() >= 2) {
            adminLossId = UUID.randomUUID();
            jdbc.update("INSERT INTO administrative_losses (id, series_id, team_id, strike_one_id, strike_two_id, applied_by_user_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    adminLossId, seriesId, req.offendingTeamId(), unused.get(0), unused.get(1), me.userId(), java.sql.Timestamp.from(now));
            jdbc.update("UPDATE no_show_strikes SET consumed_by_loss_id = ? WHERE id IN (?, ?)",
                    adminLossId, unused.get(0), unused.get(1));
            // Increment admin_losses ONLY — NEVER played_games, losses, or player stats!
            jdbc.update("UPDATE verified_team_stats SET admin_losses = admin_losses + 1, updated_at = ? WHERE team_id = ?",
                    java.sql.Timestamp.from(now), req.offendingTeamId());
        }
        audit.record(me.userId(), "NO_SHOW_STRIKE_CONFIRMED", "SERIES", seriesId, null, req.offendingTeamId(),
                Map.of("strikeId", strikeId.toString(), "adminLossTriggered", adminLossId != null));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "strikeId", strikeId,
                "administrativeLossTriggered", adminLossId != null,
                "administrativeLossId", adminLossId == null ? "" : adminLossId.toString()
        ));
    }

    /** Appeal/reverse a strike and reverse any linked administrative loss cleanly. */
    @PostMapping("/{seriesId}/strikes/{strikeId}/reverse")
    @Transactional
    public Map<String, Object> reverseStrike(@PathVariable UUID seriesId, @PathVariable UUID strikeId, @Valid @RequestBody ReverseRequest req) {
        var me = CurrentUser.require();
        if (!me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("MODERATOR_REQUIRED", "Only a moderator or admin can reverse a strike");
        }
        var rows = jdbc.query("SELECT offending_team_id, consumed_by_loss_id, status FROM no_show_strikes WHERE id = ? AND series_id = ?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "offending_team_id"), SqlUuid.get(rs, "consumed_by_loss_id"), rs.getString("status")},
                strikeId, seriesId);
        if (rows.isEmpty()) throw ApiException.notFound("STRIKE_NOT_FOUND", "Strike not found");
        if ("REVERSED".equals(rows.get(0)[2])) return Map.of("status", "REVERSED", "idempotent", true);
        Instant now = clock.instant();
        UUID teamId = (UUID) rows.get(0)[0];
        UUID lossId = (UUID) rows.get(0)[1];
        jdbc.update("UPDATE no_show_strikes SET status = 'REVERSED', appeal_note = ?, consumed_by_loss_id = NULL, decided_at = ? WHERE id = ?",
                req.reason(), java.sql.Timestamp.from(now), strikeId);
        if (lossId != null) {
            int updated = jdbc.update("UPDATE administrative_losses SET reversed_at = ?, reversal_reason = ? WHERE id = ? AND reversed_at IS NULL",
                    java.sql.Timestamp.from(now), req.reason(), lossId);
            if (updated > 0) {
                jdbc.update("UPDATE no_show_strikes SET consumed_by_loss_id = NULL WHERE consumed_by_loss_id = ?", lossId);
                jdbc.update("UPDATE verified_team_stats SET admin_losses = GREATEST(0, admin_losses - 1), updated_at = ? WHERE team_id = ?",
                        java.sql.Timestamp.from(now), teamId);
            }
        }
        audit.record(me.userId(), "NO_SHOW_STRIKE_REVERSED", "SERIES", seriesId, null, teamId, Map.of("strikeId", strikeId.toString(), "reason", req.reason()));
        return Map.of("status", "REVERSED", "adminLossReversed", lossId != null);
    }

    public record SeriesFixtureInput(@NotNull UUID venueId, @NotNull UUID resourceId, @NotBlank String startAt, @NotBlank String endAt, long pricePaise) {}
    public record CreateSeriesRequest(@NotBlank String title, @NotNull UUID homeTeamId, @NotNull UUID awayTeamId,
                                      String matchMode, Integer reminderHoursBefore, Integer gracePeriodMin,
                                      String cancellationTerms, @NotNull List<SeriesFixtureInput> fixtures) {}
    public record ReviseVersionRequest(@NotBlank String termsSnapshotJson, @NotBlank String changeNote) {}
    public record ApproveRequest(@NotBlank String partyType, UUID venueId, boolean approve, String note) {}
    public record StrikeRequest(@NotNull UUID fixtureId, @NotNull UUID offendingTeamId, @NotBlank String evidenceNote) {}
    public record ReverseRequest(@NotBlank String reason) {}
}
