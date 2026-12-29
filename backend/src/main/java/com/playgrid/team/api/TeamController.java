package com.playgrid.team.api;

import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.util.PageResponse;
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
    private final JdbcTemplate jdbc;

    public TeamController(TeamService teamService, TeamRepository teamRepo, TeamMembershipRepository memberRepo,
                          TeamInvitationRepository inviteRepo, SubscriptionService subService, JdbcTemplate jdbc) {
        this.teamService = teamService;
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.inviteRepo = inviteRepo;
        this.subService = subService;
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
                viewer,districtId,districtId,sportFormatId,sportFormatId,limit,(long)offset*limit);
        return new PageResponse<>(items,offset,limit,total,(int)((total+limit-1)/limit));
    }

    private static final String SUMMARY = """
            SELECT t.*,s.played_games,s.wins,s.draws,s.losses,s.admin_losses,s.win_rate_pct,
              (SELECT COUNT(*) FROM team_memberships tm WHERE tm.team_id=t.id AND tm.status='ACTIVE' AND tm.is_permanent) AS roster_count,
              EXISTS(SELECT 1 FROM team_memberships tm WHERE tm.team_id=t.id AND tm.user_id=? AND tm.status='ACTIVE'
                     AND tm.is_permanent AND tm.role IN ('CAPTAIN','CO_CAPTAIN')) AS can_manage
            FROM teams t LEFT JOIN verified_team_stats s ON s.team_id=t.id
            """;

    private TeamSummaryDto summary(java.sql.ResultSet r,int index) throws java.sql.SQLException {
        return new TeamSummaryDto(SqlUuid.get(r,"id"),r.getString("public_team_id"),r.getString("name"),
            SqlUuid.get(r,"sport_format_id"),SqlUuid.get(r,"district_id"),SqlUuid.get(r,"club_id"),SqlUuid.get(r,"captain_user_id"),
            r.getString("bio"),r.getBoolean("recruitment_open"),r.getInt("elo_rating"),r.getString("status"),r.getInt("roster_count"),
            new TeamStatsDto(r.getInt("played_games"),r.getInt("wins"),r.getInt("draws"),r.getInt("losses"),
                    r.getInt("admin_losses"),r.getDouble("win_rate_pct")),r.getBoolean("can_manage"));
    }

    @GetMapping("/mine")
    public List<TeamSummaryDto> myTeams() {
        var me = CurrentUser.require().userId();
        return jdbc.query(SUMMARY + " JOIN team_memberships m ON m.team_id=t.id WHERE m.user_id=? AND m.status='ACTIVE' ORDER BY t.name",
                this::summary,me,me);
    }

    @GetMapping("/{teamId}")
    public TeamDetailDto get(@PathVariable UUID teamId) {
        Team t = teamService.requireTeam(teamId);
        var members = jdbc.query("""
                SELECT m.*,u.display_name,u.public_player_id FROM team_memberships m JOIN users u ON u.id=m.user_id
                WHERE m.team_id=? ORDER BY m.joined_at
                """, (r,i) -> new MemberDto(SqlUuid.get(r,"id"),SqlUuid.get(r,"user_id"),r.getString("public_player_id"),
                r.getString("display_name"),r.getString("role"),r.getBoolean("is_permanent"),r.getString("status"),
                r.getTimestamp("joined_at").toInstant().toString()),teamId);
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
        t.updateDetails(req.name(), req.bio(), req.recruitmentOpen(), java.time.Instant.now());
        teamRepo.save(t);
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

    private TeamSummaryDto toSummary(Team t) {
        long activeCount = memberRepo.countActivePermanentByTeam(t.getId());
        var statsRows = jdbc.query(
                "SELECT played_games, wins, draws, losses, admin_losses, win_rate_pct FROM verified_team_stats WHERE team_id = ?",
                (rs, i) -> new TeamStatsDto(rs.getInt("played_games"), rs.getInt("wins"), rs.getInt("draws"),
                        rs.getInt("losses"), rs.getInt("admin_losses"), rs.getDouble("win_rate_pct")),
                t.getId()
        );
        TeamStatsDto stats = statsRows.isEmpty() ? new TeamStatsDto(0, 0, 0, 0, 0, 0.0) : statsRows.get(0);
        return new TeamSummaryDto(t.getId(), t.getPublicTeamId(), t.getName(), t.getSportFormatId(), t.getDistrictId(),
                t.getClubId(), t.getCaptainUserId(), t.getBio(), t.isRecruitmentOpen(), t.getEloRating(),
                t.getStatus(), (int) activeCount, stats, CurrentUser.getOptional().map(u -> teamService.isOfficialRepresentative(t.getId(),u.userId())).orElse(false));
    }

    private MemberDto toMemberDto(TeamMembership m) {
        String displayName = jdbc.queryForList("SELECT display_name FROM users WHERE id = ?", String.class, m.getUserId())
                .stream().findFirst().orElse("Unknown");
        String publicId = jdbc.queryForList("SELECT public_player_id FROM users WHERE id = ?", String.class, m.getUserId())
                .stream().findFirst().orElse("");
        return new MemberDto(m.getId(), m.getUserId(), publicId, displayName, m.getRole(), m.isPermanent(), m.getStatus(), m.getJoinedAt().toString());
    }

    public record TeamStatsDto(int playedGames, int wins, int draws, int losses, int adminLosses, double winRatePct) {}
    public record TeamSummaryDto(UUID id, String publicTeamId, String name, UUID sportFormatId, UUID districtId,
                                 UUID clubId, UUID captainUserId, String bio, boolean recruitmentOpen, int eloRating,
                                 String status, int permanentMemberCount, TeamStatsDto stats, boolean canManage) {}
    public record MemberDto(UUID id, UUID userId, String publicPlayerId, String displayName, String role, boolean permanent, String status, String joinedAt) {}
    public record TeamDetailDto(TeamSummaryDto team, List<MemberDto> activeMembers, List<MemberDto> historicalMembers,
                                String planCode, int rosterCapacity, int rosterUsed) {}
    public record InvitationDto(UUID id, UUID teamId, UUID userId, String kind, String proposedRole, String message, String status, String expiresAt) {
        static InvitationDto from(TeamInvitation i) {
            return new InvitationDto(i.getId(), i.getTeamId(), i.getUserId(), i.getKind(), i.getProposedRole(),
                    i.getMessage(), i.getStatus(), i.getExpiresAt().toString());
        }
    }
    public record CreateTeamRequest(@NotBlank String name, @NotNull UUID sportFormatId, @NotNull UUID districtId, UUID clubId, String bio) {}
    public record UpdateTeamRequest(String name, String bio, Boolean recruitmentOpen) {}
    public record InviteRequest(@NotNull UUID userId, String proposedRole, String message) {}
    public record ApplyRequest(String message) {}
    public record RespondRequest(boolean accept) {}
    public record TransferCaptainRequest(@NotNull UUID newCaptainUserId) {}
    public record CoCaptainRequest(@NotNull UUID userId, boolean promote) {}
}
