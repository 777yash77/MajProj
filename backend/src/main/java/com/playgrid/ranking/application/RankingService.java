package com.playgrid.ranking.application;

import com.playgrid.ranking.domain.EloCalculator;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.db.SqlUuid;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RankingService {
    private final JdbcTemplate jdbc;
    private final PlayGridProperties properties;
    private final Clock clock;

    public RankingService(JdbcTemplate jdbc, PlayGridProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Replays ALL verified fixtures from seed Elo (1200) deterministically in chronological order,
     * rebuilding verified_team_stats, team_rating_events, district_standings, and badges.
     * Ensures match corrections/revisions always leave standings and Elo mathematically consistent.
     */
    @Transactional
    public Map<String, Object> rebuildAllRankings(int replayVersion) {
        int seedElo = properties.ranking().eloSeed();
        int k = properties.ranking().eloKFactor();
        Instant now = clock.instant();

        List<UUID> allTeamIds = jdbc.queryForList("SELECT id FROM teams", UUID.class);
        Map<UUID, Integer> currentElo = new HashMap<>();
        Map<UUID, int[]> stats = new HashMap<>(); // [played, wins, draws, losses, friendly, ranked, last30d]
        record SeasonTeam(UUID season, UUID team) {}
        Map<SeasonTeam, List<Double>> seasonRecent = new HashMap<>();
        Map<SeasonTeam, List<Integer>> seasonOppPre = new HashMap<>();
        Map<UUID, List<Integer>> eloHistoryDeltas = new HashMap<>();

        for (UUID tid : allTeamIds) {
            currentElo.put(tid, seedElo);
            stats.put(tid, new int[7]);
            eloHistoryDeltas.put(tid, new ArrayList<>());
        }

        // Preserve administrative losses count separately from played losses
        Map<UUID, Integer> adminLossesByTeam = new HashMap<>();
        jdbc.query("SELECT team_id, COUNT(*) AS cnt FROM administrative_losses WHERE reversed_at IS NULL GROUP BY team_id",
                rs -> { adminLossesByTeam.put(SqlUuid.get(rs, "team_id"), rs.getInt("cnt")); });

        Instant thirtyDaysAgo = now.minusSeconds(30 * 86400L);
        var fixtures = jdbc.query(
                "SELECT id, season_id, home_team_id, away_team_id, match_mode, assigned_by_system, home_score, away_score, start_at, status " +
                "FROM fixtures f WHERE status='VERIFIED' AND NOT f.is_synthetic AND (match_mode='FRIENDLY' OR (match_mode='RANKED' AND assigned_by_system)) " +
                "AND EXISTS(SELECT 1 FROM teams h JOIN teams a ON a.id=f.away_team_id WHERE h.id=f.home_team_id " +
                "AND h.sport_format_id=f.sport_format_id AND a.sport_format_id=f.sport_format_id) ORDER BY start_at ASC,id ASC",
                (rs, i) -> new Object[]{
                        SqlUuid.get(rs, "id"),
                        SqlUuid.get(rs, "season_id"),
                        SqlUuid.get(rs, "home_team_id"),
                        SqlUuid.get(rs, "away_team_id"),
                        rs.getString("match_mode"),
                        rs.getBoolean("assigned_by_system"),
                        rs.getInt("home_score"),
                        rs.getInt("away_score"),
                        rs.getTimestamp("start_at").toInstant()
                }
        );

        int rankedProcessed = 0;
        for (Object[] f : fixtures) {
            UUID fixtureId = (UUID) f[0];
            UUID seasonId = (UUID) f[1];
            UUID homeId = (UUID) f[2];
            UUID awayId = (UUID) f[3];
            String mode = (String) f[4];
            boolean assigned = (Boolean) f[5];
            int hs = (Integer) f[6];
            int as = (Integer) f[7];
            Instant startAt = (Instant) f[8];

            if (!currentElo.containsKey(homeId) || !currentElo.containsKey(awayId)) continue;
            int[] hsArr = stats.get(homeId);
            int[] asArr = stats.get(awayId);
            hsArr[0]++; asArr[0]++;
            if (startAt.isAfter(thirtyDaysAgo)) { hsArr[6]++; asArr[6]++; }

            double homeActual = hs > as ? 1.0 : (hs < as ? 0.0 : 0.5);
            if (homeActual == 1.0) { hsArr[1]++; asArr[3]++; }
            else if (homeActual == 0.0) { hsArr[3]++; asArr[1]++; }
            else { hsArr[2]++; asArr[2]++; }

            if ("FRIENDLY".equals(mode)) {
                hsArr[4]++; asArr[4]++;
                // Friendlies update verified history ONLY — NEVER Elo or official district standings!
            } else if ("RANKED".equals(mode) && assigned) {
                hsArr[5]++; asArr[5]++;
                int hPre = currentElo.get(homeId);
                int aPre = currentElo.get(awayId);
                var outcome = EloCalculator.compute(hPre, aPre, homeActual, k);
                currentElo.put(homeId, outcome.homePost());
                currentElo.put(awayId, outcome.awayPost());
                eloHistoryDeltas.get(homeId).add(outcome.homeDelta());
                eloHistoryDeltas.get(awayId).add(outcome.awayDelta());
                seasonRecent.computeIfAbsent(new SeasonTeam(seasonId,homeId),ignored -> new ArrayList<>()).add(homeActual);
                seasonRecent.computeIfAbsent(new SeasonTeam(seasonId,awayId),ignored -> new ArrayList<>()).add(1.0 - homeActual);
                seasonOppPre.computeIfAbsent(new SeasonTeam(seasonId,homeId),ignored -> new ArrayList<>()).add(aPre);
                seasonOppPre.computeIfAbsent(new SeasonTeam(seasonId,awayId),ignored -> new ArrayList<>()).add(hPre);

                jdbc.update(
                        "INSERT IGNORE INTO team_rating_events (id, team_id, fixture_id, season_id, replay_version, pre_rating, opponent_team_id, opponent_pre_rating, actual_score, expected_score, k_factor, rating_delta, post_rating, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        UUID.randomUUID(), homeId, fixtureId, seasonId, replayVersion, hPre, awayId, aPre,
                        homeActual, outcome.homeExpected(), k, outcome.homeDelta(), outcome.homePost(), java.sql.Timestamp.from(now)
                );
                jdbc.update(
                        "INSERT IGNORE INTO team_rating_events (id, team_id, fixture_id, season_id, replay_version, pre_rating, opponent_team_id, opponent_pre_rating, actual_score, expected_score, k_factor, rating_delta, post_rating, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        UUID.randomUUID(), awayId, fixtureId, seasonId, replayVersion, aPre, homeId, hPre,
                        1.0 - homeActual, outcome.awayExpected(), k, outcome.awayDelta(), outcome.awayPost(), java.sql.Timestamp.from(now)
                );
                rankedProcessed++;
            }
        }

        for (UUID tid : allTeamIds) {
            int[] s = stats.get(tid);
            int decided = s[1] + s[2] + s[3];
            double winRate = decided == 0 ? 0.0 : Math.round((s[1] * 10000.0) / decided) / 100.0;
            int adminLoss = adminLossesByTeam.getOrDefault(tid, 0);
            jdbc.update("UPDATE teams SET elo_rating = ?, updated_at = ? WHERE id = ?",
                    currentElo.get(tid), java.sql.Timestamp.from(now), tid);
            jdbc.update(
                    "INSERT INTO verified_team_stats (team_id, played_games, wins, draws, losses, admin_losses, friendly_games, ranked_games, win_rate_pct, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) AS new_row " +
                    "ON DUPLICATE KEY UPDATE played_games = new_row.played_games, wins = new_row.wins, draws = new_row.draws, losses = new_row.losses, admin_losses = new_row.admin_losses, friendly_games = new_row.friendly_games, ranked_games = new_row.ranked_games, win_rate_pct = new_row.win_rate_pct, updated_at = new_row.updated_at",
                    tid, s[0], s[1], s[2], s[3], adminLoss, s[4], s[5], winRate, java.sql.Timestamp.from(now)
            );
            // Recompute badges deterministically
            syncBadge(tid, "ACTIVE_TEAM", s[6] >= 4, "At least 4 verified games in the last 30 days", now);
            syncBadge(tid, "HIGHLY_ACTIVE", s[6] >= 8, "At least 8 verified games in the last 30 days", now);
            List<Integer> dList = eloHistoryDeltas.get(tid);
            int lastFiveDelta = dList.stream().skip(Math.max(0, dList.size() - 5)).mapToInt(Integer::intValue).sum();
            syncBadge(tid, "RISING_FAST", dList.size() >= 5 && lastFiveDelta >= 50, "+50 Elo over last 5 eligible games", now);
        }

        // Rebuild district standings per active season
        var seasons = jdbc.query(
                "SELECT id, district_id, sport_format_id, provisional_min_fixtures, available_windows FROM seasons WHERE active = TRUE",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "id"), SqlUuid.get(rs, "district_id"),
                        SqlUuid.get(rs, "sport_format_id"), rs.getInt("provisional_min_fixtures"), rs.getInt("available_windows")}
        );
        for (Object[] sea : seasons) {
            UUID seasonId = (UUID) sea[0];
            UUID districtId = (UUID) sea[1];
            UUID formatId = (UUID) sea[2];
            int minProvisional = (Integer) sea[3];
            int availWindows = Math.max(1, (Integer) sea[4]);
            List<UUID> seasonTeams = jdbc.queryForList(
                    "SELECT id FROM teams WHERE district_id = ? AND sport_format_id = ? AND status = 'ACTIVE' AND NOT is_synthetic",
                    UUID.class, districtId, formatId);

            // Compute opponent average pre-match Elo percentile
            Map<UUID, Double> avgOppElo = new HashMap<>();
            for (UUID tid : seasonTeams) {
                List<Integer> opps = seasonOppPre.getOrDefault(new SeasonTeam(seasonId,tid), List.of());
                avgOppElo.put(tid, opps.isEmpty() ? (double) seedElo : opps.stream().mapToInt(Integer::intValue).average().orElse(seedElo));
            }
            List<Double> sortedOpps = avgOppElo.values().stream().sorted().toList();

            record Row(UUID teamId, int verified, int w, int d, int l, double adj, double oppPct, double rec5, double act, double score, String tier, boolean prov) {}
            List<Row> rows = new ArrayList<>();
            for (UUID tid : seasonTeams) {
                List<Double> recent = seasonRecent.getOrDefault(new SeasonTeam(seasonId,tid), List.of());
                int w = (int) recent.stream().filter(x -> x == 1.0).count();
                int d = (int) recent.stream().filter(x -> x == 0.5).count();
                int l = (int) recent.stream().filter(x -> x == 0.0).count();
                double adj = EloCalculator.adjustedRecord(w, d, l);
                double myAvgOpp = avgOppElo.getOrDefault(tid, (double) seedElo);
                long leCount = sortedOpps.stream().filter(v -> v <= myAvgOpp).count();
                double oppPct = sortedOpps.isEmpty() ? 50.0 : (leCount * 100.0) / sortedOpps.size();
                List<Double> last5 = recent.subList(Math.max(0, recent.size() - 5), recent.size());
                double rec5 = last5.isEmpty() ? 50.0 : 100.0 * last5.stream().mapToDouble(Double::doubleValue).sum() / last5.size();
                double act = Math.min(100.0, (recent.size() * 100.0) / availWindows);
                double score = EloCalculator.leaderboardScore(adj, oppPct, rec5, act);
                boolean provisional = recent.size() < minProvisional;
                rows.add(new Row(tid, recent.size(), w, d, l, adj, oppPct, rec5, act, score, EloCalculator.tierForScore(score), provisional));
            }
            rows.sort(Comparator.comparing(Row::prov)
                    .thenComparing(Comparator.comparingDouble(Row::score).reversed())
                    .thenComparing(Comparator.comparingInt(Row::verified).reversed())
                    .thenComparing(r -> r.teamId().toString()));
            int pos = 1;
            for (Row r : rows) {
                jdbc.update(
                        "INSERT INTO district_standings (id, season_id, team_id, verified_assigned_games, wins, draws, losses, adjusted_record_score, opponent_strength_pct, recent_five_score, activity_coverage_score, leaderboard_score, tier, provisional, rank_position, computed_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) AS new_row " +
                        "ON DUPLICATE KEY UPDATE verified_assigned_games = new_row.verified_assigned_games, wins = new_row.wins, draws = new_row.draws, losses = new_row.losses, adjusted_record_score = new_row.adjusted_record_score, opponent_strength_pct = new_row.opponent_strength_pct, recent_five_score = new_row.recent_five_score, activity_coverage_score = new_row.activity_coverage_score, leaderboard_score = new_row.leaderboard_score, tier = new_row.tier, provisional = new_row.provisional, rank_position = new_row.rank_position, computed_at = new_row.computed_at",
                        UUID.randomUUID(), seasonId, r.teamId(), r.verified(), r.w(), r.d(), r.l(),
                        r.adj(), r.oppPct(), r.rec5(), r.act(), r.score(), r.tier(), r.prov(), pos++,
                        java.sql.Timestamp.from(now)
                );
            }
        }
        // One set-based snapshot insert, only when the published result changed.
        jdbc.update("""
                INSERT INTO standing_changes(season_id,team_id,position_no,tier,score,games,recorded_at)
                SELECT d.season_id,d.team_id,d.rank_position,d.tier,d.leaderboard_score,d.verified_assigned_games,d.computed_at
                FROM district_standings d JOIN teams t ON t.id=d.team_id AND NOT t.is_synthetic
                JOIN seasons s ON s.id=d.season_id AND s.active
                LEFT JOIN standing_changes c ON c.id=(
                    SELECT h.id FROM standing_changes h WHERE h.team_id=d.team_id AND h.season_id=d.season_id
                    ORDER BY h.id DESC LIMIT 1)
                WHERE NOT d.provisional AND d.verified_assigned_games>0 AND
                    (c.id IS NULL OR c.position_no<>d.rank_position OR c.tier<>d.tier
                     OR c.games<>d.verified_assigned_games OR c.score<>d.leaderboard_score)
                """);
        return Map.of("teamsRecomputed", allTeamIds.size(), "rankedFixturesProcessed", rankedProcessed, "replayVersion", replayVersion);
    }

    private void syncBadge(UUID teamId, String badgeCode, boolean earned, String reason, Instant now) {
        if (earned) {
            jdbc.update(
                    "INSERT INTO badge_assignments (id, team_id, badge_code, awarded_at, revoked_at, reason) VALUES (?, ?, ?, ?, NULL, ?) AS new_row " +
                    "ON DUPLICATE KEY UPDATE revoked_at = NULL, reason = new_row.reason",
                    UUID.randomUUID(), teamId, badgeCode, java.sql.Timestamp.from(now), reason
            );
        } else {
            jdbc.update("UPDATE badge_assignments SET revoked_at = ? WHERE team_id = ? AND badge_code = ? AND revoked_at IS NULL",
                    java.sql.Timestamp.from(now), teamId, badgeCode);
        }
    }
}
