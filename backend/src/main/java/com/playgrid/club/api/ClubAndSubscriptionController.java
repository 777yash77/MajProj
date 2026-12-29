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

    @GetMapping("/clubs/{clubId}/details")
    public Map<String, Object> clubDetails(@PathVariable UUID clubId) {
        UUID viewer = CurrentUser.getOptional().map(p -> p.userId()).orElse(null);
        Club c = clubRepo.findById(clubId).orElseThrow(() -> ApiException.notFound("CLUB_NOT_FOUND", "Club not found"));
        boolean isClubAdmin = viewer != null && (c.getOwnerUserId().equals(viewer) || teamService.isClubAdmin(clubId, viewer));
        var meta = jdbc.queryForMap("SELECT tagline, home_ground, logo_url, cover_url FROM clubs WHERE id=?", clubId);
        var teams = jdbc.query("""
                SELECT t.id, t.public_team_id, t.name, t.elo_rating, t.logo_url, sf.name AS sport_name,
                       (SELECT COUNT(*) FROM team_memberships m WHERE m.team_id=t.id AND m.status='ACTIVE' AND m.is_permanent) AS member_count
                FROM teams t JOIN sport_formats sf ON sf.id=t.sport_format_id
                WHERE t.club_id=? AND t.status='ACTIVE' ORDER BY t.name
                """, (r, i) -> Map.<String, Object>of(
                    "id", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "publicTeamId", r.getString("public_team_id"),
                    "name", r.getString("name"),
                    "sportName", r.getString("sport_name"),
                    "eloRating", r.getInt("elo_rating"),
                    "logoUrl", java.util.Objects.toString(r.getString("logo_url"), ""),
                    "memberCount", r.getInt("member_count")), clubId);
        var members = jdbc.query("""
                SELECT DISTINCT u.id, u.display_name, u.public_player_id, pp.avatar_url
                FROM team_memberships m JOIN teams t ON t.id=m.team_id JOIN users u ON u.id=m.user_id
                LEFT JOIN player_profiles pp ON pp.user_id=u.id
                WHERE t.club_id=? AND m.status='ACTIVE' AND m.is_permanent=TRUE ORDER BY u.display_name
                """, (r, i) -> Map.<String, Object>of(
                    "userId", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "displayName", r.getString("display_name"),
                    "publicPlayerId", r.getString("public_player_id"),
                    "avatarUrl", java.util.Objects.toString(r.getString("avatar_url"), "")), clubId);
        var announcements = jdbc.query("""
                SELECT a.id, a.title, a.body, u.display_name AS author_name, a.created_at
                FROM club_announcements a JOIN users u ON u.id=a.author_user_id
                WHERE a.club_id=? ORDER BY a.created_at DESC LIMIT 20
                """, (r, i) -> Map.<String, Object>of(
                    "id", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "title", r.getString("title"),
                    "body", r.getString("body"),
                    "authorName", r.getString("author_name"),
                    "createdAt", r.getTimestamp("created_at").toInstant().toString()), clubId);
        var matches = jdbc.query("""
                SELECT f.id, f.fixture_ref, ht.name AS home_name, at.name AS away_name, f.home_score, f.away_score, f.status, f.start_at
                FROM fixtures f JOIN teams ht ON ht.id=f.home_team_id JOIN teams at ON at.id=f.away_team_id
                WHERE ht.club_id=? OR at.club_id=? ORDER BY f.start_at DESC LIMIT 20
                """, (r, i) -> Map.<String, Object>of(
                    "id", com.playgrid.shared.db.SqlUuid.get(r, "id"),
                    "fixtureRef", r.getString("fixture_ref"),
                    "homeTeamName", r.getString("home_name"),
                    "awayTeamName", r.getString("away_name"),
                    "homeScore", r.getInt("home_score"),
                    "awayScore", r.getInt("away_score"),
                    "status", r.getString("status"),
                    "startAt", r.getTimestamp("start_at").toInstant().toString()), clubId, clubId);
        return Map.<String, Object>ofEntries(
                Map.entry("club", toClubDto(c)),
                Map.entry("tagline", java.util.Objects.toString(meta.get("tagline"), "")),
                Map.entry("homeGround", java.util.Objects.toString(meta.get("home_ground"), "")),
                Map.entry("logoUrl", java.util.Objects.toString(meta.get("logo_url"), "")),
                Map.entry("coverUrl", java.util.Objects.toString(meta.get("cover_url"), "")),
                Map.entry("teams", teams),
                Map.entry("members", members),
                Map.entry("announcements", announcements),
                Map.entry("matches", matches),
                Map.entry("canManage", isClubAdmin),
                Map.entry("capPolicy", "Club roster cap counts distinct active permanent players across all child teams. One player in two child teams counts once."));
    }

    @org.springframework.web.bind.annotation.PutMapping("/clubs/{clubId}")
    @Transactional
    public Map<String, Object> updateClub(@PathVariable UUID clubId, @RequestBody UpdateClubRequest req) {
        var me = CurrentUser.require();
        Club c = clubRepo.findById(clubId).orElseThrow(() -> ApiException.notFound("CLUB_NOT_FOUND", "Club not found"));
        if (!c.getOwnerUserId().equals(me.userId()) && !teamService.isClubAdmin(clubId, me.userId())) {
            throw ApiException.forbidden("CLUB_ADMIN_REQUIRED", "Only club admins can update club branding.");
        }
        jdbc.update("UPDATE clubs SET description=COALESCE(?, description), tagline=COALESCE(?, tagline), home_ground=COALESCE(?, home_ground), updated_at=? WHERE id=?",
                req.description(), req.tagline(), req.homeGround(), java.sql.Timestamp.from(clock.instant()), clubId);
        return clubDetails(clubId);
    }

    @PostMapping("/clubs/{clubId}/announcements")
    @Transactional
    public ResponseEntity<Map<String, Object>> postAnnouncement(@PathVariable UUID clubId, @Valid @RequestBody AnnouncementRequest req) {
        var me = CurrentUser.require();
        Club c = clubRepo.findById(clubId).orElseThrow(() -> ApiException.notFound("CLUB_NOT_FOUND", "Club not found"));
        if (!c.getOwnerUserId().equals(me.userId()) && !teamService.isClubAdmin(clubId, me.userId())) {
            throw ApiException.forbidden("CLUB_ADMIN_REQUIRED", "Only club admins can post club announcements.");
        }
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO club_announcements (id, club_id, author_user_id, title, body, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                id, clubId, me.userId(), req.title().trim(), req.body().trim(), java.sql.Timestamp.from(clock.instant()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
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
    public record UpdateClubRequest(String description, String tagline, String homeGround) {}
    public record AnnouncementRequest(@NotBlank String title, @NotBlank String body) {}
    public record ClubDto(UUID id, String publicClubId, String name, UUID districtId, String description, UUID ownerUserId,
                          int childTeamCap, String planCode, int aggregateRosterCapacity, int distinctActivePlayers, List<UUID> teamIds) {}
}
