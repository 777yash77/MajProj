package com.playgrid.identity.api;

import com.playgrid.identity.domain.ContentReport;
import com.playgrid.identity.domain.PlayerProfile;
import com.playgrid.identity.domain.UserAccount;
import com.playgrid.identity.domain.UserBlock;
import com.playgrid.identity.persistence.ContentReportRepository;
import com.playgrid.identity.persistence.PlayerProfileRepository;
import com.playgrid.identity.persistence.UserAccountRepository;
import com.playgrid.identity.persistence.UserBlockRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.PageResponse;
import com.playgrid.social.application.SportPhotos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PlayerController {
    private final UserAccountRepository userRepo;
    private final PlayerProfileRepository profileRepo;
    private final UserBlockRepository blockRepo;
    private final ContentReportRepository reportRepo;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final SportPhotos photos;
    private final com.playgrid.rewards.application.RewardService rewardService;
    private final Clock clock;

    public PlayerController(UserAccountRepository userRepo, PlayerProfileRepository profileRepo,
                            UserBlockRepository blockRepo, ContentReportRepository reportRepo,
                            JdbcTemplate jdbc, AuditService audit, SportPhotos photos,
                            com.playgrid.rewards.application.RewardService rewardService, Clock clock) {
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.blockRepo = blockRepo;
        this.reportRepo = reportRepo;
        this.jdbc = jdbc;
        this.audit = audit;
        this.photos = photos;
        this.rewardService = rewardService;
        this.clock = clock;
    }

    public PageResponse<PublicPlayerDto> search(
            UUID districtId, boolean recruitmentOnly, Boolean lookingForTeam, Boolean availableAsGuest,
            String sport, String experienceBand, String q, int page, int size) {
        return search(districtId, recruitmentOnly, lookingForTeam, availableAsGuest, true, sport, experienceBand, q, page, size);
    }

    @GetMapping("/players")
    public PageResponse<PublicPlayerDto> search(
            @RequestParam(required = false) UUID districtId,
            @RequestParam(defaultValue = "false") boolean recruitmentOnly,
            @RequestParam(required = false) Boolean lookingForTeam,
            @RequestParam(required = false) Boolean availableAsGuest,
            @RequestParam(defaultValue = "true") boolean includeBots,
            @RequestParam(required = false) String sport,
            @RequestParam(required = false) String experienceBand,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int limit = Math.max(1, Math.min(size, 50));
        int offset = Math.max(0, page);
        StringBuilder where = new StringBuilder(" FROM player_profiles p JOIN users u ON u.id=p.user_id WHERE p.profile_visibility <> 'PRIVATE'");
        java.util.List<Object> params = new java.util.ArrayList<>();
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        if (viewer == null) {
            where.append(" AND p.profile_visibility='PUBLIC'");
        } else {
            where.append(" AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE (b.blocker_id=? AND b.blocked_id=p.user_id) OR (b.blocked_id=? AND b.blocker_id=p.user_id))");
            params.add(viewer);
            params.add(viewer);
        }
        if (districtId != null) { where.append(" AND p.district_id=?"); params.add(districtId); }
        if (recruitmentOnly) { where.append(" AND p.recruitment_open=TRUE"); }
        if (Boolean.TRUE.equals(lookingForTeam)) { where.append(" AND p.looking_for_team=TRUE"); }
        if (Boolean.TRUE.equals(availableAsGuest)) { where.append(" AND p.available_as_guest=TRUE"); }
        if (!includeBots) { where.append(" AND p.is_beta_bot=FALSE"); }
        if (sport != null && !sport.isBlank()) { where.append(" AND UPPER(p.sports_csv) LIKE ?"); params.add("%" + sport.trim().toUpperCase() + "%"); }
        if (experienceBand != null && !experienceBand.isBlank()) { where.append(" AND p.experience_band=?"); params.add(experienceBand.trim().toUpperCase()); }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            where.append(" AND (LOWER(u.display_name) LIKE ? OR LOWER(COALESCE(p.username,'')) LIKE ? OR LOWER(COALESCE(p.positions_csv,'')) LIKE ? OR LOWER(COALESCE(p.temp_availability,'')) LIKE ?)");
            params.add(like); params.add(like); params.add(like); params.add(like);
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class, params.toArray());
        params.add(limit);
        params.add((long) offset * limit);
        var items = jdbc.query("""
                SELECT u.id, u.public_player_id, u.display_name, p.username, p.avatar_url, p.cover_url, p.bio,
                       p.district_id, p.sports_csv, p.positions_csv, p.experience_band, p.availability_note,
                       p.temp_availability, p.jersey_number, p.preferred_hand_foot, p.recruitment_open,
                       p.looking_for_team, p.available_as_guest, p.profile_visibility, p.allow_direct_chat,
                       p.show_stats_public, p.search_opt_in_area, p.profile_theme, p.accent_preset, p.profile_layout,
                       p.featured_team_id, p.pinned_post_id, p.is_beta_bot, p.account_origin,
                       s.appearances, s.guest_appearances, s.wins, s.draws, s.losses, s.win_rate_pct
                """ + where.toString().replace("FROM player_profiles p JOIN users u ON u.id=p.user_id",
                "FROM player_profiles p JOIN users u ON u.id=p.user_id LEFT JOIN verified_player_stats s ON s.user_id=u.id")
                + " ORDER BY u.display_name, p.user_id LIMIT ? OFFSET ?",
                (r, i) -> {
                    boolean showStats = r.getBoolean("show_stats_public");
                    PlayerStatsDto stats = showStats
                            ? new PlayerStatsDto(r.getInt("appearances"), r.getInt("guest_appearances"),
                                    r.getInt("wins"), r.getInt("draws"), r.getInt("losses"), r.getDouble("win_rate_pct"))
                            : null;
                    return new PublicPlayerDto(
                            com.playgrid.shared.db.SqlUuid.get(r, "id"), r.getString("public_player_id"),
                            r.getString("display_name"), r.getString("username"), r.getString("avatar_url"),
                            r.getString("cover_url"), r.getString("bio"),
                            com.playgrid.shared.db.SqlUuid.get(r, "district_id"),
                            r.getString("sports_csv"), r.getString("positions_csv"), r.getString("experience_band"),
                            r.getString("availability_note"), r.getString("temp_availability"),
                            r.getObject("jersey_number") == null ? null : r.getInt("jersey_number"),
                            r.getString("preferred_hand_foot"), r.getBoolean("recruitment_open"),
                            r.getBoolean("looking_for_team"), r.getBoolean("available_as_guest"),
                            r.getString("profile_visibility"), null, null, r.getBoolean("allow_direct_chat"),
                            showStats, r.getString("search_opt_in_area"),
                            r.getString("profile_theme"), r.getString("accent_preset"), r.getString("profile_layout"),
                            com.playgrid.shared.db.SqlUuid.get(r, "featured_team_id"),
                            com.playgrid.shared.db.SqlUuid.get(r, "pinned_post_id"),
                            r.getBoolean("is_beta_bot"), r.getString("account_origin"), stats, List.of());
                }, params.toArray());
        long tot = total == null ? 0L : total;
        return new PageResponse<>(items, offset, limit, tot, (int) ((tot + limit - 1) / limit));
    }

    private PlayerProfile visibleProfile(UUID userId) {
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        PlayerProfile profile = profileRepo.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PLAYER_NOT_FOUND", "Player profile unavailable"));
        if (!userId.equals(viewer) && ("PRIVATE".equals(profile.getProfileVisibility())
                || (viewer == null && !"PUBLIC".equals(profile.getProfileVisibility()))
                || (viewer != null && blockRepo.existsBlockBetween(viewer, userId)))) {
            throw ApiException.notFound("PLAYER_NOT_FOUND", "Player profile unavailable");
        }
        return profile;
    }

    private static final List<String> STYLES = List.of("Fierce Competitor",
            "Cool and Composed",
            "Tactical Thinker",
            "Team Player",
            "Here for Fun",
            "Weekend Warrior",
            "Fitness Enthusiast",
            "Social Player",
            "Rising Talent",
            "All-Rounder",
            "Competitive Athlete",
            "Friendly Challenger");

    @PutMapping("/me/profile/styles")
    @Transactional
    public List<String> saveStyles(@RequestBody List<String> labels) {
        UUID actor = CurrentUser.require().userId();
        if (labels.size()>3 || new java.util.HashSet<>(labels).size()!=labels.size()
                || labels.stream().anyMatch(s -> s==null || !STYLES.contains(s)))
            throw ApiException.badRequest("INVALID_STYLES","Choose a primary style and up to two different additional styles.");
        if (labels.isEmpty()) jdbc.update("DELETE FROM player_styles WHERE user_id=?", actor);
        else jdbc.update("""
                INSERT INTO player_styles(user_id,labels) VALUES (?,?) AS incoming
                ON DUPLICATE KEY UPDATE labels=incoming.labels
                """,actor,String.join(",",labels));
        return labels;
    }

    @GetMapping("/players/{userId}/overview")
    public Map<String, Object> overview(@PathVariable UUID userId) {
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        PlayerProfile profile = visibleProfile(userId);
        boolean isSelf = userId.equals(viewer);

        var posts = jdbc.query("""
                SELECT p.id, p.body, p.sport_code, p.audience, p.post_type, p.created_at, photo.description FROM posts p
                LEFT JOIN public_sport_photos photo ON photo.post_id=p.id
                WHERE author_user_id=? AND team_id IS NULL AND club_id IS NULL AND deleted_at IS NULL AND audience IN ('DISTRICT','STATE','NATIONAL')
                  AND NOT EXISTS (SELECT 1 FROM content_reports r WHERE r.target_type='POST' AND r.target_id=p.id
                        AND r.reporter_user_id=? AND r.status='OPEN')
                ORDER BY (p.id=?) DESC, p.created_at DESC, p.id DESC LIMIT 12
                """, (r, i) -> Map.<String, Object>of(
                    "id", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "body", r.getString("body"),
                    "photoDescription", java.util.Objects.toString(r.getString("description"), ""),
                    "sportCode", java.util.Objects.toString(r.getString("sport_code"), ""),
                    "postType", r.getString("post_type"),
                    "createdAt", r.getTimestamp("created_at").toInstant().toString()), userId, viewer, profile.getPinnedPostId());
        boolean statsVisible = isSelf || profile.isShowStatsPublic();
        var memberships = !isSelf ? List.of() : jdbc.queryForList("""
                SELECT t.name AS teamName,c.name AS clubName,m.status,m.role,m.joined_at AS joinedAt,m.left_at AS leftAt
                FROM team_memberships m JOIN teams t ON t.id=m.team_id LEFT JOIN clubs c ON c.id=t.club_id
                WHERE m.user_id=? AND m.is_permanent ORDER BY m.joined_at DESC LIMIT 30
                """,userId);
        var sports = !statsVisible ? List.of() : jdbc.queryForList("""
                SELECT s.name, COUNT(*) AS appearances FROM fixture_participants fp
                JOIN fixtures f ON f.id=fp.fixture_id JOIN sport_formats sf ON sf.id=f.sport_format_id
                JOIN sports s ON s.id=sf.sport_id
                WHERE fp.user_id=? AND f.status='VERIFIED' AND fp.source='MUTUAL' AND NOT f.is_synthetic
                GROUP BY s.id,s.name ORDER BY appearances DESC,s.name
                """,userId);
        var achievements = !statsVisible ? List.of() : jdbc.queryForList("""
                SELECT rc.code, rc.title, q.claimed_at AS claimedAt FROM user_reward_claims q
                JOIN reward_catalog rc ON rc.code=q.reward_code
                WHERE q.user_id=? AND rc.category='PARTICIPATION' ORDER BY q.claimed_at DESC
                """,userId);
        var matches = !statsVisible ? List.of() : jdbc.query("""
                SELECT f.id, f.fixture_ref, ht.name AS home_name, at.name AS away_name, f.home_score, f.away_score, f.status, f.start_at
                FROM fixture_participants fa JOIN fixtures f ON f.id=fa.fixture_id
                JOIN teams ht ON ht.id=f.home_team_id JOIN teams at ON at.id=f.away_team_id
                WHERE fa.user_id=? AND f.status='VERIFIED' AND fa.source='MUTUAL' ORDER BY f.start_at DESC LIMIT 12
                """, (r, i) -> Map.<String, Object>of(
                    "id", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "fixtureRef", r.getString("fixture_ref"),
                    "homeTeamName", r.getString("home_name"),
                    "awayTeamName", r.getString("away_name"),
                    "homeScore", r.getInt("home_score"),
                    "awayScore", r.getInt("away_score"),
                    "status", r.getString("status"),
                    "startAt", r.getTimestamp("start_at").toInstant().toString()), userId);
        Integer followers = jdbc.queryForObject("""
                SELECT COUNT(*) FROM social_follows sf
                WHERE sf.kind='PLAYER' AND sf.target_id=?
                  AND (CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin IS NULL OR NOT EXISTS (
                      SELECT 1 FROM user_blocks b
                      WHERE (b.blocker_id=? AND b.blocked_id=sf.user_id)
                         OR (b.blocked_id=? AND b.blocker_id=sf.user_id)
                  ))
                """, Integer.class, userId, viewer, viewer, viewer);
        Integer followingCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM social_follows sf
                WHERE sf.user_id=?
                  AND (sf.kind<>'PLAYER' OR CAST(? AS CHAR(36) CHARACTER SET ascii) COLLATE ascii_bin IS NULL OR NOT EXISTS (
                      SELECT 1 FROM user_blocks b
                      WHERE (b.blocker_id=? AND b.blocked_id=sf.target_id)
                         OR (b.blocked_id=? AND b.blocker_id=sf.target_id)
                  ))
                """, Integer.class, userId, viewer, viewer, viewer);
        boolean isFollowing = viewer != null && !isSelf && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM social_follows WHERE user_id=? AND kind='PLAYER' AND target_id=?)",
                Boolean.class, viewer, userId));
        boolean followsYou = viewer != null && !isSelf && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM social_follows WHERE user_id=? AND kind='PLAYER' AND target_id=?)",
                Boolean.class, userId, viewer));
        var out = new java.util.LinkedHashMap<String, Object>();
        var styles = jdbc.queryForList("SELECT labels FROM player_styles WHERE user_id=?",String.class,userId);
        out.put("styles",styles.isEmpty()?List.of():List.of(styles.get(0).split(",")));
        if (isSelf) out.put("styleOptions",STYLES);
        out.put("privateProfile", false);
        out.put("posts", posts);
        out.put("matches", matches);
        out.put("sports", sports);
        out.put("memberships", memberships);
        out.put("achievements", achievements);
        out.put("followers", followers == null ? 0 : followers);
        out.put("followingCount", followingCount == null ? 0 : followingCount);
        out.put("isFollowing", isFollowing);
        out.put("followsYou", followsYou);
        out.put("mutual", isFollowing && followsYou);
        return out;
    }

    @GetMapping("/players/{userId}")
    public PublicPlayerDto getProfile(@PathVariable UUID userId) {
        PlayerProfile profile = visibleProfile(userId);
        return toPublicDto(profile);
    }

    @PutMapping("/me/profile")
    @Transactional
    public PublicPlayerDto updateMyProfile(@Valid @RequestBody UpdateProfileRequest req) {
        var me = CurrentUser.require();
        if (req.avatarUrl() != null && !req.avatarUrl().isBlank()) {
            throw ApiException.badRequest("PHOTO_UPLOAD_REQUIRED", "Upload an image using the profile photo control.");
        }
        if (req.jerseyNumber() != null && (req.jerseyNumber() < 0 || req.jerseyNumber() > 99)) {
            throw ApiException.badRequest("INVALID_JERSEY_NUMBER", "Jersey number must be between 0 and 99.");
        }
        if (req.username() != null && !req.username().isBlank()) {
            String un = req.username().trim().toLowerCase();
            if (!un.matches("^[a-z0-9_]{3,32}$")) {
                throw ApiException.badRequest("INVALID_USERNAME", "Username must be 3–32 lowercase letters, numbers, or underscores.");
            }
            Integer taken = jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE username=? AND user_id<>?", Integer.class, un, me.userId());
            if (taken != null && taken > 0) {
                throw ApiException.conflict("USERNAME_TAKEN", "That username is already taken.");
            }
        }
        UserAccount user = userRepo.findById(me.userId())
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (req.displayName() != null && !req.displayName().isBlank()) {
            user.setDisplayName(req.displayName().trim(), clock.instant());
            userRepo.save(user);
        }
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseGet(() -> new PlayerProfile(me.userId(), req.districtId(), clock.instant()));
        profile.update(req.bio(), req.districtId(), req.sportsCsv(), req.positionsCsv(), req.experienceBand(),
                req.availabilityNote(), req.recruitmentOpen(), req.showStatsPublic(), req.allowDirectChat(),
                req.searchOptInArea(), null, req.jerseyNumber(), req.preferredHandFoot(), clock.instant());
        profile.updateExtended(req.username(), req.profileVisibility(), req.socialLinksJson(),
                req.notificationPrefsJson(), req.lookingForTeam(), req.availableAsGuest(),
                req.tempAvailability(), clock.instant());
        UUID validatedTeam = req.featuredTeamId();
        if (validatedTeam != null) {
            Integer memberOk = jdbc.queryForObject("SELECT COUNT(*) FROM team_memberships WHERE team_id=? AND user_id=? AND status='ACTIVE'",
                    Integer.class, validatedTeam, me.userId());
            if (memberOk == null || memberOk == 0) {
                throw ApiException.forbidden("TEAM_NOT_YOURS", "Choose one of your active teams as your featured team.");
            }
        }
        UUID validatedPost = req.pinnedPostId();
        if (validatedPost != null) {
            Integer postOk = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE id=? AND author_user_id=? AND deleted_at IS NULL AND audience IN ('DISTRICT','STATE','NATIONAL') AND team_id IS NULL AND club_id IS NULL",
                    Integer.class, validatedPost, me.userId());
            if (postOk == null || postOk == 0) {
                throw ApiException.forbidden("POST_NOT_YOURS", "Only your own active posts can be pinned.");
            }
        }
        profile.updateCustomization(req.profileTheme(), req.accentPreset(), req.profileLayout(),
                validatedTeam, validatedPost,
                Boolean.TRUE.equals(req.clearFeaturedTeam()), Boolean.TRUE.equals(req.clearPinnedPost()), clock.instant());
        profileRepo.saveAndFlush(profile);
        userRepo.flush();
        rewardService.evaluateProfileCompletion(me.userId(), true);
        return toPublicDto(profile);
    }

    @GetMapping(value = "/players/{userId}/cover", produces = "image/jpeg")
    public org.springframework.http.ResponseEntity<byte[]> getCover(@PathVariable UUID userId) {
        visibleProfile(userId);
        var rows = jdbc.queryForList("SELECT cover_jpeg FROM player_profiles WHERE user_id=? AND cover_jpeg IS NOT NULL", byte[].class, userId);
        if (rows.isEmpty()) throw ApiException.notFound("COVER_UNAVAILABLE", "Cover photo not set");
        return org.springframework.http.ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .body(rows.get(0));
    }

    @PutMapping("/me/profile/cover")
    @Transactional
    public PublicPlayerDto uploadCover(@Valid @RequestBody PhotoUploadRequest req) {
        var me = CurrentUser.require();
        byte[] clean = photos.sanitise(req.photo());
        var now = clock.instant();
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseGet(() -> profileRepo.saveAndFlush(new PlayerProfile(me.userId(), null, now)));
        String url = "/api/v1/players/" + me.userId() + "/cover?v=" + now.toEpochMilli();
        jdbc.update("UPDATE player_profiles SET cover_jpeg=?, cover_url=?, updated_at=? WHERE user_id=?",
                clean, url, java.sql.Timestamp.from(now), me.userId());
        profile.setCoverUrl(url, now);
        rewardService.evaluateProfileCompletion(me.userId(), true);
        return toPublicDto(profile);
    }

    @DeleteMapping("/me/profile/cover")
    @Transactional
    public PublicPlayerDto deleteCover() {
        var me = CurrentUser.require();
        var now = clock.instant();
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseThrow(() -> ApiException.notFound("PLAYER_NOT_FOUND", "Player profile not found"));
        jdbc.update("UPDATE player_profiles SET cover_jpeg=NULL, cover_url=NULL, updated_at=? WHERE user_id=?",
                java.sql.Timestamp.from(now), me.userId());
        profile.setCoverUrl(null, now);
        return toPublicDto(profile);
    }

    @GetMapping(value = "/players/{userId}/photo", produces = "image/jpeg")
    public org.springframework.http.ResponseEntity<byte[]> getPhoto(@PathVariable UUID userId) {
        visibleProfile(userId);
        var rows = jdbc.queryForList("SELECT avatar_jpeg FROM player_profiles WHERE user_id=? AND avatar_jpeg IS NOT NULL", byte[].class, userId);
        if (rows.isEmpty()) throw ApiException.notFound("PHOTO_UNAVAILABLE", "Profile photo not set");
        return org.springframework.http.ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .body(rows.get(0));
    }

    @PutMapping("/me/profile/photo")
    @Transactional
    public PublicPlayerDto uploadPhoto(@Valid @RequestBody PhotoUploadRequest req) {
        var me = CurrentUser.require();
        byte[] clean = photos.sanitise(req.photo());
        var now = clock.instant();
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseGet(() -> profileRepo.saveAndFlush(new PlayerProfile(me.userId(), null, now)));
        String url = "/api/v1/players/" + me.userId() + "/photo?v=" + now.toEpochMilli();
        jdbc.update("UPDATE player_profiles SET avatar_jpeg=?, avatar_url=?, updated_at=? WHERE user_id=?",
                clean, url, java.sql.Timestamp.from(now), me.userId());
        profile.setAvatarUrl(url, now);
        rewardService.evaluateProfileCompletion(me.userId(), true);
        return toPublicDto(profile);
    }

    @DeleteMapping("/me/profile/photo")
    @Transactional
    public PublicPlayerDto deletePhoto() {
        var me = CurrentUser.require();
        var now = clock.instant();
        PlayerProfile profile = profileRepo.findById(me.userId())
                .orElseThrow(() -> ApiException.notFound("PLAYER_NOT_FOUND", "Player profile not found"));
        jdbc.update("UPDATE player_profiles SET avatar_jpeg=NULL, avatar_url=NULL, updated_at=? WHERE user_id=?",
                java.sql.Timestamp.from(now), me.userId());
        profile.setAvatarUrl(null, now);
        return toPublicDto(profile);
    }

    @GetMapping("/me/blocks")
    public List<BlockDto> myBlocks() {
        var me = CurrentUser.require();
        return blockRepo.findByBlockerId(me.userId()).stream()
                .map(b -> new BlockDto(b.getBlockedId(), b.getReason(), b.getCreatedAt().toString()))
                .toList();
    }

    @PostMapping("/me/blocks")
    @Transactional
    public BlockDto blockUser(@Valid @RequestBody BlockRequest req) {
        var me = CurrentUser.require();
        if (me.userId().equals(req.blockedUserId())) {
            throw ApiException.badRequest("SELF_BLOCK", "Cannot block yourself");
        }
        UserBlock existing = blockRepo.findByBlockerIdAndBlockedId(me.userId(), req.blockedUserId()).orElse(null);
        if (existing != null) {
            return new BlockDto(existing.getBlockedId(), existing.getReason(), existing.getCreatedAt().toString());
        }
        UserBlock saved = blockRepo.save(new UserBlock(me.userId(), req.blockedUserId(), req.reason(), clock.instant()));
        audit.record(me.userId(), "USER_BLOCKED", "USER", req.blockedUserId(), Map.of());
        return new BlockDto(saved.getBlockedId(), saved.getReason(), saved.getCreatedAt().toString());
    }

    @DeleteMapping("/me/blocks/{blockedUserId}")
    @Transactional
    public Map<String, String> unblock(@PathVariable UUID blockedUserId) {
        var me = CurrentUser.require();
        blockRepo.findByBlockerIdAndBlockedId(me.userId(), blockedUserId).ifPresent(blockRepo::delete);
        return Map.of("status", "unblocked");
    }

    @PostMapping("/reports")
    @Transactional
    public Map<String, Object> submitReport(@Valid @RequestBody ReportRequest req) {
        var me = CurrentUser.require();
        ContentReport report = reportRepo.save(new ContentReport(
                me.userId(), req.targetType().toUpperCase(), req.targetId(),
                req.reasonCode().toUpperCase(), req.details(), clock.instant()
        ));
        audit.record(me.userId(), "CONTENT_REPORTED", report.getTargetType(), report.getTargetId(),
                Map.of("reportId", report.getId().toString(), "reasonCode", report.getReasonCode()));
        return Map.of("id", report.getId(), "status", report.getStatus());
    }

    private PublicPlayerDto toPublicDto(PlayerProfile p) {
        UserAccount u = userRepo.findById(p.getUserId()).orElse(null);
        if (u == null) {
            return null;
        }
        PlayerStatsDto stats = null;
        if (p.isShowStatsPublic() || CurrentUser.getOptional().filter(v -> v.userId().equals(p.getUserId())).isPresent()) {
            var rows = jdbc.query(
                    "SELECT appearances, guest_appearances, wins, draws, losses, win_rate_pct FROM verified_player_stats WHERE user_id = ?",
                    (rs, i) -> new PlayerStatsDto(rs.getInt("appearances"), rs.getInt("guest_appearances"),
                            rs.getInt("wins"), rs.getInt("draws"), rs.getInt("losses"), rs.getDouble("win_rate_pct")),
                    p.getUserId()
            );
            stats = rows.isEmpty() ? new PlayerStatsDto(0, 0, 0, 0, 0, 0.0) : rows.get(0);
        }
        List<String> teams = jdbc.queryForList(
                "SELECT t.name FROM team_memberships m JOIN teams t ON t.id = m.team_id WHERE m.user_id = ? AND m.status = 'ACTIVE' AND m.is_permanent = TRUE ORDER BY t.name",
                String.class, p.getUserId()
        );
        // Never expose email, phone, private home location, or exact search position on public profiles.
        return new PublicPlayerDto(
                u.getId(), u.getPublicPlayerId(), u.getDisplayName(), p.getUsername(), p.getAvatarUrl(), p.getCoverUrl(), p.getBio(),
                p.getDistrictId(), p.getSportsCsv(), p.getPositionsCsv(), p.getExperienceBand(),
                p.getAvailabilityNote(), p.getTempAvailability(), p.getJerseyNumber(), p.getPreferredHandFoot(),
                p.isRecruitmentOpen(), p.isLookingForTeam(), p.isAvailableAsGuest(), p.getProfileVisibility(),
                p.getSocialLinksJson(), CurrentUser.getOptional().filter(v -> v.userId().equals(p.getUserId())).isPresent() ? p.getNotificationPrefsJson() : null, p.isAllowDirectChat(), p.isShowStatsPublic(),
                p.getSearchOptInArea(), p.getProfileTheme(), p.getAccentPreset(), p.getProfileLayout(),
                p.getFeaturedTeamId(), p.getPinnedPostId(), p.isBetaBot(), p.getAccountOrigin(), stats, teams
        );
    }

    public record PlayerStatsDto(int appearances, int guestAppearances, int wins, int draws, int losses, double winRatePct) {}
    public record PublicPlayerDto(
            UUID userId, String publicPlayerId, String displayName, String username, String avatarUrl, String coverUrl, String bio,
            UUID districtId, String sportsCsv, String positionsCsv, String experienceBand,
            String availabilityNote, String tempAvailability, Integer jerseyNumber, String preferredHandFoot,
            boolean recruitmentOpen, boolean lookingForTeam, boolean availableAsGuest, String profileVisibility,
            String socialLinksJson, String notificationPrefsJson, boolean allowDirectChat, boolean showStatsPublic,
            String searchOptInArea, String profileTheme, String accentPreset, String profileLayout,
            UUID featuredTeamId, UUID pinnedPostId, boolean isBetaBot, String accountOrigin, PlayerStatsDto stats, List<String> activeTeams
    ) {}
    public record UpdateProfileRequest(
            String displayName, String username, String bio, UUID districtId, String sportsCsv, String positionsCsv,
            String experienceBand, String availabilityNote, String tempAvailability, Integer jerseyNumber, String preferredHandFoot,
            Boolean recruitmentOpen, Boolean lookingForTeam, Boolean availableAsGuest, String profileVisibility,
            String socialLinksJson, String notificationPrefsJson, Boolean showStatsPublic, Boolean allowDirectChat,
            String searchOptInArea, String avatarUrl, String profileTheme, String accentPreset, String profileLayout,
            UUID featuredTeamId, UUID pinnedPostId, Boolean clearFeaturedTeam, Boolean clearPinnedPost
    ) {}
    public record PhotoUploadRequest(@NotBlank @jakarta.validation.constraints.Size(max = 699052) String photo) {}
    public record BlockRequest(@NotNull UUID blockedUserId, String reason) {}
    public record BlockDto(UUID blockedUserId, String reason, String createdAt) {}
    public record ReportRequest(@NotBlank String targetType, @NotNull UUID targetId, @NotBlank String reasonCode, String details) {}
}
