package com.playgrid.matchmaking.api;

import com.playgrid.identity.persistence.UserBlockRepository;
import com.playgrid.matchmaking.domain.MatchmakingEngine;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.shared.util.MoneyUtils;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.team.domain.Team;
import com.playgrid.team.persistence.TeamMembershipRepository;
import com.playgrid.team.persistence.TeamRepository;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.persistence.VenueRepository;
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

@RestController
@RequestMapping("/api/v1/play-now")
public class MatchmakingController {
    private final TeamRepository teamRepo;
    private final TeamMembershipRepository memberRepo;
    private final VenueRepository venueRepo;
    private final DistrictRepository districtRepo;
    private final SportFormatRepository formatRepo;
    private final UserBlockRepository blockRepo;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public MatchmakingController(TeamRepository teamRepo, TeamMembershipRepository memberRepo,
                                 VenueRepository venueRepo, DistrictRepository districtRepo,
                                 SportFormatRepository formatRepo, UserBlockRepository blockRepo,
                                 JdbcTemplate jdbc, Clock clock) {
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.venueRepo = venueRepo;
        this.districtRepo = districtRepo;
        this.formatRepo = formatRepo;
        this.blockRepo = blockRepo;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @PostMapping("/requests")
    @Transactional
    public ResponseEntity<Map<String, Object>> createPlayRequest(@Valid @RequestBody PlayRequestInput req) {
        var me = CurrentUser.require();
        Instant start = Instant.parse(req.windowStartAt());
        Instant end = Instant.parse(req.windowEndAt());
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("INVALID_WINDOW", "windowEndAt must be after windowStartAt");
        }
        var district = districtRepo.findById(req.districtId())
                .orElseThrow(() -> ApiException.notFound("DISTRICT_NOT_FOUND", "District not found"));
        var format = formatRepo.findById(req.sportFormatId())
                .orElseThrow(() -> ApiException.notFound("FORMAT_NOT_FOUND", "Sport format not found"));
        String intent = req.intent() != null ? req.intent().toUpperCase() : "FRIENDLY";
        int size = format.isTeamBased() && req.playersPerSide() != null ? req.playersPerSide() : format.getTeamSize();
        if (format.isTeamBased() && size < 2) {
            throw ApiException.badRequest("INVALID_MATCH_FORMAT", "Team sports require at least 2 players per side. Use court sports for 1v1 singles.");
        }
        if (size > 30 || size < 1) {
            throw ApiException.badRequest("GROUP_SIZE", "Choose a valid number of players per side.");
        }
        String entryMode = req.entryMode() != null && !req.entryMode().isBlank()
                ? req.entryMode().trim().toUpperCase()
                : (format.isTeamBased() ? "TEAM" : (req.teamId() != null ? "TEAM" : (req.groupSize() != null && req.groupSize() > 1 ? "GROUP" : "FREE_AGENT")));
        if (!List.of("FREE_AGENT", "GROUP", "TEAM").contains(entryMode)) {
            throw ApiException.badRequest("INVALID_ENTRY_MODE", "Entry mode must be FREE_AGENT, GROUP, or TEAM.");
        }
        if (format.isTeamBased() && !"TEAM".equals(entryMode)) {
            throw ApiException.badRequest("TEAM_REQUIRED_FOR_SPORT",
                    "Team sports require a registered team. Join a local team first (max 3 active teams across sports), and ask your team leader to schedule the match.");
        }
        if ("TEAM".equals(entryMode) && req.teamId() == null) {
            throw ApiException.badRequest("TEAM_REQUIRED", "Select a registered team for team matchmaking.");
        }
        if (req.teamId() != null) {
            var membership = memberRepo.findByTeamIdAndUserIdAndStatus(req.teamId(), me.userId(), "ACTIVE")
                    .orElseThrow(() -> ApiException.forbidden("TEAM_REQUIRED", "Join the team before requesting a game."));
            if (format.isTeamBased() && (!membership.isPermanent()
                    || !List.of("ADMIN", "CO_ADMIN", "CAPTAIN").contains(membership.getRole()))) {
                throw ApiException.forbidden("TEAM_LEADER_REQUIRED",
                        "Only your team leader (Admin, Co-Admin, or Captain) can schedule matches for this team.");
            }
            if (jdbc.queryForObject("""
                    SELECT COUNT(*) FROM teams t JOIN sport_formats f ON t.sport_format_id=f.id
                    WHERE t.id=? AND t.status='ACTIVE' AND f.sport_id=? AND f.team_based
                    """, Integer.class, req.teamId(), format.getSportId()) != 1) {
                throw ApiException.badRequest("TEAM_SPORT", "Select an active team registered for this sport.");
            }
        }
        int groupSize;
        if ("GROUP".equals(entryMode)) {
            groupSize = req.groupSize() == null ? 0 : req.groupSize();
            if (groupSize < 2 || groupSize > size) {
                throw ApiException.badRequest("GROUP_SIZE", "A group must have between 2 and " + size + " players for this side size.");
            }
        } else if ("TEAM".equals(entryMode)) {
            groupSize = req.groupSize() == null ? size : Math.min(size, Math.max(1, req.groupSize()));
        } else {
            groupSize = 1;
        }
        double lat = req.originLat() != null ? req.originLat() : district.getCenterLat();
        double lon = req.originLon() != null ? req.originLon() : district.getCenterLon();
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO play_requests (id, requester_user_id, team_id, existing_booking_id, sport_format_id, intent, window_start_at, window_end_at, duration_min, district_id, origin_lat, origin_lon, max_radius_km, max_price_per_person_paise, skill_band, preferred_position, goalkeeper_opt_in, allow_relaxed_format, status, expires_at, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'OPEN', ?, ?, ?)",
                id, me.userId(), req.teamId(), req.existingBookingId(), format.getId(), intent,
                java.sql.Timestamp.from(start), java.sql.Timestamp.from(end),
                req.durationMin() != null ? req.durationMin() : format.getExpectedDurationMin(),
                district.getId(), lat, lon,
                req.maxRadiusKm() != null ? req.maxRadiusKm() : 25.0,
                req.maxPricePerPersonPaise() != null ? req.maxPricePerPersonPaise() : 30000L,
                req.skillBand() != null ? req.skillBand() : 1200,
                req.preferredPosition(), Boolean.TRUE.equals(req.goalkeeperOptIn()),
                Boolean.TRUE.equals(req.allowRelaxedFormat()),
                java.sql.Timestamp.from(end), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        jdbc.update("UPDATE play_requests SET group_size = ?, players_per_side = ?, entry_mode = ? WHERE id = ?", groupSize, size, entryMode, id);
        // Check existing open challenges / group matches immediately
        List<Map<String, Object>> matchingChallenges = jdbc.query(
                "SELECT c.id, c.challenge_ref, c.start_at, c.end_at, c.opponent_share_paise FROM challenges c " +
                "JOIN sport_formats sf ON sf.id = c.sport_format_id " +
                "WHERE c.status = 'OPEN' AND sf.sport_id = ? AND c.start_at < ? AND c.end_at > ? LIMIT 5",
                (rs, i) -> Map.of(
                        "challengeId", SqlUuid.get(rs, "id"),
                        "challengeRef", rs.getString("challenge_ref"),
                        "startAt", rs.getTimestamp("start_at").toInstant().toString(),
                        "opponentSharePaise", rs.getLong("opponent_share_paise")
                ),
                format.getSportId(), java.sql.Timestamp.from(end), java.sql.Timestamp.from(start)
        );
        int requiredPlayers = size * 2;
        long quoteEstimatePaise = 160000L;
        var budget = MatchmakingEngine.budgetCheck(quoteEstimatePaise,
                req.maxPricePerPersonPaise() != null ? req.maxPricePerPersonPaise() : 30000L, requiredPlayers);
        String suggestion = matchingChallenges.isEmpty()
                ? "Saved as time-limited open request. Consider widening radius/time or changing team size only with fresh consent from all players."
                : "Found " + matchingChallenges.size() + " compatible open challenge(s).";
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "requestId", id,
                "status", "OPEN",
                "entryMode", entryMode,
                "format", jdbc.queryForObject("SELECT name FROM sports WHERE id=?", String.class, format.getSportId()),
                "playersPerSide", size,
                "matchingOpenChallenges", matchingChallenges,
                "budgetEstimate", budget,
                "suggestion", suggestion
        ));
    }

    @GetMapping("/requests/mine")
    public List<Map<String, Object>> myRequests() {
        var me = CurrentUser.require();
        return jdbc.query(
                "SELECT id, group_size, players_per_side, entry_mode, sport_format_id, intent, window_start_at, window_end_at, max_radius_km, max_price_per_person_paise, skill_band, status FROM play_requests WHERE requester_user_id = ? ORDER BY created_at DESC",
                (rs, i) -> Map.<String, Object>ofEntries(
                        Map.entry("id", SqlUuid.get(rs, "id")),
                        Map.entry("sportFormatId", SqlUuid.get(rs, "sport_format_id")),
                        Map.entry("intent", rs.getString("intent")),
                        Map.entry("groupSize", rs.getInt("group_size")),
                        Map.entry("playersPerSide", rs.getInt("players_per_side")),
                        Map.entry("entryMode", java.util.Objects.toString(rs.getString("entry_mode"), "FREE_AGENT")),
                        Map.entry("windowStartAt", rs.getTimestamp("window_start_at").toInstant().toString()),
                        Map.entry("windowEndAt", rs.getTimestamp("window_end_at").toInstant().toString()),
                        Map.entry("maxRadiusKm", rs.getDouble("max_radius_km")),
                        Map.entry("maxPricePerPersonPaise", rs.getLong("max_price_per_person_paise")),
                        Map.entry("skillBand", rs.getInt("skill_band")),
                        Map.entry("status", rs.getString("status"))
                ),
                me.userId()
        );
    }

    /** Explainable team opponent recommendations using 50% rating + 20% distance + 20% time + 10% new opponent. */
    @PostMapping("/recommend-opponents")
    public List<MatchmakingEngine.ScoredCandidate> recommendOpponents(@Valid @RequestBody RecommendRequest req) {
        var me = CurrentUser.require();
        Team host = teamRepo.findById(req.hostTeamId())
                .orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND", "Host team not found"));
        var hostDistrict = districtRepo.findById(host.getDistrictId()).orElseThrow();
        Instant start = Instant.parse(req.windowStartAt());
        Instant end = Instant.parse(req.windowEndAt());
        int needed = req.playersPerSide() == null ? 1 : req.playersPerSide();
        if (needed < 1 || needed > 30 || !end.isAfter(start))
            throw ApiException.badRequest("MATCH_QUERY","Invalid side size or match time.");
        if (memberRepo.findByTeamIdAndUserIdAndStatus(host.getId(),me.userId(),"ACTIVE").isEmpty())
            throw ApiException.forbidden("TEAM_REQUIRED","Choose one of your teams.");
        var candidates = jdbc.query("""
                SELECT t.id,t.name,t.elo_rating,d.center_lat,d.center_lon,
                    (SELECT COUNT(*) FROM team_memberships m WHERE m.team_id=t.id AND m.status='ACTIVE' AND m.is_permanent) available,
                    EXISTS(SELECT 1 FROM fixtures f WHERE ((f.home_team_id=? AND f.away_team_id=t.id)
                        OR (f.home_team_id=t.id AND f.away_team_id=?)) AND f.status='VERIFIED') recent
                FROM teams t JOIN districts d ON d.id=t.district_id JOIN sport_formats sf ON sf.id=t.sport_format_id
                WHERE t.id<>? AND t.status='ACTIVE' AND sf.sport_id=(SELECT sport_id FROM sport_formats WHERE id=?)
                  AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE (b.blocker_id=? AND b.blocked_id=t.captain_user_id)
                        OR (b.blocker_id=t.captain_user_id AND b.blocked_id=?))
                  AND NOT EXISTS (SELECT 1 FROM fixtures busy WHERE (busy.home_team_id=t.id OR busy.away_team_id=t.id)
                        AND busy.status NOT IN ('CANCELLED','EXPIRED','ABANDONED') AND busy.start_at<? AND busy.end_at>?)
                HAVING available >= ? ORDER BY ABS(t.elo_rating-?),t.id LIMIT 250
                """, (r,i) -> new MatchmakingEngine.CandidateTeam(SqlUuid.get(r,"id"),r.getString("name"),
                    host.getSportFormatId(),r.getInt("elo_rating"),r.getDouble("center_lat"),r.getDouble("center_lon"),
                    start,end,false,r.getBoolean("recent"),r.getInt("available"),needed),
                host.getId(),host.getId(),host.getId(),host.getSportFormatId(),me.userId(),me.userId(),
                java.sql.Timestamp.from(end),java.sql.Timestamp.from(start),needed,host.getEloRating());
        return MatchmakingEngine.scoreCandidates(new MatchmakingEngine.MatchQuery(
                host.getId(), host.getSportFormatId(), host.getEloRating(),
                hostDistrict.getCenterLat(), hostDistrict.getCenterLon(),
                req.maxRadiusKm() != null ? req.maxRadiusKm() : 60.0,
                start, end, 400
        ), candidates);
    }

    /** Creates a versioned balanced-sides proposal from willing players/parties with deterministic paise split. */
    @PostMapping("/proposals")
    @Transactional
    public ResponseEntity<Map<String, Object>> createProposal(@Valid @RequestBody CreateProposalRequest req) {
        var format = formatRepo.findById(req.sportFormatId())
                .orElseThrow(() -> ApiException.notFound("FORMAT_NOT_FOUND", "Sport format not found"));
        List<MatchmakingEngine.PlayerGroup> groups = req.parties().stream()
                .map(p -> new MatchmakingEngine.PlayerGroup(p.partyKey(),
                        p.players().stream().map(pl -> new MatchmakingEngine.PlayerSlot(
                                pl.userId(), pl.displayName(), pl.skillBand(), pl.goalkeeperOptIn())).toList()))
                .toList();
        int targetPerSide = req.overridePlayersPerSide() != null ? req.overridePlayersPerSide() : format.getTeamSize();
        if (targetPerSide > 30 || targetPerSide < 1
                || (!format.isTeamBased() && targetPerSide != format.getTeamSize()))
            throw ApiException.badRequest("SIDE_SIZE", "Invalid number of players.");
        MatchmakingEngine.BalancedSides sides = MatchmakingEngine.balanceTwoSides(groups, targetPerSide, req.totalQuotePaise());
        List<Long> allShares = MoneyUtils.splitEqualPaise(req.totalQuotePaise(), targetPerSide * 2);
        long minShare = allShares.stream().mapToLong(Long::longValue).min().orElse(0L);
        long maxShare = allShares.stream().mapToLong(Long::longValue).max().orElse(0L);
        Instant now = clock.instant();
        UUID proposalId = UUID.randomUUID();
        String expl = JsonUtils.toJson(Map.of("note", sides.note(), "skillDiff", sides.skillDiff()));
        String sidesJson = JsonUtils.toJson(sides);
        jdbc.update(
                "INSERT INTO match_proposals (id, sport_format_id, venue_id, resource_id, start_at, end_at, total_price_paise, per_person_min_paise, per_person_max_paise, required_players, match_score, explanation_json, sides_json, material_version, status, expires_at, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 'PENDING', ?, ?, ?)",
                proposalId, format.getId(), req.venueId(), req.resourceId(),
                java.sql.Timestamp.from(Instant.parse(req.startAt())),
                java.sql.Timestamp.from(Instant.parse(req.endAt())),
                req.totalQuotePaise(), minShare, maxShare, targetPerSide * 2,
                Math.max(0.0, 100.0 - sides.skillDiff() * 0.2), expl, sidesJson,
                java.sql.Timestamp.from(now.plusSeconds(1800)),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "proposalId", proposalId,
                "materialVersion", 1,
                "perPersonMinPaise", minShare,
                "perPersonMaxPaise", maxShare,
                "balancedSides", sides
        ));
    }

    /** Material change (price/date/format) increments material_version and invalidates prior acceptances. */
    @PostMapping("/proposals/{proposalId}/revise")
    @Transactional
    public Map<String, Object> reviseProposal(@PathVariable UUID proposalId, @Valid @RequestBody ReviseProposalRequest req) {
        Proposal current = lockForParticipant(proposalId);
        Integer curVer = current.materialVersion();
        if (curVer == null) throw ApiException.notFound("PROPOSAL_NOT_FOUND", "Proposal not found");
        int nextVer = curVer + 1;
        jdbc.update("UPDATE match_proposals SET total_price_paise = ?, start_at = ?, end_at = ?, material_version = ?, updated_at = ? WHERE id = ?",
                req.totalQuotePaise(), java.sql.Timestamp.from(Instant.parse(req.startAt())),
                java.sql.Timestamp.from(Instant.parse(req.endAt())), nextVer, java.sql.Timestamp.from(clock.instant()), proposalId);
        return Map.of("proposalId", proposalId, "materialVersion", nextVer, "previousAcceptancesInvalidated", true);
    }

    public record Proposal(UUID id, int materialVersion, String format, String venueName,
                           Instant startAt, Instant endAt, Instant expiresAt, int requiredPlayers,
                           int acceptedPlayers, double matchScore, long sharePaise, String decision) {}

    // Use the exact sideA + sideB ordering used by MatchmakingEngine when distributing residual paise.
    private List<Proposal> participantProposals(UUID id) {
        UUID userId = CurrentUser.require().userId();
        String uidStr = userId.toString();
        String sql = """
                SELECT p.id, p.material_version, (SELECT name FROM sports WHERE id=sf.sport_id) AS format_name, v.name AS venue_name,
                       p.start_at, p.end_at, p.expires_at, p.required_players, p.match_score,
                       p.total_price_paise, p.sides_json,
                       (SELECT COUNT(*) FROM proposal_acceptances a WHERE a.proposal_id=p.id
                          AND a.material_version=p.material_version) AS accepted,
                       CASE WHEN EXISTS (SELECT 1 FROM proposal_acceptances a WHERE a.proposal_id=p.id
                          AND a.material_version=p.material_version AND a.user_id=?)
                          THEN 'ACCEPTED'
                          WHEN EXISTS (SELECT 1 FROM proposal_declines d WHERE d.proposal_id=p.id
                          AND d.material_version=p.material_version AND d.user_id=?)
                          THEN 'DECLINED' ELSE 'PENDING' END AS decision
                  FROM match_proposals p JOIN sport_formats sf ON sf.id=p.sport_format_id
                  LEFT JOIN venues v ON v.id=p.venue_id AND v.approval_status='APPROVED'
                 WHERE p.status='PENDING' AND p.expires_at>?
                   AND (? IS NULL OR p.id=?)
                 ORDER BY p.created_at DESC LIMIT 200
                """;
        List<Proposal> rows = jdbc.query(sql, (rs, i) -> {
            int ordinal = findParticipantOrdinal(rs.getString("sides_json"), uidStr);
            if (ordinal < 0) return null;
            int required = rs.getInt("required_players");
            List<Long> shares = MoneyUtils.splitEqualPaise(rs.getLong("total_price_paise"), required);
            if (ordinal >= shares.size()) return null;
            return new Proposal(
                    com.playgrid.shared.db.SqlUuid.get(rs, "id"),
                    rs.getInt("material_version"),
                    rs.getString("format_name"),
                    rs.getString("venue_name"),
                    rs.getTimestamp("start_at").toInstant(),
                    rs.getTimestamp("end_at").toInstant(),
                    rs.getTimestamp("expires_at").toInstant(),
                    required,
                    rs.getInt("accepted"),
                    rs.getDouble("match_score"),
                    shares.get(ordinal),
                    rs.getString("decision"));
        }, userId, userId, java.sql.Timestamp.from(clock.instant()), id, id);
        return rows.stream().filter(java.util.Objects::nonNull).limit(50).toList();
    }

    private int findParticipantOrdinal(String sidesJson, String userIdStr) {
        try {
            var root = JsonUtils.mapper().readTree(sidesJson);
            int idx = 0;
            for (String key : List.of("sideA", "sideB")) {
                var arr = root.path(key);
                if (arr.isArray()) {
                    for (var slot : arr) {
                        if (userIdStr.equals(slot.path("userId").asText())) return idx;
                        idx++;
                    }
                }
            }
        } catch (Exception ignored) {
            return -1;
        }
        return -1;
    }

    @GetMapping("/proposals/mine")
    public List<Proposal> proposals() {
        return participantProposals(null);
    }

    private Proposal lockForParticipant(UUID id) {
        jdbc.queryForList("SELECT id FROM match_proposals WHERE id=? FOR UPDATE", UUID.class, id);
        return participantProposals(id).stream().findFirst().orElseThrow(() ->
                ApiException.notFound("PROPOSAL_NOT_FOUND", "No active proposal for this player."));
    }

    @PostMapping("/proposals/{proposalId}/accept")
    @Transactional
    public Map<String, Object> acceptProposal(@PathVariable UUID proposalId, @Valid @RequestBody AcceptProposalRequest req) {
        Proposal p = checkDecision(proposalId, req, "DECLINED");
        jdbc.update("INSERT IGNORE INTO proposal_acceptances (id, proposal_id, user_id, material_version, share_paise, accepted_at) VALUES (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), proposalId, CurrentUser.require().userId(), p.materialVersion(), p.sharePaise(), java.sql.Timestamp.from(clock.instant()));
        return Map.of("proposalId", proposalId, "acceptedVersion", p.materialVersion(), "sharePaise", p.sharePaise());
    }

    @PostMapping("/proposals/{proposalId}/decline")
    @Transactional
    public Map<String, Object> declineProposal(@PathVariable UUID proposalId, @Valid @RequestBody AcceptProposalRequest req) {
        Proposal p = checkDecision(proposalId, req, "ACCEPTED");
        jdbc.update("INSERT IGNORE INTO proposal_declines (proposal_id, user_id, material_version) VALUES (?, ?, ?)",
                proposalId, CurrentUser.require().userId(), p.materialVersion());
        return Map.of("proposalId", proposalId, "declinedVersion", p.materialVersion());
    }

    private Proposal checkDecision(UUID id, AcceptProposalRequest req, String opposite) {
        Proposal p = lockForParticipant(id);
        if (req.expectedMaterialVersion() != p.materialVersion()) {
            throw ApiException.conflict("PROPOSAL_VERSION_STALE", "Terms changed. Refresh and review the new proposal.");
        }
        if (opposite.equals(p.decision())) {
            throw ApiException.conflict("ALREADY_RESPONDED", "You have already responded to this version.");
        }
        return p;
    }

    public record PlayRequestInput(UUID teamId, UUID existingBookingId, @NotNull UUID sportFormatId, String intent,
                                   @NotBlank String windowStartAt, @NotBlank String windowEndAt, Integer durationMin,
                                   @NotNull UUID districtId, Double originLat, Double originLon, Double maxRadiusKm,
                                   Long maxPricePerPersonPaise, Integer skillBand, String preferredPosition,
                                   Boolean goalkeeperOptIn, Boolean allowRelaxedFormat, Integer groupSize, Integer playersPerSide,
                                   String entryMode) {}
    public record RecommendRequest(@NotNull UUID hostTeamId, @NotBlank String windowStartAt, @NotBlank String windowEndAt, Double maxRadiusKm, Integer playersPerSide) {}
    public record PlayerInput(@NotNull UUID userId, @NotBlank String displayName, int skillBand, boolean goalkeeperOptIn) {}
    public record PartyInput(@NotBlank String partyKey, @NotNull List<PlayerInput> players) {}
    public record CreateProposalRequest(@NotNull UUID sportFormatId, UUID venueId, UUID resourceId,
                                        @NotBlank String startAt, @NotBlank String endAt, long totalQuotePaise,
                                        Integer overridePlayersPerSide, @NotNull List<PartyInput> parties) {}
    public record ReviseProposalRequest(@NotBlank String startAt, @NotBlank String endAt, long totalQuotePaise) {}
    public record AcceptProposalRequest(int expectedMaterialVersion) {}
}
