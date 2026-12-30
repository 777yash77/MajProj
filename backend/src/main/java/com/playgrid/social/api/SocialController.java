package com.playgrid.social.api;

import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.team.application.TeamService;
import com.playgrid.social.application.SportPhotos;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/posts")
public class SocialController {
    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final Clock clock;
    private final SportPhotos photos;

    public SocialController(JdbcTemplate jdbc, TeamService teamService, Clock clock, SportPhotos photos,
            com.playgrid.notification.application.NotificationService inbox,
            com.playgrid.rewards.application.RewardService rewards,
            @org.springframework.beans.factory.annotation.Value("${playgrid.feed.weights:12,18,8,3,4,6,24,9}") int[] w) {
        this.inbox=inbox;
        this.rewards=rewards;
        this.ranker=new com.playgrid.social.domain.FeedRanker(w[0],w[1],w[2],w[3],w[4],w[5],w[6],w[7]);
        this.photos = photos;
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.clock = clock;
    }

    private final com.playgrid.notification.application.NotificationService inbox;
    private final com.playgrid.rewards.application.RewardService rewards;
    private final com.playgrid.social.domain.FeedRanker ranker;

    private static final String VISIBLE = """
             AND p.deleted_at IS NULL AND NOT EXISTS (
                SELECT 1 FROM user_blocks b WHERE (b.blocker_id=viewer.uid AND b.blocked_id=p.author_user_id)
                 OR (b.blocked_id=viewer.uid AND b.blocker_id=p.author_user_id))
             AND NOT EXISTS (SELECT 1 FROM content_reports r WHERE r.target_type='POST' AND r.target_id=p.id
                       AND r.reporter_user_id=viewer.uid AND r.status='OPEN')
            """;

    public List<Map<String,Object>> feed(String audience, UUID districtId, UUID teamId, String sport,
            String q, UUID before, UUID author, UUID postId) {
        return feed(audience, districtId, teamId, sport, q, before, author, postId, true);
    }

