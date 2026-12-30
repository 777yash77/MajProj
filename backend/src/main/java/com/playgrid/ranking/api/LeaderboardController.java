package com.playgrid.ranking.api;

import static com.playgrid.shared.db.SqlUuid.get;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.error.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/standings")
public class LeaderboardController {
    private final JdbcTemplate db;

    public LeaderboardController(JdbcTemplate db) {
        this.db = db;
    }

    public record Row(UUID teamId, UUID seasonId, String teamName, String logoUrl, String district,
                      Integer position, String tier, int games, int wins, int draws, int losses,
                      double score, double winRate, boolean mine, String form, Integer previousPosition) {}
    public record Board(List<Row> rows, List<Row> outside, long total, int offset, int limit) {}

    // Rank before filtering or slicing. Compare only seasons for the same format and exact dates.
    // The named season wins if the same district has two competitions during that interval.
    private static final String BOARD = """
            WITH seasons_in_scope AS (
                SELECT s.id,d.name district,s.district_id,s.sport_format_id,
                       ROW_NUMBER() OVER(PARTITION BY s.district_id ORDER BY (s.id=base.id) DESC,s.id) pick
                FROM seasons base JOIN districts home ON home.id=base.district_id
                JOIN seasons s ON s.sport_format_id=base.sport_format_id
                    AND s.starts_at=base.starts_at AND s.ends_at=base.ends_at
                JOIN districts d ON d.id=s.district_id AND d.country_code=home.country_code
                JOIN sport_formats sf ON sf.id=s.sport_format_id AND sf.team_based
                WHERE base.id=? AND base.active AND s.active AND
                    (s.id=base.id OR (?='STATE' AND d.state_code=home.state_code) OR ?='NATIONAL')
            ), ranked AS (
                SELECT t.name,t.logo_url,t.public_team_id,s.district,ds.*,
                       ROW_NUMBER() OVER (ORDER BY ds.provisional,ds.leaderboard_score DESC,
                            ds.verified_assigned_games DESC,ds.team_id) place
                FROM seasons_in_scope s JOIN district_standings ds ON ds.season_id=s.id
                JOIN teams t ON t.id=ds.team_id AND t.status='ACTIVE' AND NOT t.is_synthetic
                    AND t.district_id=s.district_id AND t.sport_format_id=s.sport_format_id
                WHERE s.pick=1 AND ds.verified_assigned_games>0
            ), filtered AS (
                SELECT ranked.*,ROW_NUMBER() OVER(ORDER BY place) seq,COUNT(*) OVER() total,
                    EXISTS(SELECT 1 FROM team_memberships m WHERE m.team_id=ranked.team_id
                        AND m.user_id=? AND m.status='ACTIVE' AND m.is_permanent) mine
                FROM ranked WHERE (?='' OR (tier=? AND NOT provisional))
                    AND (?='' OR LOCATE(?,name)>0 OR LOCATE(?,public_team_id)>0)
            ), selected AS (
                SELECT * FROM filtered WHERE seq BETWEEN ? AND ? OR mine OR seq=1
            ), games AS (
                SELECT s.team_id, f.start_at, f.id,
                    IF(f.is_draw,'D',IF(f.winner_team_id=s.team_id,'W','L')) outcome,
                    ROW_NUMBER() OVER(PARTITION BY s.team_id ORDER BY f.start_at DESC,f.id DESC) n
                FROM selected s JOIN fixtures f ON f.season_id=s.season_id AND s.team_id IN (f.home_team_id,f.away_team_id)
                WHERE f.status='VERIFIED' AND f.assigned_by_system AND f.match_mode='RANKED' AND NOT f.is_synthetic
            )
            SELECT s.*, (SELECT GROUP_CONCAT(g.outcome ORDER BY g.n SEPARATOR '') FROM games g
                            WHERE g.team_id=s.team_id AND g.n<=5) form,
                (SELECT c.position_no FROM standing_changes c WHERE c.season_id=s.season_id AND c.team_id=s.team_id
                 ORDER BY c.id DESC LIMIT 1 OFFSET 1) previous_position
            FROM selected s ORDER BY s.seq
            """;

    @GetMapping("/board")
    @Transactional(readOnly=true)
    public Board board(@RequestParam UUID seasonId, @RequestParam(defaultValue="DISTRICT") String scope,
                       @RequestParam(defaultValue="") String tier, @RequestParam(defaultValue="") String q,
                       @RequestParam(defaultValue="0") int offset, @RequestParam(defaultValue="100") int limit) {
        if (!Set.of("DISTRICT","STATE","NATIONAL").contains(scope) || offset<0 || limit<1 || limit>100
                || q.length()>140 || !Set.of("","BRONZE","SILVER","GOLD","PLATINUM","DIAMOND").contains(tier))
            throw ApiException.badRequest("INVALID_BOARD_FILTER","Choose a scope, tier and page of up to 100 teams.");
        UUID user = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        var page = new java.util.ArrayList<Row>();
        var outside = new java.util.ArrayList<Row>();
        long[] total = {0};
        long end = (long) offset+limit;
        db.query(BOARD, (org.springframework.jdbc.core.RowCallbackHandler) r -> {
            total[0]=r.getLong("total");
            long seq=r.getLong("seq");
            boolean inPage = seq>offset && seq<=end;
            if (!inPage && !r.getBoolean("mine")) return;
            boolean provisional=r.getBoolean("provisional");
            int games=r.getInt("verified_assigned_games");
            Row row=new Row(get(r,"team_id"),get(r,"season_id"),r.getString("name"),r.getString("logo_url"),
                    r.getString("district"),provisional?null:r.getInt("place"),provisional?null:r.getString("tier"),
                    games,r.getInt("wins"),r.getInt("draws"),r.getInt("losses"),r.getDouble("leaderboard_score"),
                    100.0*r.getInt("wins")/games,r.getBoolean("mine"),r.getString("form"),
                    !provisional && scope.equals("DISTRICT") ? r.getObject("previous_position",Integer.class) : null);
            (inPage?page:outside).add(row);
        },seasonId,scope,scope,user,tier,tier,q.trim(),q.trim(),q.trim(),(long)offset+1,end);
        return new Board(page,outside,total[0],offset,limit);
    }

    @GetMapping("/history")
    public List<Map<String,Object>> history(@RequestParam UUID seasonId,@RequestParam UUID teamId) {
        return db.queryForList("""
                SELECT c.id,c.position_no AS positionNo,c.tier,c.score,c.games,c.recorded_at AS recordedAt
                FROM standing_changes c JOIN teams t ON t.id=c.team_id AND NOT t.is_synthetic
                WHERE c.season_id=? AND c.team_id=? ORDER BY c.id DESC LIMIT 24
                """,seasonId,teamId);
    }
}
