package com.playgrid.messaging.api;

import com.playgrid.identity.persistence.UserBlockRepository;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.team.application.TeamService;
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
@RequestMapping("/api/v1/conversations")
public class MessagingController {
    private final JdbcTemplate jdbc;
    private final TeamService teamService;
    private final UserBlockRepository blockRepo;
    private final Clock clock;

    public MessagingController(JdbcTemplate jdbc, TeamService teamService, UserBlockRepository blockRepo, Clock clock,
            com.playgrid.shared.util.LiveUpdates live, com.playgrid.social.application.SportPhotos photos,
            com.playgrid.notification.application.NotificationService notifications) {
        this.live=live;
        this.photos=photos;
        this.notifications=notifications;
        this.jdbc = jdbc;
        this.teamService = teamService;
        this.blockRepo = blockRepo;
        this.clock = clock;
    }

    private final com.playgrid.shared.util.LiveUpdates live;
    private final com.playgrid.social.application.SportPhotos photos;
    private final com.playgrid.notification.application.NotificationService notifications;
    private static final java.util.Set<String> WALLPAPERS = java.util.Set.of(
            "DEFAULT", "TURF_DOODLE", "NIGHT_PITCH", "SLATE_GRID", "WARM_SAND", "OCEAN_MIST", "LIME_PULSE", "MINIMAL_DOTS");

    private String validWallpaper(String wp) {
        if (wp == null || wp.isBlank()) return "TURF_DOODLE";
        String upper = wp.trim().toUpperCase();
        if (!WALLPAPERS.contains(upper)) {
            throw ApiException.badRequest("INVALID_WALLPAPER", "Choose a supported chat wallpaper theme.");
        }
        return upper;
    }

    @GetMapping
    public List<Map<String, Object>> myConversations() {
        var user = CurrentUser.require().userId();
        return jdbc.query("""
                SELECT c.id,c.kind,c.updated_at,c.request_status,c.description,c.wallpaper,a.team_id,t.public_team_id,cm.muted,
                   CASE WHEN c.kind='TEAM_OFFICIAL_DM' THEN peer.logo_url
                     WHEN c.kind='TEAM_GROUP' THEN COALESCE(c.avatar_url, t.logo_url)
                     WHEN c.kind='PLAYER_DM' THEN (SELECT pp.avatar_url FROM conversation_members x LEFT JOIN player_profiles pp ON pp.user_id=x.user_id
                       WHERE x.conversation_id=c.id AND x.user_id<>a.user_id LIMIT 1)
                     ELSE c.avatar_url END AS avatar_url,
                   CASE WHEN c.kind='TEAM_OFFICIAL_DM' THEN CONCAT(peer.name,' · ',peer.public_team_id)
                     WHEN c.kind='PLAYER_DM' THEN (SELECT u.display_name FROM conversation_members x JOIN users u ON u.id=x.user_id
                       WHERE x.conversation_id=c.id AND x.user_id<>a.user_id LIMIT 1)
                     ELSE c.title END AS title,
                   (SELECT m.body FROM chat_messages m WHERE m.conversation_id=c.id ORDER BY created_at DESC,m.id DESC LIMIT 1) preview,
                   (SELECT COUNT(*) FROM chat_messages m WHERE m.conversation_id=c.id AND m.acting_user_id<>a.user_id
                      AND (c.kind<>'TEAM_OFFICIAL_DM' OR m.representing_team_id IS NULL OR m.representing_team_id<>a.team_id)
                      AND (cm.last_read_at IS NULL OR m.created_at>cm.last_read_at)) unread,
                   (SELECT COUNT(DISTINCT x.user_id) FROM current_chat_access x WHERE x.conversation_id=c.id) member_count
                FROM current_chat_access a JOIN conversations c ON c.id=a.conversation_id
                LEFT JOIN conversation_members cm ON cm.conversation_id=c.id AND cm.user_id=a.user_id
                LEFT JOIN teams t ON t.id=a.team_id
                LEFT JOIN teams peer ON peer.id=IF(a.team_id=c.team_a_id,c.team_b_id,c.team_a_id)
                WHERE a.user_id=? ORDER BY c.updated_at DESC LIMIT 100
                """,(r,i) -> Map.<String,Object>ofEntries(
                    Map.entry("id",SqlUuid.get(r,"id")),Map.entry("kind",r.getString("kind")),
                    Map.entry("title",java.util.Objects.toString(r.getString("title"),"Conversation")),
                    Map.entry("description",java.util.Objects.toString(r.getString("description"),"")),
                    Map.entry("wallpaper",java.util.Objects.toString(r.getString("wallpaper"),"TURF_DOODLE")),
                    Map.entry("avatarUrl",java.util.Objects.toString(r.getString("avatar_url"),"")),
                    Map.entry("requestStatus",r.getString("request_status")),Map.entry("muted",r.getBoolean("muted")),
                    Map.entry("unread",r.getInt("unread")),Map.entry("memberCount",r.getInt("member_count")),
                    Map.entry("preview",java.util.Objects.toString(r.getString("preview"),"")),
                    Map.entry("teamId",java.util.Objects.toString(r.getString("team_id"),"")),
                    Map.entry("publicTeamId",java.util.Objects.toString(r.getString("public_team_id"),"")),
                    Map.entry("updatedAt",r.getTimestamp("updated_at").toInstant())),user);
    }