    @GetMapping
    public List<Map<String,Object>> feed(@RequestParam(defaultValue="DISTRICT") String audience,
            @RequestParam(required=false) UUID districtId, @RequestParam(required=false) UUID teamId,
            @RequestParam(required=false) String sport, @RequestParam(defaultValue="") String q,
            @RequestParam(required=false) UUID before, @RequestParam(required=false) UUID author,
            @RequestParam(required=false) UUID postId, @RequestParam(defaultValue="true") boolean includeBots) {
        String mode = audience.toUpperCase(java.util.Locale.ROOT);
        UUID me = CurrentUser.getOptional().map(u -> u.userId()).orElse(null);
        if ("TEAM".equals(mode) && (teamId==null || me==null || !teamService.isPermanentActiveMember(teamId,me)))
            throw ApiException.forbidden("TEAM_FEED_DENIED","Private feed requires current membership.");
        var innerArgs = new java.util.ArrayList<Object>();
        innerArgs.add(me);
        var inner = new StringBuilder("""
                SELECT p.* FROM posts p
                CROSS JOIN (SELECT CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin uid) viewer
                """);
        if ("FOLLOWING".equals(mode)) {
            inner.append("""
                    JOIN social_follows sf ON sf.user_id=viewer.uid AND sf.target_id=COALESCE(p.team_id,p.club_id,p.author_user_id)
                      AND sf.kind=CASE WHEN p.team_id IS NOT NULL THEN 'TEAM' WHEN p.club_id IS NOT NULL THEN 'CLUB' ELSE 'PLAYER' END
                    """);
        } else if ("SAVED".equals(mode)) {
            inner.append(" JOIN post_bookmarks mb ON mb.user_id=viewer.uid AND mb.post_id=p.id ");
        } else if ("STATE".equals(mode) || "DISTRICT".equals(mode)) {
            inner.append("""
                    LEFT JOIN player_preferences pp ON pp.user_id=viewer.uid
                    LEFT JOIN player_profiles pf ON pf.user_id=viewer.uid
                    LEFT JOIN districts d ON d.id=COALESCE(pp.district_id,pf.district_id)
                    """);
        }
        inner.append(" WHERE 1=1 ").append(VISIBLE);
        if (postId!=null) { inner.append(" AND p.id=?"); innerArgs.add(postId); mode="LATEST"; }
        if ("TEAM".equals(mode)) {
            inner.append(" AND p.audience='TEAM' AND p.team_id=?");
            innerArgs.add(teamId);
        } else {
            inner.append(" AND p.audience IN ('DISTRICT','STATE','NATIONAL')");
            switch (mode) {
                case "FOR_YOU", "LATEST", "FOLLOWING", "SAVED" -> { }
                case "NATIONAL" -> inner.append(" AND p.audience='NATIONAL'");
                case "STATE" -> inner.append(" AND p.audience='STATE' AND (d.state_code IS NULL OR p.state_code=d.state_code)");
                case "DISTRICT" -> {
                    inner.append(" AND p.audience='DISTRICT' AND (p.district_id IS NULL OR p.district_id=COALESCE(?,pp.district_id,pf.district_id,p.district_id))");
                    innerArgs.add(districtId);
                }
                default -> throw ApiException.forbidden("AUDIENCE","Unknown or private feed.");
            }
        }
        if (sport!=null && !sport.isBlank()) { inner.append(" AND p.sport_code=?"); innerArgs.add(sport); }
        if (!q.isBlank()) { inner.append(" AND p.body LIKE ?"); innerArgs.add("%"+q.trim()+"%"); }
        if (!includeBots) { inner.append(" AND p.is_synthetic=FALSE AND NOT EXISTS (SELECT 1 FROM player_profiles bp WHERE bp.user_id=p.author_user_id AND bp.is_beta_bot=TRUE)"); }
        if (author!=null) { inner.append(" AND COALESCE(p.team_id,p.club_id,p.author_user_id)=?"); innerArgs.add(author); }
        if (before!=null) {
            inner.append(" AND (p.created_at,p.id)<(SELECT created_at,id FROM posts WHERE id=?)");
            innerArgs.add(before);
        }
        // Only enrich the <=20 rows selected for this page instead of joining all posts before LIMIT.
        var query = new StringBuilder("""
                SELECT p.id,p.author_user_id,COALESCE(t.name,c.name,u.display_name) display_name,p.audience,
                  p.post_type,p.sport_code,p.body,p.created_at,f.description photo_description,
                  COALESCE(apf.is_beta_bot, FALSE) AS author_is_bot,
                  COALESCE(p.team_id,p.club_id,p.author_user_id) identity_id,
                  CASE WHEN p.team_id IS NOT NULL THEN 'TEAM' WHEN p.club_id IS NOT NULL THEN 'CLUB' ELSE 'PLAYER' END kind,
                  (SELECT COUNT(*) FROM post_reactions r WHERE r.post_id=p.id) likes,
                  (SELECT COUNT(*) FROM post_comments pc WHERE pc.post_id=p.id AND pc.deleted_at IS NULL) comments,
                  EXISTS(SELECT 1 FROM post_reactions r WHERE r.post_id=p.id AND r.user_id=viewer.uid) liked,
                  mb.user_id IS NOT NULL saved, sf.user_id IS NOT NULL following_author,
                  CASE WHEN p.team_id IS NULL AND p.club_id IS NULL AND viewer.uid IS NOT NULL
                       THEN EXISTS(SELECT 1 FROM social_follows fy WHERE fy.user_id=p.author_user_id AND fy.target_id=viewer.uid AND fy.kind='PLAYER')
                       ELSE FALSE END follows_you,
                  sp.sport IS NOT NULL interested, p.district_id=COALESCE(pp.district_id,pf.district_id) local_post,
                  p.state_code=d.state_code regional,p.author_user_id=viewer.uid mine,
                  EXISTS(SELECT 1 FROM post_reactions pr JOIN posts earlier ON earlier.id=pr.post_id
                       WHERE pr.user_id=viewer.uid AND earlier.sport_code=p.sport_code AND earlier.deleted_at IS NULL) engaged
                FROM (""").append(inner).append("""
                 ORDER BY p.created_at DESC,p.id DESC LIMIT 20) p
                CROSS JOIN (SELECT CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin uid) viewer
                JOIN users u ON u.id=p.author_user_id
                LEFT JOIN player_profiles apf ON apf.user_id=p.author_user_id
                LEFT JOIN teams t ON t.id=p.team_id LEFT JOIN clubs c ON c.id=p.club_id
                LEFT JOIN player_preferences pp ON pp.user_id=viewer.uid
                LEFT JOIN player_profiles pf ON pf.user_id=viewer.uid
                LEFT JOIN districts d ON d.id=COALESCE(pp.district_id,pf.district_id)
                LEFT JOIN sport_preferences sp ON sp.user_id=viewer.uid AND sp.sport=p.sport_code
                LEFT JOIN social_follows sf ON sf.user_id=viewer.uid AND sf.target_id=COALESCE(p.team_id,p.club_id,p.author_user_id)
                   AND sf.kind=CASE WHEN p.team_id IS NOT NULL THEN 'TEAM' WHEN p.club_id IS NOT NULL THEN 'CLUB' ELSE 'PLAYER' END
                LEFT JOIN post_bookmarks mb ON mb.user_id=viewer.uid AND mb.post_id=p.id
                LEFT JOIN public_sport_photos f ON f.post_id=p.id
                ORDER BY p.created_at DESC,p.id DESC
                """);
        innerArgs.add(me);
        var page = jdbc.query(query.toString(),this::mapPost,innerArgs.toArray());
        if (page.isEmpty()) return page;
        Object cursor = page.get(page.size()-1).get("id");
        for (var p : page) p.put("cursor",cursor);
        if ("FOR_YOU".equals(mode)) page = ranker.rank(page,p ->
            (com.playgrid.social.domain.FeedRanker.Signal)p.get("signal"));
        page.forEach(p -> p.remove("signal"));
        return page;
    }

