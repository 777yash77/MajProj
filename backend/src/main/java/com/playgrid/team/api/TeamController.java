package com.playgrid.team.api;

import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.PageResponse;
import com.playgrid.social.application.SportPhotos;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.subscription.domain.SubscriptionPlan;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import com.playgrid.team.domain.TeamInvitation;
import com.playgrid.team.domain.TeamMembership;
import com.playgrid.team.persistence.TeamInvitationRepository;
import com.playgrid.team.persistence.TeamMembershipRepository;
import com.playgrid.team.persistence.TeamRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/teams")
public class TeamController {
    private final TeamService teamService;
    private final TeamRepository teamRepo;
    private final TeamMembershipRepository memberRepo;
    private final TeamInvitationRepository inviteRepo;
    private final SubscriptionService subService;
    private final SportPhotos photos;
    private final JdbcTemplate jdbc;

    public TeamController(TeamService teamService, TeamRepository teamRepo, TeamMembershipRepository memberRepo,
                          TeamInvitationRepository inviteRepo, SubscriptionService subService, SportPhotos photos, JdbcTemplate jdbc) {
        this.teamService = teamService;
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.inviteRepo = inviteRepo;
        this.subService = subService;
        this.photos = photos;
        this.jdbc = jdbc;
    }

    @GetMapping
    public PageResponse<TeamSummaryDto> list(
            @RequestParam(required = false) UUID districtId,
            @RequestParam(required = false) UUID sportFormatId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int limit = Math.max(1, Math.min(size, 50));
        int offset = Math.max(page,0);
        String where = " WHERE t.status='ACTIVE' AND (? IS NULL OR t.district_id=?) AND (? IS NULL OR t.sport_format_id=?)";
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM teams t" + where, Long.class,
                districtId,districtId,sportFormatId,sportFormatId);
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        var items = jdbc.query(SUMMARY + where + " ORDER BY t.name,t.id LIMIT ? OFFSET ?",this::summary,
                viewer,viewer,districtId,districtId,sportFormatId,sportFormatId,limit,(long)offset*limit);
        return new PageResponse<>(items,offset,limit,total,(int)((total+limit-1)/limit));
    }

    private static final String SUMMARY = """
            SELECT t.*,f.sport_id AS sport_id,sp.code AS sport_code,sp.name AS sport_name,
              s.played_games,s.wins,s.draws,s.losses,s.admin_losses,s.win_rate_pct,
              (SELECT COUNT(*) FROM team_memberships tm WHERE tm.team_id=t.id AND tm.status='ACTIVE' AND tm.is_permanent) AS roster_count,
              EXISTS(SELECT 1 FROM team_memberships tm WHERE tm.team_id=t.id AND tm.user_id=? AND tm.status='ACTIVE'
                     AND tm.is_permanent AND tm.role IN ('ADMIN','CO_ADMIN','CAPTAIN')) AS can_manage,
              (SELECT tm.role FROM team_memberships tm WHERE tm.team_id=t.id AND tm.user_id=? AND tm.status='ACTIVE' LIMIT 1) AS my_role
            FROM teams t
            JOIN sport_formats f ON f.id=t.sport_format_id
            JOIN sports sp ON sp.id=f.sport_id
            LEFT JOIN verified_team_stats s ON s.team_id=t.id
            """;

    private TeamSummaryDto summary(java.sql.ResultSet r,int index) throws java.sql.SQLException {
        UUID adminId = SqlUuid.get(r,"captain_user_id");
        return new TeamSummaryDto(SqlUuid.get(r,"id"),r.getString("public_team_id"),r.getString("name"),
            SqlUuid.get(r,"sport_format_id"),SqlUuid.get(r,"sport_id"),r.getString("sport_code"),r.getString("sport_name"),
            SqlUuid.get(r,"district_id"),SqlUuid.get(r,"club_id"),adminId,adminId,
            r.getString("logo_url"),r.getString("cover_url"),r.getString("bio"),r.getString("tagline"),
            r.getString("home_ground"),r.getString("jersey_color"),r.getString("visibility"),r.getInt("reliability_score"),
            r.getBoolean("recruitment_open"),r.getInt("elo_rating"),r.getString("status"),r.getInt("roster_count"),
            new TeamStatsDto(r.getInt("played_games"),r.getInt("wins"),r.getInt("draws"),r.getInt("losses"),
                    r.getInt("admin_losses"),r.getDouble("win_rate_pct")),r.getBoolean("can_manage"),r.getString("my_role"));
    }

    @GetMapping("/mine")
    public List<TeamSummaryDto> myTeams() {
        var me = CurrentUser.require().userId();
        return jdbc.query(SUMMARY + " JOIN team_memberships m ON m.team_id=t.id WHERE m.user_id=? AND m.status='ACTIVE' ORDER BY t.name",
                this::summary,me,me,me);
    }

    @GetMapping("/{teamId}")
    public TeamDetailDto get(@PathVariable UUID teamId) {
        Team t = teamService.requireTeam(teamId);
        var members = jdbc.query("""
                SELECT m.*,u.display_name,u.public_player_id,pp.avatar_url,COALESCE(pp.is_beta_bot,FALSE) AS is_beta_bot FROM team_memberships m
                JOIN users u ON u.id=m.user_id
                LEFT JOIN player_profiles pp ON pp.user_id=m.user_id
                WHERE m.team_id=? ORDER BY FIELD(m.role,'ADMIN','CO_ADMIN','CAPTAIN','MEMBER','GUEST'), m.joined_at
                """, (r,i) -> new MemberDto(SqlUuid.get(r,"id"),SqlUuid.get(r,"user_id"),r.getString("public_player_id"),
                r.getString("display_name"),r.getString("avatar_url"),r.getString("role"),r.getBoolean("is_permanent"),r.getString("status"),
                r.getTimestamp("joined_at").toInstant().toString(), r.getBoolean("is_beta_bot")),teamId);
        var active = members.stream().filter(m -> "ACTIVE".equals(m.status())).toList();
        var history = members.stream().filter(m -> !"ACTIVE".equals(m.status())).toList();
        SubscriptionPlan plan = t.getClubId() != null
                ? subService.getEffectivePlan("CLUB", t.getClubId())
                : subService.getEffectivePlan("TEAM", t.getId());
        long capCount = t.getClubId() != null
                ? memberRepo.countDistinctActivePermanentByClub(t.getClubId())
                : memberRepo.countActivePermanentByTeam(t.getId());
        return new TeamDetailDto(toSummary(t), active, history, plan.getCode(), plan.getRosterCapacity(), (int) capCount);
    }

    @PostMapping
    public ResponseEntity<TeamSummaryDto> create(@Valid @RequestBody CreateTeamRequest req) {
        var me = CurrentUser.require();
        Team t = teamService.createTeam(me.userId(), req.name(), req.sportFormatId(), req.districtId(), req.clubId(), req.bio());
        return ResponseEntity.status(HttpStatus.CREATED).body(toSummary(t));
    }

    @PutMapping("/{teamId}")
    @Transactional
    public TeamSummaryDto update(@PathVariable UUID teamId, @RequestBody UpdateTeamRequest req) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        if (req.tagline() != null && req.tagline().length() > 140) {
            throw ApiException.badRequest("TAGLINE_TOO_LONG", "Tagline must be 140 characters or fewer.");
        }
        if (req.homeGround() != null && req.homeGround().length() > 140) {
            throw ApiException.badRequest("HOME_GROUND_TOO_LONG", "Home ground must be 140 characters or fewer.");
        }
        if (req.jerseyColor() != null && req.jerseyColor().length() > 40) {
            throw ApiException.badRequest("JERSEY_COLOR_TOO_LONG", "Jersey color must be 40 characters or fewer.");
        }
        var now = java.time.Instant.now();
        t.updateDetails(req.name(), req.bio(), req.tagline(), req.homeGround(), req.jerseyColor(), req.recruitmentOpen(), now);
        teamRepo.save(t);
        if (req.name() != null && !req.name().isBlank()) {
            String chatTitle = (t.getName().length() > 125 ? t.getName().substring(0, 125) : t.getName()) + " Squad Chat";
            jdbc.update("UPDATE conversations SET title=? WHERE kind='TEAM_GROUP' AND team_a_id=? AND title LIKE '% Squad Chat'",
                    chatTitle, teamId);
        }
        return toSummary(t);
    }

    @GetMapping(value = "/{teamId}/photo", produces = "image/jpeg")
    public ResponseEntity<byte[]> getPhoto(@PathVariable UUID teamId) {
        var rows = jdbc.queryForList("SELECT avatar_jpeg FROM teams WHERE id=? AND avatar_jpeg IS NOT NULL", byte[].class, teamId);
        if (rows.isEmpty()) throw ApiException.notFound("PHOTO_UNAVAILABLE", "Team photo not set");
        return ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(24)).cachePublic())
                .body(rows.get(0));
    }

    @PutMapping("/{teamId}/photo")
    @Transactional
    public TeamSummaryDto uploadPhoto(@PathVariable UUID teamId, @Valid @RequestBody PhotoUploadRequest req) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        byte[] clean = photos.sanitise(req.photo());
        var now = java.time.Instant.now();
        String url = "/api/v1/teams/" + teamId + "/photo?v=" + now.toEpochMilli();
        jdbc.update("UPDATE teams SET avatar_jpeg=?, logo_url=?, updated_at=? WHERE id=?",
                clean, url, java.sql.Timestamp.from(now), teamId);
        t.setLogoUrl(url, now);
        return toSummary(t);
    }

    @DeleteMapping("/{teamId}/photo")
    @Transactional
    public TeamSummaryDto deletePhoto(@PathVariable UUID teamId) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        var now = java.time.Instant.now();
        jdbc.update("UPDATE teams SET avatar_jpeg=NULL, logo_url=NULL, updated_at=? WHERE id=?",
                java.sql.Timestamp.from(now), teamId);
        t.setLogoUrl(null, now);
        return toSummary(t);
    }

    @GetMapping(value = "/{teamId}/cover", produces = "image/jpeg")
    public ResponseEntity<byte[]> getCover(@PathVariable UUID teamId) {
        var rows = jdbc.queryForList("SELECT cover_jpeg FROM teams WHERE id=? AND cover_jpeg IS NOT NULL", byte[].class, teamId);
        if (rows.isEmpty()) throw ApiException.notFound("COVER_UNAVAILABLE", "Team cover not set");
        return ResponseEntity.ok()
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(24)).cachePublic())
                .body(rows.get(0));
    }

    @PutMapping("/{teamId}/cover")
    @Transactional
    public TeamSummaryDto uploadCover(@PathVariable UUID teamId, @Valid @RequestBody PhotoUploadRequest req) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        byte[] clean = photos.sanitise(req.photo());
        var now = java.time.Instant.now();
        String url = "/api/v1/teams/" + teamId + "/cover?v=" + now.toEpochMilli();
        jdbc.update("UPDATE teams SET cover_jpeg=?, cover_url=?, updated_at=? WHERE id=?",
                clean, url, java.sql.Timestamp.from(now), teamId);
        t.setCoverUrl(url, now);
        return toSummary(t);
    }

    @DeleteMapping("/{teamId}/cover")
    @Transactional
    public TeamSummaryDto deleteCover(@PathVariable UUID teamId) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        var now = java.time.Instant.now();
        jdbc.update("UPDATE teams SET cover_jpeg=NULL, cover_url=NULL, updated_at=? WHERE id=?",
                java.sql.Timestamp.from(now), teamId);
        t.setCoverUrl(null, now);
        return toSummary(t);
    }

    @GetMapping("/{teamId}/invitations")
    public List<InvitationDto> listInvitations(@PathVariable UUID teamId) {
        var me = CurrentUser.require();
        Team t = teamService.requireTeam(teamId);
        teamService.requireOfficialRepresentative(t, me.userId());
        return inviteRepo.findByTeamIdOrderByCreatedAtDesc(teamId).stream().map(InvitationDto::from).toList();
    }

    @GetMapping("/invitations/mine")
    public List<InvitationDto> myInvitations() {
        var me = CurrentUser.require();
        return inviteRepo.findByUserIdAndStatusOrderByCreatedAtDesc(me.userId(), "PENDING").stream()
                .map(InvitationDto::from).toList();
    }

    @PostMapping("/{teamId}/invitations")
    public ResponseEntity<InvitationDto> invite(@PathVariable UUID teamId, @Valid @RequestBody InviteRequest req) {
        var me = CurrentUser.require();
        TeamInvitation inv = teamService.invitePlayer(me.userId(), teamId, req.userId(), req.proposedRole(), req.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(InvitationDto.from(inv));
    }

    @PostMapping("/{teamId}/applications")
    public ResponseEntity<InvitationDto> apply(@PathVariable UUID teamId, @RequestBody(required = false) ApplyRequest req) {
        var me = CurrentUser.require();
        TeamInvitation inv = teamService.applyToTeam(me.userId(), teamId, req != null ? req.message() : null);
        return ResponseEntity.status(HttpStatus.CREATED).body(InvitationDto.from(inv));
    }

    @PostMapping("/invitations/{invitationId}/respond")
    public Map<String, Object> respond(@PathVariable UUID invitationId, @Valid @RequestBody RespondRequest req) {
        var me = CurrentUser.require();
        TeamMembership m = teamService.respondToInvitation(me.userId(), invitationId, req.accept());
        return Map.of("accepted", req.accept(), "membershipId", m != null ? m.getId().toString() : "");
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    public Map<String, String> removeMember(@PathVariable UUID teamId, @PathVariable UUID userId) {
        var me = CurrentUser.require();
        teamService.removeOrLeaveMember(me.userId(), teamId, userId);
        return Map.of("status", "removed");
    }

    @PostMapping("/{teamId}/transfer-captain")
    public TeamSummaryDto transferCaptain(@PathVariable UUID teamId, @Valid @RequestBody TransferCaptainRequest req) {
        var me = CurrentUser.require();
        return toSummary(teamService.transferCaptain(me.userId(), teamId, req.newCaptainUserId()));
    }

    @PostMapping("/{teamId}/co-captain")
    public MemberDto setCoCaptain(@PathVariable UUID teamId, @Valid @RequestBody CoCaptainRequest req) {
        var me = CurrentUser.require();
        return toMemberDto(teamService.setCoCaptain(me.userId(), teamId, req.userId(), req.promote()));
    }

    @PostMapping("/{teamId}/roles")
    public MemberDto setRole(@PathVariable UUID teamId, @Valid @RequestBody SetRoleRequest req) {
        var me = CurrentUser.require();
        return toMemberDto(teamService.setTeamRole(me.userId(), teamId, req.userId(), req.role()));
    }

    private TeamSummaryDto toSummary(Team t) {
        long activeCount = memberRepo.countActivePermanentByTeam(t.getId());
        var statsRows = jdbc.query(
                "SELECT played_games, wins, draws, losses, admin_losses, win_rate_pct FROM verified_team_stats WHERE team_id = ?",
                (rs, i) -> new TeamStatsDto(rs.getInt("played_games"), rs.getInt("wins"), rs.getInt("draws"),
                        rs.getInt("losses"), rs.getInt("admin_losses"), rs.getDouble("win_rate_pct")),
                t.getId()
        );
        TeamStatsDto stats = statsRows.isEmpty() ? new TeamStatsDto(0, 0, 0, 0, 0, 0.0) : statsRows.get(0);
        var sportMeta = jdbc.query(
                "SELECT f.sport_id, sp.code, sp.name FROM sport_formats f JOIN sports sp ON sp.id=f.sport_id WHERE f.id=?",
                (rs, i) -> new Object[]{SqlUuid.get(rs, "sport_id"), rs.getString("code"), rs.getString("name")},
                t.getSportFormatId()
        );
        UUID sportId = sportMeta.isEmpty() ? null : (UUID) sportMeta.get(0)[0];
        String sportCode = sportMeta.isEmpty() ? null : (String) sportMeta.get(0)[1];
        String sportName = sportMeta.isEmpty() ? null : (String) sportMeta.get(0)[2];
        var viewerOpt = CurrentUser.getOptional();
        String myRole = viewerOpt.flatMap(u -> jdbc.query(
                "SELECT role FROM team_memberships WHERE team_id=? AND user_id=? AND status='ACTIVE' LIMIT 1",
                (rs, i) -> rs.getString("role"), t.getId(), u.userId()
        ).stream().findFirst()).orElse(null);
        return new TeamSummaryDto(t.getId(), t.getPublicTeamId(), t.getName(), t.getSportFormatId(), sportId, sportCode, sportName,
                t.getDistrictId(), t.getClubId(), t.getCaptainUserId(), t.getCaptainUserId(), t.getLogoUrl(), t.getCoverUrl(), t.getBio(),
                t.getTagline(), t.getHomeGround(), t.getJerseyColor(), t.getVisibility(), t.getReliabilityScore(),
                t.isRecruitmentOpen(), t.getEloRating(),
                t.getStatus(), (int) activeCount, stats,
                viewerOpt.map(u -> teamService.isOfficialRepresentative(t.getId(), u.userId())).orElse(false),
                myRole);
    }

    private MemberDto toMemberDto(TeamMembership m) {
        var rows = jdbc.query("SELECT u.display_name, u.public_player_id, pp.avatar_url, COALESCE(pp.is_beta_bot,FALSE) FROM users u LEFT JOIN player_profiles pp ON pp.user_id=u.id WHERE u.id = ?",
                (r, i) -> new Object[]{r.getString(1), r.getString(2), r.getString(3), r.getBoolean(4)}, m.getUserId());
        String displayName = rows.isEmpty() ? "Unknown" : (String) rows.get(0)[0];
        String publicId = rows.isEmpty() ? "" : (String) rows.get(0)[1];
        String avatarUrl = rows.isEmpty() ? null : (String) rows.get(0)[2];
        boolean isBot = !rows.isEmpty() && Boolean.TRUE.equals(rows.get(0)[3]);
        return new MemberDto(m.getId(), m.getUserId(), publicId, displayName, avatarUrl, m.getRole(), m.isPermanent(), m.getStatus(), m.getJoinedAt().toString(), isBot);
    }

    public record TeamStatsDto(int playedGames, int wins, int draws, int losses, int adminLosses, double winRatePct) {}
    public record TeamSummaryDto(UUID id, String publicTeamId, String name, UUID sportFormatId, UUID sportId,
                                 String sportCode, String sportName, UUID districtId,
                                 UUID clubId, UUID captainUserId, UUID adminUserId, String logoUrl, String coverUrl, String bio,
                                 String tagline, String homeGround, String jerseyColor, String visibility, int reliabilityScore,
                                 boolean recruitmentOpen, int eloRating,
                                 String status, int permanentMemberCount, TeamStatsDto stats, boolean canManage, String myRole) {}
    public record MemberDto(UUID id, UUID userId, String publicPlayerId, String displayName, String avatarUrl, String role, boolean permanent, String status, String joinedAt, boolean isBetaBot) {}
    public record TeamDetailDto(TeamSummaryDto team, List<MemberDto> activeMembers, List<MemberDto> historicalMembers,
                                String planCode, int rosterCapacity, int rosterUsed) {}
    public record InvitationDto(UUID id, UUID teamId, UUID userId, String kind, String proposedRole, String message, String status, String expiresAt) {
        static InvitationDto from(TeamInvitation i) {
            return new InvitationDto(i.getId(), i.getTeamId(), i.getUserId(), i.getKind(), i.getProposedRole(),
                    i.getMessage(), i.getStatus(), i.getExpiresAt().toString());
        }
    }
    public record CreateTeamRequest(@NotBlank String name, @NotNull UUID sportFormatId, @NotNull UUID districtId, UUID clubId, String bio) {}
    public record UpdateTeamRequest(String name, String bio, String tagline, String homeGround, String jerseyColor, Boolean recruitmentOpen) {}
    public record PhotoUploadRequest(@NotBlank @jakarta.validation.constraints.Size(max = 699052) String photo) {}
    public record InviteRequest(@NotNull UUID userId, String proposedRole, String message) {}
    public record ApplyRequest(String message) {}
    public record RespondRequest(boolean accept) {}
    public record TransferCaptainRequest(@NotNull UUID newCaptainUserId) {}
    public record CoCaptainRequest(@NotNull UUID userId, boolean promote) {}
    public record SetRoleRequest(@NotNull UUID userId, @NotBlank String role) {}
}
