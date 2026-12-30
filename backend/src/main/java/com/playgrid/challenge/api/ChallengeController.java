package com.playgrid.challenge.api;

import com.playgrid.booking.application.BookingService;
import com.playgrid.booking.domain.Booking;
import com.playgrid.payment.application.PaymentService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.outbox.OutboxService;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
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
 * Open and direct opponent challenges.
 * Central workflow: Captain A books ₹1,600 turf -> publishes ₹800 rival share -> Captain B accepts ->
 * backend transactionally picks exactly one rival, supersedes competing apps, creates MATCH_SHARE obligation
 * (counts_as_venue_receipt=FALSE) and schedules Fixture. If no rival joins, A can keep PRIVATE_FALLBACK.
 */
@RestController
@RequestMapping("/api/v1/challenges")
public class ChallengeController {
    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final AuditService audit;
    private final OutboxService outbox;
    private final Clock clock;
    private final com.playgrid.match.application.FixtureSchedule schedule;

    public ChallengeController(com.playgrid.match.application.FixtureSchedule schedule, JdbcTemplate jdbc, TeamService teamService, BookingService bookingService,
                               PaymentService paymentService, AuditService audit, OutboxService outbox, Clock clock) {
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.audit = audit;
        this.outbox = outbox;
        this.clock = clock;
        this.schedule = schedule;
    }

