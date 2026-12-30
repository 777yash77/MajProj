package com.playgrid.social.api;

import com.playgrid.notification.application.NotificationService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/social")
public class FollowController {
    private final JdbcTemplate jdbc;
    private final NotificationService inbox;
    private final Clock clock;

    public FollowController(JdbcTemplate jdbc, NotificationService inbox, Clock clock) {
        this.jdbc = jdbc;
        this.inbox = inbox;
        this.clock = clock;
    }

    public record FollowRequest(String kind, @NotNull UUID targetId, Boolean active) {}

    @RequestMapping(value = "/follow", method = { RequestMethod.POST, RequestMethod.PUT })
    @Transactional
    public Map<String, Object> setFollow(@Valid @RequestBody FollowRequest req) {
        UUID me = CurrentUser.require().userId();
        String kind = (req.kind() == null || req.kind().isBlank())
                ? "PLAYER"
                : req.kind().trim().toUpperCase(Locale.ROOT);
        if (!List.of("PLAYER", "TEAM", "CLUB").contains(kind)) {
            throw ApiException.badRequest("INVALID_FOLLOW_KIND", "Unsupported follow target type.");
        }
        UUID target = req.targetId();
        boolean active = !Boolean.FALSE.equals(req.active());

        if ("PLAYER".equals(kind)) {
            if (me.equals(target)) {
                throw ApiException.badRequest("SELF_FOLLOW", "You cannot follow yourself.");
            }
            if (!exists("SELECT COUNT(*) FROM users WHERE id=?", target)) {
                throw ApiException.notFound("PLAYER_NOT_FOUND", "Player not found.");
            }
            if (active && isBlocked(me, target)) {
                throw ApiException.forbidden("FOLLOW_BLOCKED", "You cannot follow this player.");
            }
        } else if ("TEAM".equals(kind)) {
            if (!exists("SELECT COUNT(*) FROM teams WHERE id=?", target)) {
                throw ApiException.notFound("TEAM_NOT_FOUND", "Team not found.");
            }
        } else {
            if (!exists("SELECT COUNT(*) FROM clubs WHERE id=?", target)) {
                throw ApiException.notFound("CLUB_NOT_FOUND", "Club not found.");
            }
        }

        int changed = active
                ? jdbc.update("INSERT IGNORE INTO social_follows(user_id,target_id,kind) VALUES (?,?,?)", me, target, kind)
                : jdbc.update("DELETE FROM social_follows WHERE user_id=? AND target_id=? AND kind=?", me, target, kind);

        boolean followsYou = "PLAYER".equals(kind) && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM social_follows WHERE user_id=? AND target_id=? AND kind='PLAYER')",
                Boolean.class, target, me));
        boolean mutual = active && followsYou;

        if (changed > 0 && active && "PLAYER".equals(kind)) {
            String title = followsYou ? "Followed you back" : "New follower";
            inbox.createAndDispatch(target, "SOCIAL", "INFO", title,
                    "View their profile on PlayGrid.", "/profile?id=" + me, null,
                    "PLAYER", me, false, clock.instant(), null);
        }

        int followers = count("SELECT COUNT(*) FROM social_follows WHERE kind=? AND target_id=?", kind, target);
        int followingCount = count("SELECT COUNT(*) FROM social_follows WHERE user_id=?", me);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", kind);
        out.put("targetId", target);
        out.put("isFollowing", active);
        out.put("followsYou", followsYou);
        out.put("mutual", mutual);
        out.put("followers", followers);
        out.put("viewerFollowingCount", followingCount);
        return out;
    }

    @GetMapping("/players/{userId}/connections")
    public List<Map<String, Object>> connections(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "followers") String tab
    ) {
        UUID viewer = CurrentUser.getOptional().map(u -> u.userId()).orElse(null);
        var visRows = jdbc.queryForList(
                "SELECT profile_visibility FROM player_profiles WHERE user_id=?",
                String.class, userId);
        if (visRows.isEmpty()) {
            throw ApiException.notFound("PLAYER_NOT_FOUND", "Player profile unavailable.");
        }
        String vis = visRows.get(0);
        if (!userId.equals(viewer)
                && ("PRIVATE".equals(vis) || (viewer == null && !"PUBLIC".equals(vis))
                || (viewer != null && isBlocked(viewer, userId)))) {
            throw ApiException.notFound("PLAYER_NOT_FOUND", "Player profile unavailable.");
        }

        String mode = tab.trim().toLowerCase(Locale.ROOT);
        if ("following".equals(mode)) {
            return jdbc.query("""
                    SELECT sf.kind, sf.target_id,
                           COALESCE(u.display_name, t.name, c.name) AS display_name,
                           pf.username, u.public_player_id, COALESCE(pf.avatar_url, t.logo_url, c.logo_url) AS avatar_url,
                           COALESCE(pf.is_beta_bot, FALSE) AS is_beta_bot,
                           CASE WHEN viewer.uid IS NULL THEN FALSE
                                ELSE EXISTS(SELECT 1 FROM social_follows vf WHERE vf.user_id=viewer.uid AND vf.kind=sf.kind AND vf.target_id=sf.target_id)
                           END AS is_following,
                           CASE WHEN viewer.uid IS NULL OR sf.kind<>'PLAYER' THEN FALSE
                                ELSE EXISTS(SELECT 1 FROM social_follows fy WHERE fy.user_id=sf.target_id AND fy.kind='PLAYER' AND fy.target_id=viewer.uid)
                           END AS follows_you
                    FROM social_follows sf
                    CROSS JOIN (SELECT CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin uid) viewer
                    LEFT JOIN users u ON sf.kind='PLAYER' AND u.id=sf.target_id
                    LEFT JOIN player_profiles pf ON sf.kind='PLAYER' AND pf.user_id=sf.target_id
                    LEFT JOIN teams t ON sf.kind='TEAM' AND t.id=sf.target_id
                    LEFT JOIN clubs c ON sf.kind='CLUB' AND c.id=sf.target_id
                    WHERE sf.user_id=?
                      AND COALESCE(u.display_name, t.name, c.name) IS NOT NULL
                      AND (viewer.uid IS NULL OR sf.kind<>'PLAYER' OR NOT EXISTS (
                          SELECT 1 FROM user_blocks b
                          WHERE (b.blocker_id=viewer.uid AND b.blocked_id=sf.target_id)
                             OR (b.blocked_id=viewer.uid AND b.blocker_id=sf.target_id)
                      ))
                    ORDER BY FIELD(sf.kind,'PLAYER','TEAM','CLUB'), display_name
                    LIMIT 100
                    """, (r, i) -> mapConnection(r, viewer), viewer, userId);
        }

        return jdbc.query("""
                SELECT 'PLAYER' AS kind, u.id AS target_id,
                       u.display_name, pf.username, u.public_player_id, pf.avatar_url,
                       COALESCE(pf.is_beta_bot, FALSE) AS is_beta_bot,
                       CASE WHEN viewer.uid IS NULL THEN FALSE
                            ELSE EXISTS(SELECT 1 FROM social_follows vf WHERE vf.user_id=viewer.uid AND vf.kind='PLAYER' AND vf.target_id=u.id)
                       END AS is_following,
                       CASE WHEN viewer.uid IS NULL THEN FALSE
                            ELSE EXISTS(SELECT 1 FROM social_follows fy WHERE fy.user_id=u.id AND fy.kind='PLAYER' AND fy.target_id=viewer.uid)
                       END AS follows_you
                FROM social_follows sf
                CROSS JOIN (SELECT CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin uid) viewer
                JOIN users u ON u.id=sf.user_id
                LEFT JOIN player_profiles pf ON pf.user_id=u.id
                WHERE sf.kind='PLAYER' AND sf.target_id=?
                  AND (viewer.uid IS NULL OR NOT EXISTS (
                      SELECT 1 FROM user_blocks b
                      WHERE (b.blocker_id=viewer.uid AND b.blocked_id=u.id)
                         OR (b.blocked_id=viewer.uid AND b.blocker_id=u.id)
                  ))
                ORDER BY u.display_name
                LIMIT 100
                """, (r, i) -> mapConnection(r, viewer), viewer, userId);
    }

    private Map<String, Object> mapConnection(java.sql.ResultSet r, UUID viewer) throws java.sql.SQLException {
        String kind = r.getString("kind");
        UUID targetId = SqlUuid.get(r, "target_id");
        boolean isFollowing = r.getBoolean("is_following");
        boolean followsYou = r.getBoolean("follows_you");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("kind", kind);
        row.put("targetId", targetId);
        row.put("userId", "PLAYER".equals(kind) ? targetId : null);
        row.put("displayName", r.getString("display_name"));
        row.put("username", r.getString("username"));
        row.put("publicPlayerId", r.getString("public_player_id"));
        row.put("avatarUrl", r.getString("avatar_url"));
        row.put("isBetaBot", r.getBoolean("is_beta_bot"));
        row.put("isFollowing", isFollowing);
        row.put("followsYou", followsYou);
        row.put("mutual", isFollowing && followsYou);
        row.put("isSelf", viewer != null && "PLAYER".equals(kind) && viewer.equals(targetId));
        return row;
    }

    private boolean exists(String sql, UUID id) {
        return count(sql, id) > 0;
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private boolean isBlocked(UUID a, UUID b) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM user_blocks WHERE (blocker_id=? AND blocked_id=?) OR (blocker_id=? AND blocked_id=?))",
                Boolean.class, a, b, b, a));
    }
}
