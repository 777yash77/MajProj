package com.playgrid.club.api;

import com.playgrid.club.domain.Club;
import com.playgrid.club.persistence.ClubRepository;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.subscription.domain.EntitlementHistory;
import com.playgrid.subscription.domain.Subscription;
import com.playgrid.subscription.domain.SubscriptionPlan;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import com.playgrid.team.persistence.TeamMembershipRepository;
import com.playgrid.team.persistence.TeamRepository;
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
@RequestMapping("/api/v1")
public class ClubAndSubscriptionController {
    private final ClubRepository clubRepo;
    private final TeamRepository teamRepo;
    private final TeamMembershipRepository memberRepo;
    private final TeamService teamService;
    private final SubscriptionService subService;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public ClubAndSubscriptionController(ClubRepository clubRepo, TeamRepository teamRepo,
                                         TeamMembershipRepository memberRepo, TeamService teamService,
                                         SubscriptionService subService, JdbcTemplate jdbc,
                                         AuditService audit, Clock clock) {
        this.clubRepo = clubRepo;
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.teamService = teamService;
        this.subService = subService;
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping("/subscriptions/plans")
    public List<PlanDto> listPlans() {
        return subService.listPlans().stream()
                .map(p -> new PlanDto(p.getId(), p.getCode(), p.getName(), p.getMonthlyPricePaise(),
                        p.getRosterCapacity(), p.isClubPlan(), p.getFeaturesJson()))
                .toList();
    }

    @GetMapping("/subscriptions/teams/{teamId}")
    public EntitlementDto teamEntitlement(@PathVariable UUID teamId) {
        SubscriptionPlan plan = subService.getEffectivePlan("TEAM", teamId);
        int used = (int) memberRepo.countActivePermanentByTeam(teamId);
        List<HistoryDto> hist = subService.history("TEAM", teamId).stream().map(HistoryDto::from).toList();
        return new EntitlementDto("TEAM", teamId, plan.getCode(), plan.getRosterCapacity(), used, "TEST_DEMO", hist);
    }

    @PostMapping("/subscriptions/teams/{teamId}/change")
    public EntitlementDto changeTeamPlan(@PathVariable UUID teamId, @Valid @RequestBody ChangePlanRequest req) {
        var me = CurrentUser.require();
        Team team = teamService.requireTeam(teamId);
        teamService.requireCaptain(team, me.userId());
        if (team.getClubId() != null) {
            throw ApiException.conflict("TEAM_IN_CLUB", "Team belongs to a Club organisation; manage entitlement at the Club level");
        }
        Subscription sub = subService.changePlan("TEAM", teamId, req.planCode(), me.userId(), req.note());
        SubscriptionPlan plan = subService.getEffectivePlan("TEAM", teamId);
        int used = (int) memberRepo.countActivePermanentByTeam(teamId);
        List<HistoryDto> hist = subService.history("TEAM", teamId).stream().map(HistoryDto::from).toList();
        return new EntitlementDto("TEAM", teamId, plan.getCode(), plan.getRosterCapacity(), used, sub.getMode(), hist);
    }

    @PostMapping("/clubs")
    @Transactional
    public ResponseEntity<ClubDto> createClub(@Valid @RequestBody CreateClubRequest req) {
        var me = CurrentUser.require();
        Instant now = clock.instant();
        Club club = clubRepo.saveAndFlush(new Club(UUID.randomUUID(), HashUtils.shortCode("PG-C"), req.name().trim(),
                req.districtId(), req.description(), me.userId(), req.childTeamCap() != null ? req.childTeamCap() : 12, now));
        jdbc.update("INSERT INTO club_admins (id, club_id, user_id, granted_by, created_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), club.getId(), me.userId(), me.userId(), java.sql.Timestamp.from(now));
        subService.assignClubPlan(club.getId(), me.userId());
        audit.record(me.userId(), "CLUB_CREATED", "CLUB", club.getId(), Map.of("name", club.getName(), "plan", "CLUB"));
        return ResponseEntity.status(HttpStatus.CREATED).body(toClubDto(club));
    }

    @GetMapping("/clubs")
    public List<ClubDto> listClubs() {
        return clubRepo.findAll().stream().map(this::toClubDto).toList();
    }

    @GetMapping("/clubs/{clubId}")
    public ClubDto getClub(@PathVariable UUID clubId) {
        Club c = clubRepo.findById(clubId).orElseThrow(() -> ApiException.notFound("CLUB_NOT_FOUND", "Club not found"));
        return toClubDto(c);
    }

    private ClubDto toClubDto(Club c) {
        SubscriptionPlan plan = subService.getEffectivePlan("CLUB", c.getId());
        int distinctPlayers = (int) memberRepo.countDistinctActivePermanentByClub(c.getId());
        List<UUID> teamIds = teamRepo.findByClubId(c.getId()).stream().map(Team::getId).toList();
        return new ClubDto(c.getId(), c.getPublicClubId(), c.getName(), c.getDistrictId(), c.getDescription(),
                c.getOwnerUserId(), c.getChildTeamCap(), plan.getCode(), plan.getRosterCapacity(),
                distinctPlayers, teamIds);
    }

    public record PlanDto(UUID id, String code, String name, long monthlyPricePaise, int rosterCapacity, boolean clubPlan, String featuresJson) {}
    public record HistoryDto(String fromPlanCode, String toPlanCode, Integer oldCapacity, int newCapacity, String note, String createdAt) {
        static HistoryDto from(EntitlementHistory h) {
            return new HistoryDto(h.getFromPlanCode(), h.getToPlanCode(), h.getOldCapacity(), h.getNewCapacity(), h.getNote(), h.getCreatedAt().toString());
        }
    }
    public record EntitlementDto(String scopeType, UUID scopeId, String planCode, int rosterCapacity, int rosterUsed, String mode, List<HistoryDto> history) {}
    public record ChangePlanRequest(@NotBlank String planCode, String note) {}
    public record CreateClubRequest(@NotBlank String name, @NotNull UUID districtId, String description, Integer childTeamCap) {}
    public record ClubDto(UUID id, String publicClubId, String name, UUID districtId, String description, UUID ownerUserId,
                          int childTeamCap, String planCode, int aggregateRosterCapacity, int distinctActivePlayers, List<UUID> teamIds) {}
}
