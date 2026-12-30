package com.playgrid.match.api;

import com.playgrid.ranking.application.RankingService;
import com.playgrid.match.application.ParticipationService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.sport.domain.ScoreValidator;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.team.application.TeamService;
import com.playgrid.venue.application.VenueAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fixture attendance (short-lived QR token, replay-safe), independent captain score submissions,
 * discrepancy dispute flow, one-time transactional verification, and versioned corrections with Elo replay.
 */
@RestController
@RequestMapping("/api/v1/fixtures")
public class MatchController {
    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final VenueAccessService venueAccess;
    private final SportFormatRepository formatRepo;
    private final RankingService rankingService;
    private final ParticipationService participation;
    private final com.playgrid.rewards.application.RewardService rewards;
    private final AuditService audit;
    private final Clock clock;
    private final com.playgrid.match.application.FixtureSchedule schedule;

    public MatchController(com.playgrid.match.application.FixtureSchedule schedule, JdbcTemplate jdbc, TeamService teamService, VenueAccessService venueAccess,
                           SportFormatRepository formatRepo, RankingService rankingService,
                           com.playgrid.rewards.application.RewardService rewards,
                           AuditService audit, Clock clock, ParticipationService participation) {
        this.participation = participation;
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.venueAccess = venueAccess;
        this.formatRepo = formatRepo;
        this.rankingService = rankingService;
        this.rewards = rewards;
        this.audit = audit;
        this.clock = clock;
        this.schedule = schedule;
    }