    @PostMapping("/venue/{booking}")
    @Transactional
    public Map<String,UUID> venue(@PathVariable UUID booking) {
        UUID user = CurrentUser.require().userId();
        var existing = jdbc.queryForList("""
                SELECT c.id FROM conversations c
                JOIN bookings b ON b.venue_id = c.venue_id AND b.booked_by_user_id = c.created_by_user_id
                WHERE b.id = ? AND b.booked_by_user_id = ? AND c.kind = 'VENUE'
                  AND c.title LIKE CONCAT('%', b.booking_ref)
                LIMIT 1
                """, UUID.class, booking, user);
        if (!existing.isEmpty()) return Map.of("id", existing.get(0));
        UUID id = UUID.randomUUID();
        if (jdbc.update("""
                INSERT INTO conversations(id,kind,venue_id,title,created_by_user_id)
                SELECT ?,'VENUE',v.id,CONCAT(LEFT(v.name,90),' · ',b.booking_ref),?
                FROM bookings b JOIN venues v ON v.id=b.venue_id
                WHERE b.id=? AND b.booked_by_user_id=? AND b.booking_status IN ('HOLD','AWAITING_CONFIRMATION','CONFIRMED','COMPLETED')
                """,id,user,booking,user)==0) throw ApiException.forbidden("BOOKING_REQUIRED","Choose one of your bookings.");
        return Map.of("id",id);
    }