    private Map<String,Object> mapPost(java.sql.ResultSet r,int i) throws java.sql.SQLException {
        var p = new java.util.LinkedHashMap<String,Object>();
        p.put("id",SqlUuid.get(r,"id"));
        p.put("authorUserId",SqlUuid.get(r,"identity_id"));
        p.put("authorKind",r.getString("kind"));
        p.put("authorName",r.getString("display_name"));
        p.put("isBetaBot",r.getBoolean("author_is_bot"));
        p.put("audience",r.getString("audience"));
        p.put("sportCode",java.util.Objects.toString(r.getString("sport_code"),""));
        p.put("body",r.getString("body"));
        p.put("postType",r.getString("post_type"));
        p.put("photoDescription",java.util.Objects.toString(r.getString("photo_description"),""));
        p.put("likes",r.getLong("likes"));
        p.put("comments",r.getLong("comments"));
        p.put("following",r.getBoolean("following_author"));
        p.put("followsYou",r.getBoolean("follows_you"));
        p.put("mutual",r.getBoolean("following_author") && r.getBoolean("follows_you"));
        for (String key : List.of("mine","saved","liked")) p.put(key,r.getBoolean(key));
        var time = r.getTimestamp("created_at").toInstant();
        p.put("createdAt",time);
        p.put("signal",new com.playgrid.social.domain.FeedRanker.Signal(r.getString("identity_id"),(String)p.get("sportCode"),
                r.getBoolean("interested"),r.getBoolean("following_author"),r.getBoolean("local_post"),r.getBoolean("regional"),
                !"PLAYER".equals(p.get("authorKind")) || List.of("INVITATION","RESULT","HIGHLIGHT").contains(p.get("postType")),
                r.getBoolean("engaged"),java.time.Duration.between(time,clock.instant()).toHours()));
        return p;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreatePostRequest req) {
        var me = CurrentUser.require();
        String aud = req.audience() == null ? "DISTRICT" : req.audience().toUpperCase();
        if ("TEAM".equals(aud)) {
            if (req.teamId() == null || !teamService.isPermanentActiveMember(req.teamId(), me.userId())) {
                throw ApiException.forbidden("TEAM_FEED_DENIED", "Only active permanent team members can post to team feed");
            }
        }
        if (!List.of("DISTRICT","STATE","NATIONAL","TEAM").contains(aud) || (req.teamId()!=null && req.clubId()!=null))
            throw ApiException.badRequest("AUDIENCE","Choose one valid author and audience.");
        if (req.teamId()!=null && !"TEAM".equals(aud))
            teamService.requireOfficialRepresentative(teamService.requireTeam(req.teamId()),me.userId());
        if (req.clubId()!=null && !teamService.isClubAdmin(req.clubId(),me.userId()))
            throw ApiException.forbidden("CLUB_ADMIN","Only club administrators can publish as a club.");
        UUID district=jdbc.queryForObject("SELECT COALESCE((SELECT district_id FROM player_preferences WHERE user_id=?),(SELECT district_id FROM player_profiles WHERE user_id=?),?)",UUID.class,me.userId(),me.userId(),req.districtId());
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        jdbc.update(
                "INSERT INTO posts (id, author_user_id, team_id, club_id, sport_code, district_id, state_code, audience, post_type, body, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, 'TN', ?, ?, ?, ?, ?)",
                id, me.userId(), req.teamId(), req.clubId(), req.sportCode(), district, aud,
                req.postType() == null ? "UPDATE" : req.postType().toUpperCase(), req.body().trim(),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now)
        );
        if (req.photo() != null) {
            photos.attach(me.userId(), id, req.galleryTeamId(), aud, req.photoDescription(), req.photo());
        }
        rewards.tryGrantMilestone(me.userId(), "FIRST_POST", "POST:" + id, "First eligible community post");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "audience", aud));
    }

    @GetMapping(value="/{postId}/photo", produces="image/jpeg")
    public ResponseEntity<byte[]> photo(@PathVariable UUID postId) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(photos.read(postId));
    }

    @GetMapping("/gallery/{teamId}")
    public List<SportPhotos.Photo> gallery(@PathVariable UUID teamId) {
        return photos.gallery(teamId);
    }

    private void requireAudience(UUID postId) {
        var user = CurrentUser.require();
        var entries = jdbc.queryForList("SELECT p.audience,p.team_id FROM posts p CROSS JOIN (SELECT CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin uid) viewer WHERE p.id=?" + VISIBLE,user.userId(),postId);
        if (entries.isEmpty()) throw ApiException.notFound("POST_NOT_FOUND", "Post unavailable");
        var entry = entries.get(0);
        if ("CLUB".equals(entry.get("audience")) || ("TEAM".equals(entry.get("audience"))
                && !teamService.isPermanentActiveMember(com.playgrid.shared.db.SqlUuid.from(entry.get("team_id")), user.userId()))) {
            throw ApiException.forbidden("POST_AUDIENCE", "This post is private.");
        }
    }

    @PostMapping("/{postId}/like")
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String, Object> toggleLike(@PathVariable UUID postId) {
        jdbc.queryForList("SELECT id FROM posts WHERE id=? FOR UPDATE",postId);
        requireAudience(postId);
        var me = CurrentUser.require();
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM post_reactions WHERE post_id = ? AND user_id = ?",
                Integer.class, postId, me.userId());
        if (exists != null && exists > 0) {
            jdbc.update("DELETE FROM post_reactions WHERE post_id = ? AND user_id = ?", postId, me.userId());
            return Map.of("liked", false);
        }
        jdbc.update("INSERT INTO post_reactions (post_id, user_id, reaction, created_at) VALUES (?, ?, 'LIKE', ?)",
                postId, me.userId(), java.sql.Timestamp.from(clock.instant()));
        return Map.of("liked", true);
    }

    @PostMapping("/{postId}/comments")
    @Transactional
    public ResponseEntity<Map<String, Object>> comment(@PathVariable UUID postId, @Valid @RequestBody CommentRequest req) {
        requireAudience(postId);
        var me = CurrentUser.require();
        UUID id = UUID.randomUUID();
        if (req.parentId()!=null && jdbc.queryForObject("SELECT COUNT(*) FROM post_comments WHERE id=? AND post_id=? AND deleted_at IS NULL",Integer.class,req.parentId(),postId)==0)
            throw ApiException.badRequest("COMMENT_PARENT","Reply to a comment on this post.");
        jdbc.update("INSERT INTO post_comments(id,post_id,author_user_id,body,parent_id) VALUES(?,?,?,?,?)",
                id,postId,me.userId(),req.body().trim(),req.parentId());
        inform(jdbc.queryForObject("SELECT author_user_id FROM posts WHERE id=?",UUID.class,postId),me.userId(),postId,"comment");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
    }

    @GetMapping("/{postId}/comments")
    public List<Map<String, Object>> comments(@PathVariable UUID postId) {
        requireAudience(postId);
        return jdbc.query(
                "SELECT c.id, c.parent_id, c.author_user_id, u.display_name, COALESCE(cp.is_beta_bot, FALSE) AS is_beta_bot, c.body, c.created_at FROM post_comments c JOIN users u ON u.id = c.author_user_id LEFT JOIN player_profiles cp ON cp.user_id=c.author_user_id WHERE c.post_id = ? AND c.deleted_at IS NULL AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE (b.blocker_id=? AND b.blocked_id=c.author_user_id) OR (b.blocked_id=? AND b.blocker_id=c.author_user_id)) ORDER BY c.created_at DESC LIMIT 100",
                (rs, i) -> Map.of("id", SqlUuid.get(rs, "id"), "parentId",java.util.Objects.toString(rs.getString("parent_id"),""),"authorName", rs.getString("display_name"),
                        "isBetaBot", rs.getBoolean("is_beta_bot"),
                        "body", rs.getString("body"), "createdAt", rs.getTimestamp("created_at").toInstant().toString()),
                postId,CurrentUser.require().userId(),CurrentUser.require().userId()
        );
    }

    @DeleteMapping("/{postId}")
    @Transactional
    public Map<String, String> delete(@PathVariable UUID postId) {
        var me = CurrentUser.require();
        var authors = jdbc.queryForList("SELECT author_user_id FROM posts WHERE id = ?", UUID.class, postId);
        if (authors.isEmpty()) throw ApiException.notFound("POST_NOT_FOUND", "Post not found");
        if (!authors.get(0).equals(me.userId()) && !me.isModeratorOrAdmin()) {
            throw ApiException.forbidden("POST_DELETE_DENIED", "Only author or moderator can delete this post");
        }
        jdbc.update("DELETE FROM public_sport_photos WHERE post_id=?", postId);
        jdbc.update("UPDATE posts SET deleted_at = ? WHERE id = ?", java.sql.Timestamp.from(clock.instant()), postId);
        return Map.of("status", "deleted");
    }

    @org.springframework.web.bind.annotation.PutMapping("/{postId}/{action:like|bookmark|follow}")
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String,Object> react(@PathVariable UUID postId,@PathVariable String action,@RequestParam boolean enabled) {
        UUID user=CurrentUser.require().userId();
        var target=jdbc.queryForList("SELECT author_user_id,team_id,club_id FROM posts WHERE id=? FOR UPDATE",postId);
        requireAudience(postId);
        var row=target.get(0);
        UUID owner=SqlUuid.from(row.get("author_user_id")), team=SqlUuid.from(row.get("team_id")),club=SqlUuid.from(row.get("club_id"));
        UUID author=team!=null ? team : club!=null ? club : owner;
        String kind=team!=null ? "TEAM" : club!=null ? "CLUB" : "PLAYER";
        int changed=switch(action) {
            case "like" -> enabled ? jdbc.update("INSERT IGNORE INTO post_reactions(post_id,user_id,reaction) VALUES (?,?,'LIKE')",postId,user)
                    : jdbc.update("DELETE FROM post_reactions WHERE post_id=? AND user_id=?",postId,user);
            case "bookmark" -> enabled ? jdbc.update("INSERT IGNORE INTO post_bookmarks(post_id,user_id) VALUES (?,?)",postId,user)
                    : jdbc.update("DELETE FROM post_bookmarks WHERE post_id=? AND user_id=?",postId,user);
            case "follow" -> {
                if (author.equals(user)) throw ApiException.badRequest("SELF_FOLLOW","Choose another player.");
                if (enabled && "PLAYER".equals(kind) && Boolean.TRUE.equals(jdbc.queryForObject(
                        "SELECT EXISTS(SELECT 1 FROM user_blocks WHERE (blocker_id=? AND blocked_id=?) OR (blocker_id=? AND blocked_id=?))",
                        Boolean.class, user, author, author, user))) {
                    throw ApiException.forbidden("FOLLOW_BLOCKED", "You cannot follow this player.");
                }
                yield enabled ? jdbc.update("INSERT IGNORE INTO social_follows(user_id,target_id,kind) VALUES (?,?,?)",user,author,kind)
                        : jdbc.update("DELETE FROM social_follows WHERE user_id=? AND target_id=? AND kind=?",user,author,kind);
            }
            default -> throw ApiException.badRequest("UNKNOWN","Unsupported action");
        };
        boolean followsYou = "PLAYER".equals(kind) && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM social_follows WHERE user_id=? AND target_id=? AND kind='PLAYER')",
                Boolean.class, author, user));
        boolean isFollowing = "follow".equals(action) ? enabled : Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM social_follows WHERE user_id=? AND target_id=? AND kind=?)",
                Boolean.class, user, author, kind));
        if (changed>0 && enabled && !action.equals("bookmark")) {
            if ("follow".equals(action) && followsYou) {
                inbox.createAndDispatch(owner,"SOCIAL","INFO","Followed you back",
                        "View your post in Community.","/community?id="+postId,null,"POST",postId,false,clock.instant(),null);
            } else {
                inform(owner,user,postId,action);
            }
        }
        int likes = jdbc.queryForObject("SELECT COUNT(*) FROM post_reactions WHERE post_id=?",Integer.class,postId);
        int followers = jdbc.queryForObject("SELECT COUNT(*) FROM social_follows WHERE kind=? AND target_id=?",Integer.class,kind,author);
        return Map.of("enabled",enabled,"isFollowing",isFollowing,"followsYou",followsYou,
                "mutual",isFollowing && followsYou,"followers",followers,"likes",likes);
    }

    private void inform(UUID owner, UUID actor, UUID post, String action) {
        if (!owner.equals(actor)) inbox.createAndDispatch(owner,"SOCIAL","INFO","New "+action,
                "View your post in Community.","/community?id="+post,null,"POST",post,false,clock.instant(),null);
    }

    @org.springframework.web.bind.annotation.PutMapping("/{postId}")
    @Transactional
    public void edit(@PathVariable UUID postId,@Valid @RequestBody CommentRequest req) {
        requireAudience(postId);
        UUID user=CurrentUser.require().userId();
        var post=jdbc.queryForMap("SELECT team_id,club_id FROM posts WHERE id=?",postId);
        UUID team=SqlUuid.from(post.get("team_id")),club=SqlUuid.from(post.get("club_id"));
        if ((team!=null && !teamService.isOfficialRepresentative(team,user)) || (club!=null && !teamService.isClubAdmin(club,user))
                || jdbc.update("UPDATE posts SET body=?,updated_at=UTC_TIMESTAMP(6) WHERE id=? AND author_user_id=? AND deleted_at IS NULL",req.body().trim(),postId,user)==0)
            throw ApiException.forbidden("EDIT_DENIED","Only the authorised author can edit this post.");
    }

    public record CreatePostRequest(UUID teamId, UUID clubId, UUID districtId, String sportCode, String audience, String postType,
                                    @NotBlank @Size(max=2000) String body, @Size(max=699052) String photo,
                                    @Size(max=160) String photoDescription, UUID galleryTeamId) {}
    public record CommentRequest(@NotBlank @Size(max=2000) String body, UUID parentId) {}
}