    @GetMapping
    public List<Map<String, Object>> list(@org.springframework.web.bind.annotation.RequestParam(required=false) UUID id) {
        UUID user = CurrentUser.require().userId();
        return jdbc.query(
                "SELECT f.id, f.fixture_ref, f.venue_id, v.name AS venue_name, f.home_team_id, ht.name AS home_name, f.away_team_id, at.name AS away_name, f.match_mode, f.assigned_by_system, f.start_at, f.end_at, f.status, f.home_score, f.away_score, f.result_version " +
                "FROM fixtures f JOIN venues v ON v.id = f.venue_id JOIN teams ht ON ht.id = f.home_team_id JOIN teams at ON at.id = f.away_team_id " +
                """
                WHERE (? IS NULL OR f.id=?) AND (
                   v.owner_user_id=? OR EXISTS (SELECT 1 FROM venue_staff vs WHERE vs.venue_id=v.id AND vs.user_id=?
                     AND vs.invite_status='ACTIVE' AND vs.can_manage_bookings AND vs.revoked_at IS NULL
                     AND (vs.expires_at IS NULL OR vs.expires_at>UTC_TIMESTAMP(6)))
                   OR EXISTS (SELECT 1 FROM team_memberships tm WHERE tm.team_id IN (f.home_team_id,f.away_team_id)
                     AND tm.user_id=? AND tm.status='ACTIVE' AND tm.is_permanent))
                ORDER BY (f.status IN ('CANCELLED','EXPIRED','ABANDONED','VERIFIED')) ASC,
                         ABS(TIMESTAMPDIFF(MINUTE,UTC_TIMESTAMP(),f.start_at)) LIMIT 50
                """,
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("fixtureRef", rs.getString("fixture_ref")),
                        Map.entry("venueName", rs.getString("venue_name")),
                        Map.entry("homeTeamId", SqlUuid.get(rs, "home_team_id")),
                        Map.entry("homeTeamName", rs.getString("home_name")),
                        Map.entry("awayTeamId", SqlUuid.get(rs, "away_team_id")),
                        Map.entry("awayTeamName", rs.getString("away_name")),
                        Map.entry("matchMode", rs.getString("match_mode")),
                        Map.entry("assignedBySystem", rs.getBoolean("assigned_by_system")),
                        Map.entry("startAt", rs.getTimestamp("start_at").toInstant().toString()),
                        Map.entry("status", rs.getString("status")),
                        Map.entry("homeScore", rs.getObject("home_score") == null ? -1 : rs.getInt("home_score")),
                        Map.entry("awayScore", rs.getObject("away_score") == null ? -1 : rs.getInt("away_score")),
                        Map.entry("resultVersion", rs.getInt("result_version"))
                ),id,id,user,user,user
        );
    }

    @GetMapping("/{fixtureId}")
    public Map<String, Object> get(@PathVariable UUID fixtureId) {
        var rows = jdbc.query(
                "SELECT id, fixture_ref, venue_id, resource_id, home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status, home_score, away_score, result_version, verified_at FROM fixtures WHERE id = ?",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("fixtureRef", rs.getString("fixture_ref")),
                        Map.entry("venueId", SqlUuid.get(rs, "venue_id")),
                        Map.entry("homeTeamId", SqlUuid.get(rs, "home_team_id")),
                        Map.entry("awayTeamId", SqlUuid.get(rs, "away_team_id")),
                        Map.entry("matchMode", rs.getString("match_mode")),
                        Map.entry("assignedBySystem", rs.getBoolean("assigned_by_system")),
                        Map.entry("startAt", rs.getTimestamp("start_at").toInstant().toString()),
                        Map.entry("status", rs.getString("status")),
                        Map.entry("homeScore", rs.getObject("home_score") == null ? -1 : rs.getInt("home_score")),
                        Map.entry("awayScore", rs.getObject("away_score") == null ? -1 : rs.getInt("away_score")),
                        Map.entry("resultVersion", rs.getInt("result_version"))
                ),
                fixtureId
        );
        if (rows.isEmpty()) throw ApiException.notFound("FIXTURE_NOT_FOUND", "Fixture not found");
        var user = CurrentUser.require().userId();
        var fixture = requireFixture(fixtureId);
        if (!teamService.isPermanentActiveMember(fixture.homeTeamId(),user)
                && !teamService.isPermanentActiveMember(fixture.awayTeamId(),user))
            venueAccess.requireBookingManager(fixture.venueId(),user);
        var attendance = jdbc.query(
                "SELECT user_id, team_id, method, checked_in_at FROM fixture_attendance WHERE fixture_id = ? ORDER BY checked_in_at",
                (rs, i) -> Map.of("userId", SqlUuid.get(rs, "user_id"), "teamId", SqlUuid.get(rs, "team_id"),
                        "method", rs.getString("method"), "checkedInAt", rs.getTimestamp("checked_in_at").toInstant().toString()),
                fixtureId
        );
        return Map.of("fixture", rows.get(0), "attendance", attendance);
    }

    /** Opens fixture check-in and issues a short-lived hashed QR/code (returned once to venue staff/captains). */
    @PostMapping("/{fixtureId}/open-check-in")
    @Transactional
    public Map<String, Object> openCheckIn(@PathVariable UUID fixtureId) {
        var me = CurrentUser.require();
        FixtureRow f = requireFixtureForUpdate(fixtureId);
        venueAccess.requireBookingManager(f.venueId(), me.userId());
        if (!List.of("SCHEDULED", "CHECK_IN_OPEN").contains(f.status())) {
            throw ApiException.conflict("INVALID_FIXTURE_STATE", "Cannot open check-in in status " + f.status());
        }
        String rawCode = HashUtils.shortCode("CHK") + "-" + HashUtils.randomToken(6);
        Instant exp = clock.instant().plusSeconds(3600);
        jdbc.update("UPDATE fixtures SET status = 'CHECK_IN_OPEN', check_in_token_hash = ?, check_in_expires_at = ?, updated_at = ? WHERE id = ?",
                HashUtils.sha256Hex(rawCode), java.sql.Timestamp.from(exp), java.sql.Timestamp.from(clock.instant()), fixtureId);
        return Map.of("fixtureId", fixtureId, "checkInCode", rawCode, "expiresAt", exp.toString(),
                "note", "QR/code confirms arrival only, not identity or performance.");
    }

    @PostMapping("/{fixtureId}/check-in")
    @Transactional
    public Map<String, Object> checkIn(@PathVariable UUID fixtureId, @Valid @RequestBody CheckInRequest req) {
        var me = CurrentUser.require();
        FixtureRow f = requireFixtureForUpdate(fixtureId);
        if (!"CHECK_IN_OPEN".equals(f.status())) {
            throw ApiException.conflict("CHECK_IN_CLOSED", "Fixture check-in is not open");
        }
        UUID teamId = req.teamId();
        if (!teamId.equals(f.homeTeamId()) && !teamId.equals(f.awayTeamId())) {
            throw ApiException.badRequest("INVALID_TEAM", "Team is not a participant in this fixture");
        }
        UUID checkedUser = Boolean.TRUE.equals(req.staffManual()) && req.userId()!=null ? req.userId() : me.userId();
        if (!teamService.isPermanentActiveMember(teamId, checkedUser)) {
            throw ApiException.forbidden("GUEST_CANNOT_PLAY_RANKED", "Check-in requires active roster membership.");
        }
        String method = "QR_CODE";
        if (Boolean.TRUE.equals(req.staffManual())) {
            venueAccess.requireBookingManager(f.venueId(), me.userId());
            method = "STAFF_MANUAL";
        } else {
            if (req.code() == null || f.tokenHash() == null || !HashUtils.sha256Hex(req.code()).equals(f.tokenHash())) {
                throw ApiException.badRequest("INVALID_CHECK_IN_CODE", "Invalid check-in QR/code");
            }
            if (f.tokenExpiresAt() != null && !f.tokenExpiresAt().isAfter(clock.instant())) {
                throw ApiException.conflict("CHECK_IN_CODE_EXPIRED", "Check-in code has expired");
            }
        }
        UUID targetUserId = (req.userId() != null && "STAFF_MANUAL".equals(method)) ? req.userId() : me.userId();
        Integer dup = jdbc.queryForObject("SELECT COUNT(*) FROM fixture_attendance WHERE fixture_id = ? AND user_id = ?",
                Integer.class, fixtureId, targetUserId);
        if (dup != null && dup > 0) {
            throw ApiException.conflict("DUPLICATE_CHECK_IN", "Player is already checked in for this fixture");
        }
        jdbc.update("INSERT INTO fixture_attendance (id, fixture_id, team_id, user_id, method, verified_by_user_id, checked_in_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), fixtureId, teamId, targetUserId, method,
                "STAFF_MANUAL".equals(method) ? me.userId() : null, java.sql.Timestamp.from(clock.instant()));
        return Map.of("status", "CHECKED_IN", "method", method, "userId", targetUserId);
    }

    /** Independent captain score submissions. Matching submissions verify ONCE; mismatches transition to DISPUTED. */
    @PostMapping("/{fixtureId}/scores")
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String, Object> submitScore(@PathVariable UUID fixtureId, @Valid @RequestBody SubmitScoreRequest req) {
        var me = CurrentUser.require();
        FixtureRow f = requireFixtureForUpdate(fixtureId);
        boolean reconcile = "DISPUTED".equals(f.status()) && participation.disagree(fixtureId);
        if (!reconcile && !List.of("CHECK_IN_OPEN","IN_PROGRESS","RESULT_PENDING").contains(f.status())) {
            throw ApiException.conflict("SCORE_STATE", "Start the match before submitting scores or review the existing result.");
        }
        if (!req.teamId().equals(f.homeTeamId()) && !req.teamId().equals(f.awayTeamId())) {
            throw ApiException.badRequest("INVALID_TEAM", "Team does not belong to this fixture");
        }
        teamService.requireOfficialRepresentative(teamService.requireTeam(req.teamId()), me.userId());
        var opponent = req.teamId().equals(f.homeTeamId()) ? f.awayTeamId() : f.homeTeamId();
        if (teamService.isOfficialRepresentative(opponent,me.userId()))
            throw ApiException.forbidden("INDEPENDENT_SCORE","Each team needs an independent administrator.");
        var format = formatRepo.findById(f.sportFormatId()).orElseThrow();
        ScoreValidator.validate(format, req.homeScore(), req.awayScore());

        Instant now = clock.instant();
        if (!jdbc.queryForList("SELECT id FROM score_submissions WHERE fixture_id=? AND team_id<>? AND submitted_by_user_id=?",fixtureId,req.teamId(),me.userId()).isEmpty())
            throw ApiException.forbidden("INDEPENDENT_SCORE","Two distinct representatives must confirm this result.");
        String ballot = participation.ballot(fixtureId,req.playedUserIds());
        var existing = jdbc.queryForList("""
                SELECT home_score,away_score,score_detail_json FROM score_submissions WHERE fixture_id=? AND team_id=?
                """,fixtureId,req.teamId());
        if (!existing.isEmpty()) {
            var prior = existing.get(0);
            if (!prior.get("home_score").equals(req.homeScore()) || !prior.get("away_score").equals(req.awayScore()))
                throw ApiException.conflict("SCORE_LOCKED","A submitted score cannot be changed by one team.");
            if (ballot.equals(prior.get("score_detail_json"))) return Map.of("status",f.status());
            if (!reconcile) throw ApiException.conflict("BALLOT_LOCKED","Your participation report is already submitted.");
            audit.record(me.userId(),"PARTICIPATION_REVIEW","FIXTURE",fixtureId,f.venueId(),req.teamId(),
                    Map.of("before",prior.get("score_detail_json"),"after",ballot));
            jdbc.update("UPDATE score_submissions SET score_detail_json=?, submitted_by_user_id=?, submitted_at=? WHERE fixture_id=? AND team_id=?",
                    ballot,me.userId(),java.sql.Timestamp.from(now),fixtureId,req.teamId());
            participation.changed(fixtureId);
            return Map.of("status","DISPUTED","participantDispute",participation.disagree(fixtureId));
        }
        jdbc.update("""
                INSERT INTO score_submissions (id,fixture_id,team_id,submitted_by_user_id,home_score,away_score,
                    score_detail_json,evidence_note,submitted_at) VALUES (?,?,?,?,?,?,?,?,?)
                """, UUID.randomUUID(),fixtureId,req.teamId(),me.userId(),req.homeScore(),req.awayScore(),
                ballot,req.evidenceNote(),java.sql.Timestamp.from(now));
        participation.changed(fixtureId);
        var subs = jdbc.query(
                "SELECT team_id, home_score, away_score FROM score_submissions WHERE fixture_id = ?",
                (rs, i) -> new int[]{rs.getInt("home_score"), rs.getInt("away_score")},
                fixtureId
        );
        if (subs.size() < 2) {
            jdbc.update("UPDATE fixtures SET status = 'RESULT_PENDING', updated_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), fixtureId);
            return Map.of("status", "RESULT_PENDING", "waitingForOpponent", true);
        }
        boolean match = subs.get(0)[0] == subs.get(1)[0] && subs.get(0)[1] == subs.get(1)[1];
        boolean rosterMismatch = participation.disagree(fixtureId);
        if (!match || rosterMismatch) {
            jdbc.update("UPDATE fixtures SET status = 'DISPUTED', updated_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), fixtureId);
            schedule.sync(fixtureId,"DISPUTED");
            Integer openDisputes = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM result_disputes WHERE fixture_id = ? AND status = 'OPEN'",
                    Integer.class, fixtureId);
            if (openDisputes == null || openDisputes == 0) {
                jdbc.update("INSERT INTO result_disputes (id, fixture_id, raised_by_user_id, reason, status, created_at) VALUES (?, ?, ?, ?, 'OPEN', ?)",
                        UUID.randomUUID(), fixtureId, me.userId(), rosterMismatch ? "Actual participants disagree" : "Discrepant captain score submissions", java.sql.Timestamp.from(now));
            }
            audit.record(me.userId(), "FIXTURE_RESULT_DISPUTED", "FIXTURE", fixtureId, f.venueId(), null, Map.of());
            return Map.of("status", "DISPUTED", "message", rosterMismatch ? "Review both participant lists. Score changes are locked." : "Scores disagree. Awaiting moderator review.");
        }
        return verifyFixtureInternal(f, subs.get(0)[0], subs.get(0)[1], me.userId(), "Mutual captain score agreement", now);
    }

    /** Moderator resolves a dispute or corrects a verified result, creating a revision and replaying Elo/standings. */
    @PostMapping("/{fixtureId}/resolve")
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String, Object> moderatorResolve(@PathVariable UUID fixtureId, @Valid @RequestBody ResolveScoreRequest req) {
        var me = CurrentUser.require();
        if (!me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("MODERATOR_REQUIRED", "Only a moderator or admin can resolve disputes or correct verified results");
        }
        FixtureRow f = requireFixtureForUpdate(fixtureId);
        if (!List.of("DISPUTED","VERIFIED").contains(f.status()))
            throw ApiException.conflict("RESOLUTION_STATE", "Only disputed or verified results can be corrected.");
        var format = formatRepo.findById(f.sportFormatId()).orElseThrow();
        ScoreValidator.validate(format, req.homeScore(), req.awayScore());
        Instant now = clock.instant();
        var result = verifyFixtureInternal(f, req.homeScore(), req.awayScore(), me.userId(), req.reason(), now);
        jdbc.update("UPDATE result_disputes SET status = 'RESOLVED', moderator_user_id = ?, resolution_note = ?, resolved_at = ? WHERE fixture_id = ? AND status = 'OPEN'",
                me.userId(), req.reason(), java.sql.Timestamp.from(now), fixtureId);
        return result;
    }

    private Map<String, Object> verifyFixtureInternal(FixtureRow f, int homeScore, int awayScore,
                                                      UUID actorId, String reason, Instant now) {
        // Serialise global ranking replays, including corrections to different fixtures.
        jdbc.queryForObject("SELECT id FROM ranking_replay_guard WHERE id=1 FOR UPDATE",Integer.class);
        if (!"VERIFIED".equals(f.status())) participation.record(f.id());
        participation.changed(f.id());
        int nextRev = f.resultVersion() + 1;
        UUID winner = homeScore > awayScore ? f.homeTeamId() : (awayScore > homeScore ? f.awayTeamId() : null);
        boolean isDraw = homeScore == awayScore;
        jdbc.update("UPDATE fixtures SET status = 'VERIFIED', home_score = ?, away_score = ?, winner_team_id = ?, is_draw = ?, result_version = ?, verified_by_user_id = ?, verified_at = ?, updated_at = ? WHERE id = ?",
                homeScore, awayScore, winner, isDraw, nextRev, actorId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), f.id());
        jdbc.update("INSERT INTO result_revisions (id, fixture_id, revision_number, home_score, away_score, reason, actor_user_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), f.id(), nextRev, homeScore, awayScore, reason, actorId, java.sql.Timestamp.from(now));
        schedule.sync(f.id(),"VERIFIED");
        // Rebuild rankings deterministically using a monotonic replay version (avoids cross-fixture hash collisions)
        Integer maxReplay = jdbc.queryForObject("SELECT COALESCE(MAX(replay_version), 0) FROM team_rating_events", Integer.class);
        var replay = rankingService.rebuildAllRankings((maxReplay == null ? 0 : maxReplay) + 1);
        // Deterministically recompute player stats for attendees from verified fixtures so corrections never double-count.
        List<UUID> attendeeIds = jdbc.queryForList("SELECT user_id FROM fixture_participants WHERE fixture_id = ? ORDER BY user_id", UUID.class, f.id());
        for (UUID uid : attendeeIds) {
            var rows = jdbc.query(
                    "SELECT fa.team_id, fx.winner_team_id, fx.is_draw, " +
                    "  fa.was_guest AS is_guest " +
                    "FROM fixture_participants fa JOIN fixtures fx ON fx.id = fa.fixture_id " +
                    "WHERE fa.user_id = ? AND fx.status = 'VERIFIED' AND fx.match_mode IN ('RANKED', 'FRIENDLY')",
                    (rs, i) -> new Object[]{SqlUuid.get(rs, "team_id"), SqlUuid.get(rs, "winner_team_id"),
                            rs.getBoolean("is_draw"), rs.getBoolean("is_guest")},
                    uid
            );
            int appearances = 0, guestApps = 0, wins = 0, draws = 0, losses = 0;
            for (Object[] r : rows) {
                UUID tid = (UUID) r[0];
                UUID wTeam = (UUID) r[1];
                boolean draw = (Boolean) r[2];
                boolean guest = (Boolean) r[3];
                if (guest) {
                    guestApps++;
                } else {
                    appearances++;
                    if (draw) draws++;
                    else if (wTeam != null && wTeam.equals(tid)) wins++;
                    else if (wTeam != null) losses++;
                }
            }
            int decided = wins + draws + losses;
            double winRate = decided == 0 ? 0.0 : Math.round((wins * 10000.0) / decided) / 100.0;
            jdbc.update(
                    "INSERT INTO verified_player_stats (user_id, appearances, guest_appearances, wins, draws, losses, win_rate_pct, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?) AS new_row " +
                    "ON DUPLICATE KEY UPDATE appearances = new_row.appearances, guest_appearances = new_row.guest_appearances, " +
                    "wins = new_row.wins, draws = new_row.draws, losses = new_row.losses, win_rate_pct = new_row.win_rate_pct, updated_at = new_row.updated_at",
                    uid, appearances, guestApps, wins, draws, losses, winRate, java.sql.Timestamp.from(now)
            );
            if (appearances >= 1) {
                rewards.tryGrantMilestone(uid, "FIRST_VERIFIED_MATCH", "FIXTURE:" + f.id(), "First verified match completed");
            }
            if (appearances >= 5) {
                rewards.tryGrantMilestone(uid, "FIVE_VERIFIED_MATCHES", "FIXTURE:" + f.id(), "Five verified matches completed");
            }
            if (appearances >= 10) {
                rewards.tryGrantMilestone(uid, "TEN_VERIFIED_MATCHES", "FIXTURE:" + f.id(), "Ten verified matches completed");
            }
        }
        audit.record(actorId, "FIXTURE_VERIFIED", "FIXTURE", f.id(), f.venueId(), null,
                Map.of("homeScore", homeScore, "awayScore", awayScore, "mode", f.matchMode(), "rev", nextRev));
        return Map.of("status", "VERIFIED", "homeScore", homeScore, "awayScore", awayScore,
                "resultVersion", nextRev, "matchMode", f.matchMode(), "rankingReplay", replay);
    }

    private FixtureRow requireFixture(UUID id) {
        return fetchFixture("SELECT id, venue_id, sport_format_id, home_team_id, away_team_id, match_mode, status, check_in_token_hash, check_in_expires_at, result_version FROM fixtures WHERE id = ?", id);
    }

    private FixtureRow requireFixtureForUpdate(UUID id) {
        return fetchFixture("SELECT id, venue_id, sport_format_id, home_team_id, away_team_id, match_mode, status, check_in_token_hash, check_in_expires_at, result_version FROM fixtures WHERE id = ? FOR UPDATE", id);
    }

    private FixtureRow fetchFixture(String sql, UUID id) {
        var rows = jdbc.query(sql, (rs, i) -> new FixtureRow(
                SqlUuid.get(rs, "id"), SqlUuid.get(rs, "venue_id"),
                SqlUuid.get(rs, "sport_format_id"), SqlUuid.get(rs, "home_team_id"),
                SqlUuid.get(rs, "away_team_id"), rs.getString("match_mode"),
                rs.getString("status"), rs.getString("check_in_token_hash"),
                rs.getTimestamp("check_in_expires_at") != null ? rs.getTimestamp("check_in_expires_at").toInstant() : null,
                rs.getInt("result_version")
        ), id);
        if (rows.isEmpty()) throw ApiException.notFound("FIXTURE_NOT_FOUND", "Fixture not found");
        return rows.get(0);
    }

    private record FixtureRow(UUID id, UUID venueId, UUID sportFormatId, UUID homeTeamId, UUID awayTeamId,
                              String matchMode, String status, String tokenHash, Instant tokenExpiresAt, int resultVersion) {}
    public record CheckInRequest(@NotNull UUID teamId, String code, Boolean staffManual, UUID userId) {}
    public record SubmitScoreRequest(@NotNull UUID teamId, @PositiveOrZero int homeScore, @PositiveOrZero int awayScore,
            String evidenceNote, @jakarta.validation.constraints.Size(max=100) List<@NotNull UUID> playedUserIds) {
        public SubmitScoreRequest(UUID teamId,int homeScore,int awayScore,String evidenceNote) {
            this(teamId,homeScore,awayScore,evidenceNote,List.of());
        }
    }
    public record ResolveScoreRequest(@PositiveOrZero int homeScore, @PositiveOrZero int awayScore, @NotBlank String reason) {}
}