    @PostMapping
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public ResponseEntity<Map<String, Object>> createConversation(@Valid @RequestBody CreateConvRequest req) {
        var me = CurrentUser.require();
        String kind = req.kind().toUpperCase();
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        if ("TEAM_GROUP".equals(kind)) {
            if (req.teamAId() == null || !teamService.isPermanentActiveMember(req.teamAId(), me.userId())) {
                throw ApiException.forbidden("TEAM_CHAT_DENIED", "Only active permanent team members can access permanent team chat (guests excluded)");
            }
            jdbc.queryForList("SELECT id FROM teams WHERE id=? FOR UPDATE",req.teamAId());
            var existing = jdbc.queryForList("SELECT id FROM conversations WHERE kind = 'TEAM_GROUP' AND team_a_id = ?", UUID.class, req.teamAId());
            if (!existing.isEmpty()) return ResponseEntity.ok(Map.of("id", existing.get(0)));
            var team = teamService.requireTeam(req.teamAId());
            jdbc.update("INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, wallpaper, created_by_user_id, created_at, updated_at) VALUES (?, 'TEAM_GROUP', ?, 'ACCEPTED', ?, ?, 'TURF_DOODLE', ?, ?, ?)",
                    id, req.teamAId(), team.getName() + " Squad Chat", "Official squad chat for " + team.getName(), me.userId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
            jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) SELECT ?, user_id, IF(role='ADMIN','ADMIN','MEMBER'), ? FROM team_memberships WHERE team_id = ? AND status = 'ACTIVE' AND is_permanent = TRUE",
                    id, java.sql.Timestamp.from(now), req.teamAId());
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "kind", kind));
        }
        if ("GROUP".equals(kind)) {
            if (req.title() == null || req.title().isBlank()) {
                throw ApiException.badRequest("TITLE_REQUIRED", "Give your group chat a name.");
            }
            String title = req.title().trim();
            if (title.length() > 140) throw ApiException.badRequest("TITLE_TOO_LONG", "Group name must be 140 characters or fewer.");
            String desc = req.description() != null ? req.description().trim() : "";
            if (desc.length() > 500) throw ApiException.badRequest("DESC_TOO_LONG", "Group description must be 500 characters or fewer.");
            String wallpaper = validWallpaper(req.wallpaper());
            byte[] avatar = req.photo() == null || req.photo().isBlank() ? null : photos.sanitise(req.photo());
            String avatarUrl = avatar == null ? null : "/api/v1/conversations/" + id + "/photo?v=" + now.toEpochMilli();
            jdbc.update("""
                    INSERT INTO conversations (id, kind, request_status, title, description, wallpaper, avatar_jpeg, avatar_url, created_by_user_id, created_at, updated_at)
                    VALUES (?, 'GROUP', 'ACCEPTED', ?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, title, desc, wallpaper, avatar, avatarUrl, me.userId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
            jdbc.update("INSERT INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, 'ADMIN', ?)",
                    id, me.userId(), java.sql.Timestamp.from(now));
            if (req.memberIds() != null) {
                for (UUID memberId : req.memberIds().stream().filter(java.util.Objects::nonNull).distinct().toList()) {
                    if (memberId.equals(me.userId())) continue;
                    if (blockRepo.existsBlockBetween(me.userId(), memberId)) continue;
                    if (jdbc.queryForList("SELECT id FROM users WHERE id=?", UUID.class, memberId).isEmpty()) continue;
                    jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, 'MEMBER', ?)",
                            id, memberId, java.sql.Timestamp.from(now));
                }
            }
            live.changed(recipients(id), "chat");
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "kind", kind));
        }
        if ("TEAM_OFFICIAL_DM".equals(kind)) {
            if (req.teamAId() == null || req.teamBId() == null) throw ApiException.badRequest("TEAMS_REQUIRED", "Both team IDs required");
            teamService.requireOfficialRepresentative(teamService.requireTeam(req.teamAId()), me.userId());
            if (req.teamAId().equals(req.teamBId())) throw ApiException.badRequest("SELF_DM","Choose another team.");
            var teamB = teamService.requireTeam(req.teamBId());
            // Both directions acquire the same locks before looking for a shared thread.
            jdbc.queryForList("SELECT id FROM teams WHERE id IN (?,?) ORDER BY id FOR UPDATE",req.teamAId(),req.teamBId());
            var prior = jdbc.queryForList("""
                    SELECT c.id FROM conversations c WHERE c.kind='TEAM_OFFICIAL_DM'
                    AND ((c.team_a_id=? AND c.team_b_id=?) OR (c.team_a_id=? AND c.team_b_id=?))
                    ORDER BY EXISTS(SELECT 1 FROM chat_messages m WHERE m.conversation_id=c.id) DESC,
                        c.updated_at DESC,c.id DESC LIMIT 1
                    """,UUID.class,req.teamAId(),req.teamBId(),req.teamBId(),req.teamAId());
            if (!prior.isEmpty()) return ResponseEntity.ok(Map.of("id",prior.get(0)));
            jdbc.update("INSERT INTO conversations (id, kind, team_a_id, team_b_id, request_status, title, created_by_user_id, created_at, updated_at) VALUES (?, 'TEAM_OFFICIAL_DM', ?, ?, 'ACCEPTED', ?, ?, ?, ?)",
                    id, req.teamAId(), req.teamBId(), req.title() != null ? req.title() : "Official Team DM",
                    me.userId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
            jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, joined_at) VALUES (?, ?, ?), (?, ?, ?)",
                    id, me.userId(), java.sql.Timestamp.from(now), id, teamB.getCaptainUserId(), java.sql.Timestamp.from(now));
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "kind", kind));
        }
        if ("PLAYER_DM".equals(kind)) {
            if (req.targetUserId() == null) throw ApiException.badRequest("TARGET_REQUIRED", "targetUserId required");
            if (me.userId().equals(req.targetUserId()) || jdbc.queryForList("SELECT user_id FROM player_profiles WHERE user_id=? AND (NOT allow_direct_chat OR profile_visibility='PRIVATE')",req.targetUserId()).size()>0)
                throw ApiException.forbidden("DM_UNAVAILABLE","Direct messaging unavailable.");
            if (blockRepo.existsBlockBetween(me.userId(), req.targetUserId())) {
                throw ApiException.forbidden("USER_BLOCKED", "Messaging unavailable due to block settings");
            }
            if (jdbc.queryForList("SELECT id FROM users WHERE id IN (?,?) ORDER BY id FOR UPDATE",
                    me.userId(),req.targetUserId()).size()!=2)
                throw ApiException.badRequest("TARGET_REQUIRED","Choose an existing player.");
            var prior = jdbc.queryForList("""
                    SELECT c.id FROM conversations c
                    JOIN conversation_members a ON a.conversation_id=c.id AND a.user_id=?
                    JOIN conversation_members b ON b.conversation_id=c.id AND b.user_id=?
                    WHERE c.kind='PLAYER_DM' ORDER BY c.updated_at DESC,c.id DESC LIMIT 1
                    """, UUID.class,me.userId(),req.targetUserId());
            if (!prior.isEmpty()) return ResponseEntity.ok(Map.of("id",prior.get(0)));
            jdbc.update("INSERT INTO conversations (id, kind, request_status, title, created_by_user_id, created_at, updated_at) VALUES (?, 'PLAYER_DM', 'ACCEPTED', ?, ?, ?, ?)",
                    id, req.title() != null ? req.title() : "Direct Chat", me.userId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
            jdbc.update("INSERT INTO conversation_members (conversation_id, user_id, joined_at) VALUES (?, ?, ?), (?, ?, ?)",
                    id, me.userId(), java.sql.Timestamp.from(now), id, req.targetUserId(), java.sql.Timestamp.from(now));
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id, "kind", kind));
        }
        throw ApiException.badRequest("INVALID_KIND", "Unknown conversation kind");
    }

    private String access(UUID id, UUID user) {
        return jdbc.queryForList("""
                SELECT c.kind FROM conversations c JOIN current_chat_access a ON c.id=a.conversation_id
                WHERE c.id=? AND a.user_id=? LIMIT 1
                """,String.class,id,user).stream().findFirst().orElseThrow(() ->
                ApiException.forbidden("CONVERSATION_ACCESS_DENIED","You no longer have access to this conversation."));
    }

    @GetMapping("/{conversationId}/messages")
    public List<Map<String,Object>> messages(@PathVariable UUID conversationId,
            @org.springframework.web.bind.annotation.RequestParam(required=false) UUID before) {
        UUID user = CurrentUser.require().userId();
        boolean official = access(conversationId,user).equals("TEAM_OFFICIAL_DM");
        return jdbc.query("""
                SELECT * FROM (
                SELECT m.id,m.acting_user_id,u.display_name,m.body,m.created_at,m.jpeg IS NOT NULL photo,
                       t.id AS tid,t.name,t.public_team_id,t.logo_url,
                       EXISTS(SELECT 1 FROM conversation_members cm WHERE cm.conversation_id=m.conversation_id
                           AND cm.user_id<>m.acting_user_id AND cm.last_read_at>=m.created_at) seen
                FROM chat_messages m JOIN users u ON u.id=m.acting_user_id LEFT JOIN teams t ON t.id=m.representing_team_id
                WHERE m.conversation_id=? AND (? IS NULL OR (m.created_at,m.id) <
                    (SELECT created_at,id FROM chat_messages WHERE conversation_id=? AND id=?))
                ORDER BY m.created_at DESC,m.id DESC LIMIT 40) page ORDER BY created_at,id
                """,(r,i)->{
            var row = new java.util.LinkedHashMap<String,Object>();
            row.put("id",SqlUuid.get(r,"id"));
            row.put("body",r.getString("body"));
            row.put("createdAt",r.getTimestamp("created_at").toInstant());
            row.put("photo",r.getBoolean("photo"));
            if (official) {
                row.put("teamName",java.util.Objects.toString(r.getString("name"),"Official team"));
                row.put("publicTeamId",r.getString("public_team_id"));
                row.put("logo",r.getString("logo_url"));
            } else {
                row.put("actingUserId",SqlUuid.get(r,"acting_user_id"));
                row.put("actingUserName",r.getString("display_name"));
                if (user.equals(SqlUuid.get(r,"acting_user_id"))) row.put("seen",r.getBoolean("seen"));
            }
            return row;
        },conversationId,before,conversationId,before);
    }

    @GetMapping(value="/{id}/photo", produces="image/jpeg")
    public ResponseEntity<byte[]> conversationPhoto(@PathVariable UUID id) {
        access(id, CurrentUser.require().userId());
        var data = jdbc.queryForList("SELECT avatar_jpeg FROM conversations WHERE id=? AND avatar_jpeg IS NOT NULL", byte[].class, id);
        if (data.isEmpty()) throw ApiException.notFound("PHOTO_UNAVAILABLE", "Group photo unavailable.");
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(data.get(0));
    }

    @GetMapping("/{id}/details")
    public Map<String, Object> details(@PathVariable UUID id) {
        UUID user = CurrentUser.require().userId();
        String kind = access(id, user);
        var row = jdbc.queryForMap("""
                SELECT c.id, c.kind, c.title, c.description, c.wallpaper, c.avatar_url, c.team_a_id, c.team_b_id,
                       t.logo_url AS team_logo_url
                FROM conversations c LEFT JOIN teams t ON t.id = c.team_a_id WHERE c.id=?
                """, id);
        UUID teamAId = row.get("team_a_id") == null ? null : UUID.fromString(row.get("team_a_id").toString());
        boolean canEdit = false;
        boolean canManageMembers = false;
        List<Map<String, Object>> participants;
        if ("TEAM_GROUP".equals(kind) && teamAId != null) {
            canEdit = teamService.isOfficialRepresentative(teamAId, user);
            participants = jdbc.query("""
                    SELECT u.id, u.display_name, u.public_player_id, pp.avatar_url, m.role
                    FROM team_memberships m JOIN users u ON u.id=m.user_id LEFT JOIN player_profiles pp ON pp.user_id=u.id
                    WHERE m.team_id=? AND m.status='ACTIVE' AND m.is_permanent=TRUE
                    ORDER BY FIELD(m.role,'ADMIN','CO_ADMIN','CAPTAIN','MEMBER','GUEST'), u.display_name
                    """, (r, i) -> Map.<String, Object>of(
                        "userId", SqlUuid.get(r, "id"), "displayName", r.getString("display_name"),
                        "publicPlayerId", r.getString("public_player_id"),
                        "avatarUrl", java.util.Objects.toString(r.getString("avatar_url"), ""),
                        "role", r.getString("role")), teamAId);
        } else if ("GROUP".equals(kind)) {
            var myRole = jdbc.queryForList("SELECT role FROM conversation_members WHERE conversation_id=? AND user_id=?", String.class, id, user);
            canEdit = !myRole.isEmpty() && "ADMIN".equals(myRole.get(0));
            canManageMembers = canEdit;
            participants = jdbc.query("""
                    SELECT u.id, u.display_name, u.public_player_id, pp.avatar_url, cm.role
                    FROM conversation_members cm JOIN users u ON u.id=cm.user_id LEFT JOIN player_profiles pp ON pp.user_id=u.id
                    WHERE cm.conversation_id=? ORDER BY FIELD(cm.role,'ADMIN','MEMBER'), u.display_name
                    """, (r, i) -> Map.<String, Object>of(
                        "userId", SqlUuid.get(r, "id"), "displayName", r.getString("display_name"),
                        "publicPlayerId", r.getString("public_player_id"),
                        "avatarUrl", java.util.Objects.toString(r.getString("avatar_url"), ""),
                        "role", r.getString("role")), id);
        } else {
            canEdit = false;
            participants = List.of();
        }
        String avatarUrl = row.get("avatar_url") != null ? row.get("avatar_url").toString()
                : (row.get("team_logo_url") != null ? row.get("team_logo_url").toString() : "");
        return Map.<String, Object>ofEntries(
                Map.entry("id", id),
                Map.entry("kind", kind),
                Map.entry("title", java.util.Objects.toString(row.get("title"), "Conversation")),
                Map.entry("description", java.util.Objects.toString(row.get("description"), "")),
                Map.entry("wallpaper", java.util.Objects.toString(row.get("wallpaper"), "TURF_DOODLE")),
                Map.entry("avatarUrl", avatarUrl),
                Map.entry("canEdit", canEdit),
                Map.entry("canManageMembers", canManageMembers),
                Map.entry("participants", participants));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/settings")
    @Transactional
    public Map<String, Object> updateSettings(@PathVariable UUID id, @RequestBody ChatSettingsRequest req) {
        UUID user = CurrentUser.require().userId();
        String kind = access(id, user);
        var row = jdbc.queryForMap("SELECT team_a_id FROM conversations WHERE id=?", id);
        UUID teamAId = row.get("team_a_id") == null ? null : UUID.fromString(row.get("team_a_id").toString());
        boolean canEditMetadata = false;
        if ("TEAM_GROUP".equals(kind) && teamAId != null) {
            canEditMetadata = teamService.isOfficialRepresentative(teamAId, user);
        } else if ("GROUP".equals(kind)) {
            var myRole = jdbc.queryForList("SELECT role FROM conversation_members WHERE conversation_id=? AND user_id=?", String.class, id, user);
            canEditMetadata = !myRole.isEmpty() && "ADMIN".equals(myRole.get(0));
        }
        boolean changingMetadata = req.title() != null || req.description() != null || req.photo() != null || Boolean.TRUE.equals(req.removePhoto());
        if (changingMetadata && !canEditMetadata) {
            throw ApiException.forbidden("CHAT_EDIT_DENIED", "Only group admins or team admin, co-admins, and captains can edit group details.");
        }
        var now = clock.instant();
        if (req.title() != null && !req.title().isBlank()) {
            String title = req.title().trim();
            if (title.length() > 140) throw ApiException.badRequest("TITLE_TOO_LONG", "Title must be 140 characters or fewer.");
            jdbc.update("UPDATE conversations SET title=?, updated_at=? WHERE id=?", title, java.sql.Timestamp.from(now), id);
        }
        if (req.description() != null) {
            String desc = req.description().trim();
            if (desc.length() > 500) throw ApiException.badRequest("DESC_TOO_LONG", "Description must be 500 characters or fewer.");
            jdbc.update("UPDATE conversations SET description=?, updated_at=? WHERE id=?", desc, java.sql.Timestamp.from(now), id);
        }
        if (req.wallpaper() != null && !req.wallpaper().isBlank()) {
            String wp = validWallpaper(req.wallpaper());
            jdbc.update("UPDATE conversations SET wallpaper=? WHERE id=?", wp, id);
        }
        if (Boolean.TRUE.equals(req.removePhoto())) {
            jdbc.update("UPDATE conversations SET avatar_jpeg=NULL, avatar_url=NULL WHERE id=?", id);
        } else if (req.photo() != null && !req.photo().isBlank()) {
            byte[] clean = photos.sanitise(req.photo());
            String url = "/api/v1/conversations/" + id + "/photo?v=" + now.toEpochMilli();
            jdbc.update("UPDATE conversations SET avatar_jpeg=?, avatar_url=? WHERE id=?", clean, url, id);
        }
        live.changed(recipients(id), "chat");
        return details(id);
    }

    @PostMapping("/{id}/members")
    @Transactional
    public Map<String, Object> addGroupMember(@PathVariable UUID id, @Valid @RequestBody GroupMemberRequest req) {
        UUID user = CurrentUser.require().userId();
        if (!"GROUP".equals(access(id, user))) {
            throw ApiException.badRequest("NOT_CUSTOM_GROUP", "Only custom group chats support adding members here. Manage squad members from Teams.");
        }
        var myRole = jdbc.queryForList("SELECT role FROM conversation_members WHERE conversation_id=? AND user_id=?", String.class, id, user);
        if (myRole.isEmpty() || !"ADMIN".equals(myRole.get(0))) {
            throw ApiException.forbidden("GROUP_ADMIN_REQUIRED", "Only the group admin can add members.");
        }
        if (blockRepo.existsBlockBetween(user, req.userId())) {
            throw ApiException.forbidden("USER_BLOCKED", "Cannot add this player due to block settings.");
        }
        if (jdbc.queryForList("SELECT id FROM users WHERE id=?", UUID.class, req.userId()).isEmpty()) {
            throw ApiException.notFound("USER_NOT_FOUND", "Player not found.");
        }
        jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, 'MEMBER', ?)",
                id, req.userId(), java.sql.Timestamp.from(clock.instant()));
        live.changed(recipients(id), "chat");
        return details(id);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{id}/members/{memberId}")
    @Transactional
    public Map<String, String> removeGroupMember(@PathVariable UUID id, @PathVariable UUID memberId) {
        UUID user = CurrentUser.require().userId();
        if (!"GROUP".equals(access(id, user))) {
            throw ApiException.badRequest("NOT_CUSTOM_GROUP", "Manage squad members from Teams.");
        }
        if (!user.equals(memberId)) {
            var myRole = jdbc.queryForList("SELECT role FROM conversation_members WHERE conversation_id=? AND user_id=?", String.class, id, user);
            if (myRole.isEmpty() || !"ADMIN".equals(myRole.get(0))) {
                throw ApiException.forbidden("GROUP_ADMIN_REQUIRED", "Only the group admin can remove other members.");
            }
        }
        var prior = recipients(id);
        jdbc.update("DELETE FROM conversation_members WHERE conversation_id=? AND user_id=?", id, memberId);
        live.changed(prior, "chat");
        return Map.of("status", "removed");
    }

    @GetMapping(value="/{id}/messages/{message}/photo", produces="image/jpeg")
    public ResponseEntity<byte[]> photo(@PathVariable UUID id,@PathVariable UUID message) {
        access(id,CurrentUser.require().userId());
        var data = jdbc.queryForList("SELECT jpeg FROM chat_messages WHERE conversation_id=? AND id=? AND jpeg IS NOT NULL",
                byte[].class,id,message);
        if (data.isEmpty()) throw ApiException.notFound("ATTACHMENT","Image unavailable.");
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(data.get(0));
    }

    @PostMapping("/{id}/preferences")
    @Transactional
    public void preferences(@PathVariable UUID id,@RequestBody Preferences input) {
        UUID user = CurrentUser.require().userId();
        access(id,user);
        jdbc.update("INSERT IGNORE INTO conversation_members(conversation_id,user_id) VALUES (?,?)",id,user);
        if (input.muted()!=null)
            jdbc.update("UPDATE conversation_members SET muted=? WHERE conversation_id=? AND user_id=?",input.muted(),id,user);
        if (input.readThrough()!=null && jdbc.update("""
                UPDATE conversation_members cm JOIN chat_messages m ON m.conversation_id=cm.conversation_id
                SET cm.last_read_at=m.created_at WHERE cm.conversation_id=? AND cm.user_id=? AND m.id=?
                AND (cm.last_read_at IS NULL OR cm.last_read_at<m.created_at)
                """,id,user,input.readThrough())>0) live.changed(recipients(id), "chat");
    }

    private List<UUID> recipients(UUID id) {
        return jdbc.queryForList("SELECT DISTINCT user_id FROM current_chat_access WHERE conversation_id=?",UUID.class,id);
    }

    @PostMapping("/{conversationId}/messages")
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public ResponseEntity<Map<String,Object>> send(@PathVariable UUID conversationId, @Valid @RequestBody SendMessageRequest req) {
        UUID user = CurrentUser.require().userId();
        jdbc.queryForList("SELECT id FROM conversations WHERE id=? FOR UPDATE",conversationId);
        boolean official = access(conversationId,user).equals("TEAM_OFFICIAL_DM");
        UUID team = req.representingTeamId();
        if (official) {
            if (team==null || jdbc.queryForList("""
                    SELECT tm.id FROM team_memberships tm JOIN conversations c
                    ON tm.team_id IN (c.team_a_id,c.team_b_id)
                    WHERE c.id=? AND tm.team_id=? AND tm.user_id=? AND tm.status='ACTIVE' AND tm.is_permanent
                    AND tm.role IN ('ADMIN','CO_ADMIN','CAPTAIN') FOR UPDATE
                    """,conversationId,team,user).isEmpty())
                throw ApiException.forbidden("IDENTITY","Choose an authorised participating team.");
        } else if (team!=null) throw ApiException.badRequest("IDENTITY","Send as yourself in this conversation.");
        if (req.clientId()!=null) {
            var existing = jdbc.queryForList("SELECT id FROM chat_messages WHERE conversation_id=? AND acting_user_id=? AND client_id=?",
                    UUID.class,conversationId,user,req.clientId());
            if (!existing.isEmpty()) return ResponseEntity.ok(Map.of("id",existing.get(0)));
        }
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        jdbc.update("""
                INSERT INTO chat_messages(id,conversation_id,acting_user_id,representing_team_id,body,created_at,jpeg,client_id)
                VALUES(?,?,?,?,?,?,?,?)
                """,id,conversationId,user,team,req.body().trim(),java.sql.Timestamp.from(now),
                req.photo()==null ? null : photos.sanitise(req.photo()),req.clientId());
        jdbc.update("UPDATE conversations SET updated_at=? WHERE id=?",java.sql.Timestamp.from(now),conversationId);
        var recipients = recipients(conversationId);
        live.changed(recipients,"chat");
        var muted = jdbc.queryForList("SELECT user_id FROM conversation_members WHERE conversation_id=? AND muted",UUID.class,conversationId);
        for (UUID u : recipients) if (!user.equals(u) && !muted.contains(u))
            notifications.createAndDispatch(u,"CHAT","INFO",official ? "Official team message" : "New message",
                    "Open Messages to read the conversation.","/messages?id="+conversationId,null,"CHAT",conversationId,false,now,null);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id",id));
    }

    public record Preferences(Boolean muted, UUID readThrough) {}
    public record CreateConvRequest(@NotBlank String kind, UUID teamAId, UUID teamBId, UUID targetUserId, String title,
                                    String description, String wallpaper, List<UUID> memberIds,
                                    @jakarta.validation.constraints.Size(max=699052) String photo) {}
    public record ChatSettingsRequest(String title, String description, String wallpaper,
                                      @jakarta.validation.constraints.Size(max=699052) String photo, Boolean removePhoto) {}
    public record GroupMemberRequest(@NotNull UUID userId) {}
    public record SendMessageRequest(@NotBlank @jakarta.validation.constraints.Size(max=3000) String body,
            UUID representingTeamId, UUID clientId, @jakarta.validation.constraints.Size(max=699052) String photo) {}
}
