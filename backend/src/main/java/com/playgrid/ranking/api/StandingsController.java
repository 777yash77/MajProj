package com.playgrid.ranking.api;

import com.playgrid.ranking.application.RankingService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/standings")
public class StandingsController {
    private final JdbcTemplate jdbc;
    private final RankingService rankingService;
    private final Clock clock;

    public StandingsController(JdbcTemplate jdbc, RankingService rankingService, Clock clock) {
        this.jdbc = jdbc;
        this.rankingService = rankingService;
        this.clock = clock;
    }

    @GetMapping("/seasons")
    public List<Map<String, Object>> listSeasons() {
        return jdbc.query(
                "SELECT s.id, s.code, s.name, s.district_id, d.name AS district_name, s.sport_format_id, (SELECT name FROM sports WHERE id=sf.sport_id) AS format_name, s.provisional_min_fixtures, s.championship_min_fixtures FROM seasons s JOIN districts d ON d.id = s.district_id JOIN sport_formats sf ON sf.id = s.sport_format_id WHERE s.active = TRUE AND sf.team_based ORDER BY s.starts_at DESC,s.id",
                (rs, i) -> Map.of(
                        "id", SqlUuid.get(rs, "id"),
                        "code", rs.getString("code"),
                        "name", rs.getString("name"),
                        "districtName", rs.getString("district_name"),
                        "formatName", rs.getString("format_name"),
                        "provisionalMinFixtures", rs.getInt("provisional_min_fixtures"),
                        "championshipMinFixtures", rs.getInt("championship_min_fixtures")
                )
        );
    }

    @GetMapping
    public List<Map<String, Object>> getStandings(@RequestParam(required = false) UUID seasonId, @RequestParam(required=false) UUID teamId) {
        String sql = "SELECT ds.rank_position, ds.season_id, ds.team_id, t.name AS team_name, t.public_team_id, t.elo_rating, " +
                "ds.verified_assigned_games, ds.wins, ds.draws, ds.losses, ds.adjusted_record_score, ds.opponent_strength_pct, " +
                "ds.recent_five_score, ds.activity_coverage_score, ds.leaderboard_score, ds.tier, ds.provisional " +
                "FROM district_standings ds JOIN teams t ON t.id = ds.team_id " +
                "JOIN seasons s ON s.id=ds.season_id AND s.active WHERE t.status='ACTIVE' AND NOT t.is_synthetic " +
                "AND ds.verified_assigned_games>0 AND (? IS NULL OR ds.season_id=?) AND (? IS NULL OR ds.team_id=?) " +
                "ORDER BY s.starts_at DESC,s.id,ds.provisional,ds.rank_position,ds.team_id LIMIT 100";
        return jdbc.query(sql,this::mapRow,seasonId,seasonId,teamId,teamId);
    }

    @GetMapping("/teams/{teamId}/badges")
    public List<Map<String, Object>> teamBadges(@PathVariable UUID teamId) {
        return jdbc.query(
                "SELECT badge_code, reason, awarded_at FROM badge_assignments WHERE team_id = ? AND revoked_at IS NULL ORDER BY awarded_at DESC",
                (rs, i) -> Map.of("badgeCode", rs.getString("badge_code"), "reason", rs.getString("reason"),
                        "awardedAt", rs.getTimestamp("awarded_at").toInstant().toString()),
                teamId
        );
    }

    @PostMapping("/reviews")
    @Transactional
    public Map<String, Object> submitReputationReview(@Valid @RequestBody ReviewRequest req) {
        var me = CurrentUser.require();
        jdbc.update(
                "INSERT IGNORE INTO reputation_reviews (id, fixture_id, reviewer_user_id, target_team_id, reliability_score, sportsmanship_score, friendliness_score, comment, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), req.fixtureId(), me.userId(), req.targetTeamId(),
                req.reliability(), req.sportsmanship(), req.friendliness(), req.comment(), java.sql.Timestamp.from(clock.instant())
        );
        return Map.of("status", "recorded");
    }

    private Map<String, Object> mapRow(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return Map.<String, Object>ofEntries(
                Map.entry("rank", rs.getInt("rank_position")),
                Map.entry("seasonId", SqlUuid.get(rs, "season_id")),
                Map.entry("teamId", SqlUuid.get(rs, "team_id")),
                Map.entry("teamName", rs.getString("team_name")),
                Map.entry("publicTeamId", rs.getString("public_team_id")),
                Map.entry("eloRating", rs.getInt("elo_rating")),
                Map.entry("verifiedAssignedGames", rs.getInt("verified_assigned_games")),
                Map.entry("wins", rs.getInt("wins")),
                Map.entry("draws", rs.getInt("draws")),
                Map.entry("losses", rs.getInt("losses")),
                Map.entry("leaderboardScore", Math.round(rs.getDouble("leaderboard_score") * 100.0) / 100.0),
                Map.entry("tier", rs.getString("tier")),
                Map.entry("provisional", rs.getBoolean("provisional"))
        );
    }

    public record ReviewRequest(@NotNull UUID fixtureId, @NotNull UUID targetTeamId,
                                @Min(1) @Max(5) int reliability, @Min(1) @Max(5) int sportsmanship,
                                @Min(1) @Max(5) int friendliness, String comment) {}
}