    @GetMapping
    public List<Map<String, Object>> listOpen(
            @org.springframework.web.bind.annotation.RequestParam(required = false) UUID sportFormatId,
            @org.springframework.web.bind.annotation.RequestParam(required = false) UUID districtId,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(required = false) Long maxSharePaise,
            @org.springframework.web.bind.annotation.RequestParam(required=false) Integer players,
            @org.springframework.web.bind.annotation.RequestParam(required=false) Instant after,
            @org.springframework.web.bind.annotation.RequestParam(required=false) Instant before
    ) {
        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.challenge_ref, c.host_team_id, ht.name AS host_team_name, ht.reliability_score, c.players_per_side, c.target_team_id, c.sport_format_id, c.booking_id, c.venue_id, v.name AS venue_name, c.start_at, c.end_at, c.match_mode, c.total_cost_paise, c.opponent_share_paise, c.status, c.notes, c.expires_at " +
                "FROM challenges c JOIN teams ht ON ht.id = c.host_team_id LEFT JOIN venues v ON v.id = c.venue_id WHERE 1=1");
        java.util.List<Object> params = new java.util.ArrayList<>();
        if (players!=null) {sql.append(" AND c.players_per_side=?"); params.add(players);}
        if (after!=null) {sql.append(" AND c.start_at>=?"); params.add(java.sql.Timestamp.from(after));}
        if (before!=null) {sql.append(" AND c.start_at<?"); params.add(java.sql.Timestamp.from(before));}
        sql.append(" AND (c.status<>'OPEN' OR (c.start_at>UTC_TIMESTAMP(6) AND (c.expires_at IS NULL OR c.expires_at>UTC_TIMESTAMP(6))))");
        if (status != null && !status.isBlank()) {
            if (!"ALL".equalsIgnoreCase(status)) {
                sql.append(" AND c.status = ?");
                params.add(status.trim().toUpperCase());
            }
        }
        if (sportFormatId != null) { sql.append(" AND c.sport_format_id = ?"); params.add(sportFormatId); }
        if (districtId != null) { sql.append(" AND ht.district_id = ?"); params.add(districtId); }
        if (maxSharePaise != null && maxSharePaise >= 0) { sql.append(" AND c.opponent_share_paise <= ?"); params.add(maxSharePaise); }
        sql.append(" ORDER BY c.created_at DESC LIMIT 50");
        return jdbc.query(
                sql.toString(),
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("challengeRef", rs.getString("challenge_ref")),
                        Map.entry("hostTeamId", SqlUuid.get(rs, "host_team_id")),
                        Map.entry("hostTeamName", rs.getString("host_team_name")),
                        Map.entry("playersPerSide",rs.getInt("players_per_side")),
                        Map.entry("hostReliability", rs.getInt("reliability_score")),
                        Map.entry("sportFormatId", SqlUuid.get(rs, "sport_format_id")),
                        Map.entry("matchMode", rs.getString("match_mode")),
                        Map.entry("venueName", rs.getString("venue_name") == null ? "" : rs.getString("venue_name")),
                        Map.entry("startAt", rs.getTimestamp("start_at").toInstant().toString()),
                        Map.entry("endAt", rs.getTimestamp("end_at").toInstant().toString()),
                        Map.entry("totalCostPaise", rs.getLong("total_cost_paise")),
                        Map.entry("opponentSharePaise", rs.getLong("opponent_share_paise")),
                        Map.entry("status", rs.getString("status")),
                        Map.entry("notes", rs.getString("notes") == null ? "" : rs.getString("notes"))
                ), params.toArray()
        );
    }

    @GetMapping("/{challengeId}")
    public Map<String, Object> get(@PathVariable UUID challengeId) {
        var rows = jdbc.query(
                "SELECT id, challenge_ref, host_team_id, target_team_id, sport_format_id, booking_id, venue_id, start_at, end_at, match_mode, total_cost_paise, opponent_share_paise, status, selected_application_id, material_version, notes FROM challenges WHERE id = ?",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("challengeRef", rs.getString("challenge_ref")),
                        Map.entry("hostTeamId", SqlUuid.get(rs, "host_team_id")),
                        Map.entry("sportFormatId", SqlUuid.get(rs, "sport_format_id")),
                        Map.entry("bookingId", SqlUuid.get(rs, "booking_id") == null ? "" : SqlUuid.get(rs, "booking_id").toString()),
                        Map.entry("startAt", rs.getTimestamp("start_at").toInstant().toString()),
                        Map.entry("endAt", rs.getTimestamp("end_at").toInstant().toString()),
                        Map.entry("matchMode", rs.getString("match_mode")),
                        Map.entry("totalCostPaise", rs.getLong("total_cost_paise")),
                        Map.entry("opponentSharePaise", rs.getLong("opponent_share_paise")),
                        Map.entry("status", rs.getString("status")),
                        Map.entry("materialVersion", rs.getInt("material_version"))
                ),
                challengeId
        );
        if (rows.isEmpty()) throw ApiException.notFound("CHALLENGE_NOT_FOUND", "Challenge not found");
        UUID viewer=CurrentUser.getOptional().map(p->p.userId()).orElse(null);
        boolean host=viewer!=null && teamService.isOfficialRepresentative((UUID)rows.get(0).get("hostTeamId"),viewer);
        var apps = jdbc.query(
                "SELECT a.id, a.applicant_team_id, t.name AS team_name, a.status, a.message, a.created_at FROM challenge_applications a JOIN teams t ON t.id = a.applicant_team_id WHERE a.challenge_id = ? AND (? OR a.submitted_by_user_id=?) ORDER BY a.created_at",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "applicantTeamId", SqlUuid.get(rs, "applicant_team_id"),
                        "applicantTeamName", rs.getString("team_name"),
                        "status", rs.getString("status"),
                        "message", rs.getString("message") == null ? "" : rs.getString("message")
                ),
                challengeId,host,viewer
        );
        return Map.of("challenge", rows.get(0), "applications", apps);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateChallengeRequest req) {
        var me = CurrentUser.require();
        Team host = teamService.requireTeam(req.hostTeamId());
        teamService.requireOfficialRepresentative(host, me.userId());
        if (req.playersPerSide()==null || req.playersPerSide()<2 || req.playersPerSide()>30)
            throw ApiException.badRequest("SIDE_SIZE","Choose 2 to 30 players per side.");
        if (req.targetTeamId() != null && req.targetTeamId().equals(host.getId())) {
            throw ApiException.badRequest("SELF_CHALLENGE", "A team cannot challenge itself");
        }
        String mode = req.matchMode() == null ? "FRIENDLY" : req.matchMode().toUpperCase();
        if ("RANKED".equals(mode) && !me.isAdmin()) {
            throw ApiException.forbidden("RANKED_ASSIGNMENT_REQUIRED", "Official ranked fixtures must be system/admin assigned; open challenges are FRIENDLY");
        }
        UUID venueId = req.venueId();
        Instant start, end;
        try {
            start=Instant.parse(req.startAt());
            end=Instant.parse(req.endAt());
        } catch (java.time.DateTimeException invalid) {
            throw ApiException.badRequest("INVALID_SLOT","Provide valid start and end times.");
        }
        long total = req.totalCostPaise();
        if (req.bookingId() != null) {
            Booking b = bookingService.requireBooking(req.bookingId());
            if (!b.getBookedByUserId().equals(me.userId()) && !teamService.isOfficialRepresentative(host.getId(), b.getBookedByUserId())) {
                throw ApiException.forbidden("BOOKING_NOT_OWNED", "Booking does not belong to your team");
            }
            schedule.validateBooking(b.getId(),host.getSportFormatId(),2*req.playersPerSide());
            if (b.getTeamId()!=null && !b.getTeamId().equals(host.getId()))
                throw ApiException.forbidden("BOOKING_TEAM","Booking belongs to a different team.");
            venueId = b.getVenueId();
            start = b.getStartAt();
            end = b.getEndAt();
            total = b.getQuotedTotalPaise();
        }
        if (!start.isAfter(clock.instant()) || !end.isAfter(start))
            throw ApiException.badRequest("INVALID_SLOT","Choose a future match with a positive duration.");
        if (!java.util.Set.of("RANKED","PRACTICE","FRIENDLY").contains(mode))
            throw ApiException.badRequest("INVALID_MODE","Unsupported match mode.");
        if (req.opponentSharePaise() > total) {
            throw ApiException.badRequest("INVALID_SHARE", "Opponent share cannot exceed total booking cost");
        }
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        String ref = HashUtils.shortCode("PG-CH");
        jdbc.update(
                "INSERT INTO challenges (id, players_per_side, challenge_ref, host_team_id, target_team_id, created_by_user_id, sport_format_id, booking_id, venue_id, start_at, end_at, match_mode, total_cost_paise, opponent_share_paise, payment_recipient_user_id, payment_due_at, notes, material_version, status, expires_at, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 'OPEN', ?, ?, ?)",
                id, req.playersPerSide(), ref, host.getId(), req.targetTeamId(), me.userId(), host.getSportFormatId(), req.bookingId(),
                venueId, java.sql.Timestamp.from(start), java.sql.Timestamp.from(end), mode,
                total, req.opponentSharePaise(), me.userId(), java.sql.Timestamp.from(start.minusSeconds(3600)),
                req.notes(), java.sql.Timestamp.from(start), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        audit.record(me.userId(), "CHALLENGE_CREATED", "CHALLENGE", id, venueId, host.getId(),
                Map.of("ref", ref, "sharePaise", req.opponentSharePaise(), "totalPaise", total));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "challengeRef", ref, "status", "OPEN"));
    }

    @PostMapping("/{challengeId}/applications")
    @Transactional
    public ResponseEntity<Map<String, Object>> apply(@PathVariable UUID challengeId, @Valid @RequestBody ApplyChallengeRequest req) {
        var me = CurrentUser.require();
        Team applicant = teamService.requireTeam(req.applicantTeamId());
        teamService.requireOfficialRepresentative(applicant, me.userId());
        var rows = jdbc.query(
                "SELECT host_team_id, status, start_at, end_at, material_version FROM challenges WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "host_team_id"), rs.getString("status"),
                        rs.getTimestamp("start_at").toInstant(), rs.getTimestamp("end_at").toInstant(), rs.getInt("material_version")},
                challengeId
        );
        if (rows.isEmpty()) throw ApiException.notFound("CHALLENGE_NOT_FOUND", "Challenge not found");
        UUID hostTeamId = (UUID) rows.get(0)[0];
        if (!"OPEN".equals(rows.get(0)[1])) throw ApiException.conflict("CHALLENGE_NOT_OPEN", "Challenge is no longer open");
        if (hostTeamId.equals(applicant.getId())) throw ApiException.badRequest("SELF_CHALLENGE", "Cannot apply to your own challenge");
        requireAvailable(challengeId,applicant);
        if (!jdbc.queryForList("SELECT id FROM challenge_applications WHERE challenge_id=? AND applicant_team_id=? AND status='PENDING'",challengeId,applicant.getId()).isEmpty())
            throw ApiException.conflict("DUPLICATE_APPLICATION","Your team already applied.");
        // Check no shared active permanent players between host and applicant
        Integer shared = jdbc.queryForObject(
                "SELECT COUNT(*) FROM team_memberships a JOIN team_memberships b ON a.user_id = b.user_id " +
                "WHERE a.team_id = ? AND b.team_id = ? AND a.status = 'ACTIVE' AND b.status = 'ACTIVE'",
                Integer.class, hostTeamId, applicant.getId());
        if (shared != null && shared > 0) {
            throw ApiException.conflict("SHARED_LINEUP_PLAYER", "Host and applicant teams share an active member; cannot play each other");
        }
        UUID appId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO challenge_applications (id, challenge_id, applicant_team_id, submitted_by_user_id, material_version, message, status, created_at) VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?)",
                appId, challengeId, applicant.getId(), me.userId(), (Integer) rows.get(0)[4], req.message(), java.sql.Timestamp.from(clock.instant())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("applicationId", appId, "status", "PENDING"));
    }

    /** Transactionally selects at most one opponent application, supersedes others, creates MATCH_SHARE obligation & Fixture. */
    @PostMapping("/{challengeId}/applications/{applicationId}/accept")
    @Transactional
    public Map<String, Object> acceptApplication(@PathVariable UUID challengeId, @PathVariable UUID applicationId) {
        var me = CurrentUser.require();
        // Row-level lock on challenge prevents concurrent double-selection!
        var cRows = jdbc.query(
                "SELECT id, host_team_id, created_by_user_id, sport_format_id, booking_id, venue_id, start_at, end_at, match_mode, opponent_share_paise, payment_recipient_user_id, payment_due_at, status FROM challenges WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{
                        SqlUuid.get(rs, "id"), SqlUuid.get(rs, "host_team_id"),
                        SqlUuid.get(rs, "created_by_user_id"), SqlUuid.get(rs, "sport_format_id"),
                        SqlUuid.get(rs, "booking_id"), SqlUuid.get(rs, "venue_id"),
                        rs.getTimestamp("start_at").toInstant(), rs.getTimestamp("end_at").toInstant(),
                        rs.getString("match_mode"), rs.getLong("opponent_share_paise"),
                        SqlUuid.get(rs, "payment_recipient_user_id"),
                        rs.getTimestamp("payment_due_at") != null ? rs.getTimestamp("payment_due_at").toInstant() : null,
                        rs.getString("status")
                },
                challengeId
        );
        if (cRows.isEmpty()) throw ApiException.notFound("CHALLENGE_NOT_FOUND", "Challenge not found");
        Object[] c = cRows.get(0);
        UUID hostTeamId = (UUID) c[1];
        Team host = teamService.requireTeam(hostTeamId);
        teamService.requireOfficialRepresentative(host, me.userId());
        if (!"OPEN".equals(c[12])) {
            throw ApiException.conflict("CHALLENGE_ALREADY_MATCHED", "Challenge already has a selected opponent or is closed");
        }

        var aRows = jdbc.query(
                "SELECT applicant_team_id, submitted_by_user_id, status FROM challenge_applications WHERE id = ? AND challenge_id = ?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "applicant_team_id"), SqlUuid.get(rs, "submitted_by_user_id"), rs.getString("status")},
                applicationId, challengeId
        );
        if (aRows.isEmpty()) throw ApiException.notFound("APPLICATION_NOT_FOUND", "Application not found");
        if (!"PENDING".equals(aRows.get(0)[2])) throw ApiException.conflict("APPLICATION_NOT_PENDING", "Application is no longer pending");

        UUID awayTeamId = (UUID) aRows.get(0)[0];
        UUID awayRepId = (UUID) aRows.get(0)[1];
        Team away=teamService.requireTeam(awayTeamId);
        requireAvailable(challengeId,away);
        teamService.requireOfficialRepresentative(away,awayRepId);
        if (c[4]!=null) {
            int size=jdbc.queryForObject("SELECT COALESCE(players_per_side,2) FROM challenges WHERE id=?",Integer.class,challengeId);
            schedule.validateBooking((UUID)c[4],host.getSportFormatId(),size*2);
        }
        schedule.reserveTeams(hostTeamId,awayTeamId,challengeId,java.sql.Timestamp.from((Instant)c[6]),java.sql.Timestamp.from((Instant)c[7]));
        Instant now = clock.instant();

        jdbc.update("UPDATE challenges SET status = 'MATCHED', selected_application_id = ?, updated_at = ? WHERE id = ?",
                applicationId, java.sql.Timestamp.from(now), challengeId);
        jdbc.update("UPDATE challenge_applications SET status = 'SELECTED', responded_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now), applicationId);
        jdbc.update("UPDATE challenge_applications SET status = 'SUPERSEDED', responded_at = ? WHERE challenge_id = ? AND id <> ? AND status = 'PENDING'",
                java.sql.Timestamp.from(now), challengeId, applicationId);

        UUID bookingId = (UUID) c[4];
        UUID venueId = (UUID) c[5];
        long sharePaise = (Long) c[9];
        UUID obligationId = null;
        if (bookingId != null && sharePaise > 0) {
            obligationId = paymentService.createMatchShareObligation(
                    bookingId, awayRepId, awayTeamId, (UUID) c[10], hostTeamId, sharePaise,
                    "Direct opponent share for challenge (pay Captain A directly outside PlayGrid)",
                    (Instant) c[11], "challenge-share:" + challengeId
            );
        }

        UUID fixtureId = null;
        if (bookingId != null && venueId != null) {
            Booking b = bookingService.requireBooking(bookingId);
            fixtureId = UUID.randomUUID();
            String fixRef = HashUtils.shortCode("PG-F");
            jdbc.update(
                    "INSERT INTO fixtures (id, fixture_ref, challenge_id, booking_id, venue_id, resource_id, sport_format_id, home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status, created_at, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, ?, ?, 'DRAFT', ?, ?)",
                    fixtureId, fixRef, challengeId, bookingId, venueId, b.getResourceId(),
                    (UUID) c[3], hostTeamId, awayTeamId, (String) c[8],
                    java.sql.Timestamp.from((Instant) c[6]), java.sql.Timestamp.from((Instant) c[7]),
                    java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
            );
        }

        audit.record(me.userId(), "CHALLENGE_OPPONENT_SELECTED", "CHALLENGE", challengeId, venueId, hostTeamId,
                Map.of("awayTeamId", awayTeamId.toString(), "sharePaise", sharePaise));
        outbox.enqueue("CHALLENGE_MATCHED", "CHALLENGE", challengeId, Map.of(
                "challengeId", challengeId.toString(),
                "awayCaptainId", awayRepId.toString(),
                "hostTeamName", host.getName(),
                "sharePaise", sharePaise
        ));
        return Map.of(
                "status", "MATCHED",
                "selectedApplicationId", applicationId,
                "awayTeamId", awayTeamId,
                "matchShareObligationId", obligationId == null ? "" : obligationId.toString(),
                "fixtureId", fixtureId == null ? "" : fixtureId.toString()
        );
    }

    /** If no opponent joins, host captain retains original booking privately (no cancellation, full ₹1,600 kept). */
    @PostMapping("/{challengeId}/private-fallback")
    @Transactional
    public Map<String, Object> privateFallback(@PathVariable UUID challengeId) {
        var me = CurrentUser.require();
        var rows = jdbc.query("SELECT host_team_id, booking_id, total_cost_paise FROM challenges WHERE id = ? FOR UPDATE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "host_team_id"), SqlUuid.get(rs, "booking_id"), rs.getLong("total_cost_paise")},
                challengeId);
        if (rows.isEmpty()) throw ApiException.notFound("CHALLENGE_NOT_FOUND", "Challenge not found");
        Team host = teamService.requireTeam((UUID) rows.get(0)[0]);
        teamService.requireOfficialRepresentative(host, me.userId());
        Instant now = clock.instant();
        if (jdbc.update("UPDATE challenges SET status = 'PRIVATE_FALLBACK', updated_at = ? WHERE id = ? AND status IN ('OPEN','EXPIRED')",
                java.sql.Timestamp.from(now), challengeId)!=1)
            throw ApiException.conflict("CHALLENGE_CLOSED","This challenge is no longer available for fallback.");
        jdbc.update("UPDATE challenge_applications SET status = 'SUPERSEDED', responded_at = ? WHERE challenge_id = ? AND status = 'PENDING'",
                java.sql.Timestamp.from(now), challengeId);
        audit.record(me.userId(), "CHALLENGE_PRIVATE_FALLBACK", "CHALLENGE", challengeId, null, host.getId(), Map.of());
        return Map.of("status", "PRIVATE_FALLBACK", "bookingPreserved", rows.get(0)[1] != null, "hostNetCostPaise", rows.get(0)[2]);
    }

    private void requireAvailable(UUID challenge,Team applicant) {
        if (jdbc.queryForList("""
                SELECT id FROM challenges WHERE id=? AND status='OPEN' AND start_at>?
                AND (expires_at IS NULL OR expires_at>?) AND sport_format_id=?
                AND (target_team_id IS NULL OR target_team_id=?) FOR UPDATE
                """,challenge,java.sql.Timestamp.from(clock.instant()),java.sql.Timestamp.from(clock.instant()),
                applicant.getSportFormatId(),applicant.getId()).isEmpty())
            throw ApiException.conflict("CHALLENGE_UNAVAILABLE","Check the deadline, invited team and sport.");
    }

    public record CreateChallengeRequest(@NotNull UUID hostTeamId, UUID targetTeamId, UUID bookingId, UUID venueId,
                                         @NotBlank String startAt, @NotBlank String endAt, String matchMode,
                                         @PositiveOrZero long totalCostPaise, @PositiveOrZero long opponentSharePaise,
                                         String notes,Integer playersPerSide) {}
    public record ApplyChallengeRequest(@NotNull UUID applicantTeamId, String message) {}
}
