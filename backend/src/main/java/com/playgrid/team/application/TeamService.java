package com.playgrid.team.application;

import com.playgrid.club.domain.Club;
import com.playgrid.club.persistence.ClubRepository;
import com.playgrid.identity.application.AuthService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.config.PlayGridProperties;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.subscription.domain.SubscriptionPlan;
import com.playgrid.team.domain.Team;
import com.playgrid.team.domain.TeamInvitation;
import com.playgrid.team.domain.TeamMembership;
import com.playgrid.team.persistence.TeamInvitationRepository;
import com.playgrid.team.persistence.TeamMembershipRepository;
import com.playgrid.team.persistence.TeamRepository;
import com.playgrid.notification.application.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamService {
    public static final int MAX_PERMANENT_TEAMS_PER_PLAYER = 3;

    private final TeamRepository teamRepo;
    private final TeamMembershipRepository memberRepo;
    private final TeamInvitationRepository inviteRepo;
    private final ClubRepository clubRepo;
    private final SportFormatRepository formatRepo;
    private final DistrictRepository districtRepo;
    private final SubscriptionService subscriptionService;
    private final AuthService authService;
    private final AuditService audit;
    private final JdbcTemplate jdbc;
    private final PlayGridProperties properties;
    private final Clock clock;
    private final NotificationService notifications;
    private final com.playgrid.rewards.application.RewardService rewardService;

    public TeamService(TeamRepository teamRepo, TeamMembershipRepository memberRepo,
                       TeamInvitationRepository inviteRepo, ClubRepository clubRepo,
                       SportFormatRepository formatRepo, DistrictRepository districtRepo,
                       SubscriptionService subscriptionService, AuthService authService,
                       AuditService audit, JdbcTemplate jdbc, PlayGridProperties properties, Clock clock,
                       NotificationService notifications, com.playgrid.rewards.application.RewardService rewardService) {
        this.notifications = notifications;
        this.rewardService = rewardService;
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.inviteRepo = inviteRepo;
        this.clubRepo = clubRepo;
        this.formatRepo = formatRepo;
        this.districtRepo = districtRepo;
        this.subscriptionService = subscriptionService;
        this.authService = authService;
        this.audit = audit;
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public Team createTeam(UUID creatorUserId, String name, UUID sportFormatId, UUID districtId, UUID clubId, String bio) {
        var format = formatRepo.findById(sportFormatId).orElseThrow(() -> ApiException.notFound("FORMAT_NOT_FOUND", "Sport not found"));
        if (!format.isTeamBased()) throw ApiException.badRequest("COURT_ONLY", "Use individual or doubles matchmaking for court sports.");
        districtRepo.findById(districtId).orElseThrow(() -> ApiException.notFound("DISTRICT_NOT_FOUND", "District not found"));
        lockUser(creatorUserId);
        ensurePlayerUnderPermanentLimit(creatorUserId);

        if (clubId != null) {
            Club club = clubRepo.findById(clubId).orElseThrow(() -> ApiException.notFound("CLUB_NOT_FOUND", "Club not found"));
            if (!club.getOwnerUserId().equals(creatorUserId) && !isClubAdmin(clubId, creatorUserId)) {
                throw ApiException.forbidden("CLUB_ACCESS_DENIED", "Only club admins can attach teams to this club");
            }
            if (teamRepo.countByClubId(clubId) >= club.getChildTeamCap()) {
                throw ApiException.conflict("CLUB_TEAM_CAP_REACHED", "Club child team cap reached");
            }
            lockClub(clubId);
            ensureClubCapacityForNewPlayer(clubId, creatorUserId);
        }

        Instant now = clock.instant();
        Team team = new Team(UUID.randomUUID(), HashUtils.shortCode("PG-T"), name.trim(), sportFormatId,
                districtId, clubId, creatorUserId, bio, properties.ranking().eloSeed(), now);
        team = teamRepo.saveAndFlush(team);
        memberRepo.saveAndFlush(new TeamMembership(team.getId(), creatorUserId, "ADMIN", true, null, creatorUserId, now));
        if (clubId == null) {
            subscriptionService.assignDefaultTeamPlan(team.getId(), creatorUserId);
        }
        jdbc.update("INSERT IGNORE INTO verified_team_stats (team_id, updated_at) VALUES (?, ?)",
                team.getId(), java.sql.Timestamp.from(now));
        // Automatically provision the team's permanent squad group chat.
        UUID squadChatId = UUID.randomUUID();
        String chatTitle = (team.getName().length() > 125 ? team.getName().substring(0, 125) : team.getName()) + " Squad Chat";
        jdbc.update("""
                INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, wallpaper, created_by_user_id, created_at, updated_at)
                VALUES (?, 'TEAM_GROUP', ?, 'ACCEPTED', ?, ?, 'TURF_DOODLE', ?, ?, ?)
                """, squadChatId, team.getId(), chatTitle, "Official squad chat for " + team.getName(),
                creatorUserId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, 'ADMIN', ?)",
                squadChatId, creatorUserId, java.sql.Timestamp.from(now));
        authService.grantRoleInternal(creatorUserId, "TEAM_CAPTAIN", creatorUserId);
        audit.record(creatorUserId, "TEAM_CREATED", "TEAM", team.getId(), null, team.getId(),
                Map.of("name", team.getName(), "clubId", clubId == null ? "" : clubId.toString()));
        rewardService.tryGrantMilestone(creatorUserId, "FIRST_TEAM", "TEAM:" + team.getId(), "First permanent team membership");
        return team;
    }

    @Transactional
    public TeamInvitation invitePlayer(UUID actorUserId, UUID teamId, UUID targetUserId, String role, String message) {
        Team team = requireTeam(teamId);
        requireOfficialRepresentative(team, actorUserId);
        authService.requireUser(targetUserId);
        String proposedRole = normalizeRole(role);
        Instant now = clock.instant();
        TeamInvitation inv = inviteRepo.save(new TeamInvitation(teamId, targetUserId, "INVITE", proposedRole,
                message, actorUserId, now.plusSeconds(7 * 86400L), now));
        audit.record(actorUserId, "TEAM_INVITE_SENT", "TEAM", teamId, null, teamId,
                Map.of("targetUserId", targetUserId.toString(), "role", proposedRole));
        return inv;
    }

    @Transactional
    public TeamInvitation applyToTeam(UUID applicantUserId, UUID teamId, String message) {
        Team team = teamRepo.findByIdForUpdate(teamId).orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND", "Team not found"));
        if (Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM team_invitations WHERE team_id=? AND user_id=? AND kind='APPLICATION' AND status='PENDING' AND expires_at>?)",
                Boolean.class, teamId, applicantUserId, java.sql.Timestamp.from(clock.instant())))) {
            throw ApiException.conflict("APPLICATION_PENDING", "Your request is already with the captain.");
        }
        if (!team.isRecruitmentOpen()) {
            throw ApiException.conflict("RECRUITMENT_CLOSED", "Team is not currently accepting applications");
        }
        if (memberRepo.findByTeamIdAndUserIdAndStatus(teamId, applicantUserId, "ACTIVE").isPresent()) {
            throw ApiException.conflict("ALREADY_TEAM_MEMBER", "You are already an active member of this team");
        }
        Instant now = clock.instant();
        TeamInvitation application = inviteRepo.saveAndFlush(new TeamInvitation(teamId, applicantUserId, "APPLICATION", "MEMBER",
                message, applicantUserId, now.plusSeconds(7 * 86400L), now));
        notifications.createAndDispatch(team.getCaptainUserId(), "TEAM", "INFO", "New membership request",
                "Review an application for " + team.getName(), "/teams?id=" + teamId, null,
                "TEAM_APPLICATION", application.getId(), false, now, null);
        return application;
    }

    @Transactional
    public TeamMembership respondToInvitation(UUID actorUserId, UUID invitationId, boolean accept) {
        jdbc.queryForList("SELECT id FROM team_invitations WHERE id=? FOR UPDATE", UUID.class, invitationId);
        TeamInvitation inv = inviteRepo.findById(invitationId)
                .orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitation not found"));
        if (!"PENDING".equals(inv.getStatus())) {
            throw ApiException.conflict("INVITATION_NOT_PENDING", "Invitation has already been processed");
        }
        Instant now = clock.instant();
        if (!inv.getExpiresAt().isAfter(now)) {
            inv.respond("EXPIRED", actorUserId, now);
            inviteRepo.save(inv);
            throw ApiException.conflict("INVITATION_EXPIRED", "Invitation has expired");
        }
        Team team = teamRepo.findByIdForUpdate(inv.getTeamId())
                .orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND", "Team not found"));

        // INVITE must be accepted/rejected by the invited user; APPLICATION by team captain/co-captain.
        if ("INVITE".equals(inv.getKind())) {
            if (!inv.getUserId().equals(actorUserId)) {
                throw ApiException.forbidden("INVITATION_ACCESS_DENIED", "Only the invited player can respond to this invitation");
            }
        } else {
            requireOfficialRepresentative(team, actorUserId);
        }

        if (!accept) {
            inv.respond("REJECTED", actorUserId, now);
            inviteRepo.save(inv);
            return null;
        }

        boolean isPermanent = !"GUEST".equals(inv.getProposedRole());
        String assignedRole = List.of("CO_CAPTAIN", "CO_ADMIN", "CAPTAIN", "ADMIN").contains(inv.getProposedRole())
                ? "MEMBER" : inv.getProposedRole();
        TeamMembership membership = addMemberInternal(team, inv.getUserId(), assignedRole, isPermanent, null, actorUserId, now);
        if (isPermanent) {
            jdbc.update("""
                    INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at)
                    SELECT c.id, ?, 'MEMBER', ? FROM conversations c WHERE c.kind = 'TEAM_GROUP' AND c.team_a_id = ?
                    """, inv.getUserId(), java.sql.Timestamp.from(now), team.getId());
        }
        inv.respond("ACCEPTED", actorUserId, now);
        inviteRepo.save(inv);
        audit.record(actorUserId, "TEAM_INVITATION_ACCEPTED", "TEAM", team.getId(), null, team.getId(),
                Map.of("userId", inv.getUserId().toString(), "role", inv.getProposedRole(), "permanent", isPermanent));
        if (isPermanent) {
            rewardService.tryGrantMilestone(inv.getUserId(), "FIRST_TEAM", "TEAM:" + team.getId(), "First permanent team membership");
        }
        return membership;
    }

    /** Direct add helper used by invitations & tests; enforces 3-team limit & plan/club cap transactionally. */
    @Transactional
    public TeamMembership addMemberInternal(Team team, UUID userId, String role, boolean permanent,
                                            String positionLabel, UUID addedBy, Instant now) {
        if (memberRepo.findByTeamIdAndUserIdAndStatus(team.getId(), userId, "ACTIVE").isPresent()) {
            throw ApiException.conflict("ALREADY_TEAM_MEMBER", "Player is already an active member of this team");
        }
        if ("GUEST".equals(role)) {
            permanent = false;
        }
        if (permanent) {
            lockUser(userId);
            ensurePlayerUnderPermanentLimit(userId);
            if (team.getClubId() != null) {
                lockClub(team.getClubId());
                ensureClubCapacityForNewPlayer(team.getClubId(), userId);
            } else {
                SubscriptionPlan plan = subscriptionService.getEffectivePlan("TEAM", team.getId());
                int current = jdbc.queryForList(
                        "SELECT id FROM team_memberships WHERE team_id = ? AND is_permanent = TRUE AND status = 'ACTIVE' FOR UPDATE",
                        UUID.class, team.getId()).size();
                if (current >= plan.getRosterCapacity()) {
                    throw ApiException.conflict("ROSTER_CAPACITY_REACHED",
                            "Team roster cap (" + plan.getRosterCapacity() + " on " + plan.getCode() + " plan) reached");
                }
            }
        }
        return memberRepo.save(new TeamMembership(team.getId(), userId, role, permanent, positionLabel, addedBy, now));
    }

    @Transactional
    public void removeOrLeaveMember(UUID actorUserId, UUID teamId, UUID targetUserId) {
        Team team = teamRepo.findByIdForUpdate(teamId).orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND","Team not found"));
        boolean isSelf = actorUserId.equals(targetUserId);
        if (!isSelf) {
            requireOfficialRepresentative(team, actorUserId);
        }
        TeamMembership m = memberRepo.findByTeamIdAndUserIdAndStatus(teamId, targetUserId, "ACTIVE")
                .orElseThrow(() -> ApiException.notFound("MEMBERSHIP_NOT_FOUND", "Active membership not found"));
        if ("ADMIN".equals(m.getRole())) {
            throw ApiException.conflict("TRANSFER_ADMIN_FIRST", "Transfer team admin ownership before leaving or removing the admin");
        }
        if (!isSelf && ("CO_ADMIN".equals(m.getRole()) || "CAPTAIN".equals(m.getRole()))) requireCaptain(team, actorUserId);
        // Only roll back pre-match readiness when a required (non-substitute) active starter leaves/is removed.
        jdbc.update("""
                UPDATE fixtures f JOIN fixture_lineups l ON l.fixture_id=f.id SET f.status='OPPONENT_CONFIRMED',
                    l.participation='UNAVAILABLE'
                WHERE l.user_id=? AND l.team_id=? AND l.substitute=FALSE AND l.participation<>'UNAVAILABLE'
                  AND f.status IN ('OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START')
                """, targetUserId,teamId);
        // Mark substitute unavailable without resetting a READY_TO_START fixture.
        jdbc.update("""
                UPDATE fixture_lineups l JOIN fixtures f ON f.id=l.fixture_id SET l.participation='UNAVAILABLE'
                WHERE l.user_id=? AND l.team_id=? AND l.substitute=TRUE
                  AND f.status IN ('OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START')
                """, targetUserId,teamId);
        jdbc.update("""
                DELETE a FROM fixture_attendance a JOIN fixtures f ON f.id=a.fixture_id
                WHERE a.user_id=? AND a.team_id=? AND f.status IN ('OPPONENT_CONFIRMED','LINEUPS_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START')
                """,targetUserId,teamId);
        // Cleanly remove from squad chat membership as well (in addition to current_chat_access view).
        jdbc.update("""
                DELETE cm FROM conversation_members cm JOIN conversations c ON c.id=cm.conversation_id
                WHERE c.kind='TEAM_GROUP' AND c.team_a_id=? AND cm.user_id=?
                """, teamId, targetUserId);
        m.leave(isSelf ? "LEFT" : "REMOVED", clock.instant());
        memberRepo.save(m);
        audit.record(actorUserId, isSelf ? "TEAM_MEMBER_LEFT" : "TEAM_MEMBER_REMOVED", "TEAM", teamId, null, teamId,
                Map.of("targetUserId", targetUserId.toString()));
    }

    @Transactional
    public Team transferCaptain(UUID actorUserId, UUID teamId, UUID newCaptainUserId) {
        Team team = teamRepo.findByIdForUpdate(teamId)
                .orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND", "Team not found"));
        requireCaptain(team, actorUserId);
        if (team.getCaptainUserId().equals(newCaptainUserId)) {
            return team;
        }
        TeamMembership targetMembership = memberRepo.findByTeamIdAndUserIdAndStatus(teamId, newCaptainUserId, "ACTIVE")
                .orElseThrow(() -> ApiException.badRequest("NOT_ACTIVE_MEMBER", "New captain must be an active permanent team member"));
        if (!targetMembership.isPermanent()) {
            throw ApiException.badRequest("GUEST_CANNOT_CAPTAIN", "Guest players cannot become team captain");
        }
        Instant now = clock.instant();
        // Immediately revoke former primary admin authority
        memberRepo.findByTeamIdAndUserIdAndStatus(teamId, team.getCaptainUserId(), "ACTIVE")
                .ifPresent(old -> {
                    old.setRole("MEMBER", now);
                    memberRepo.save(old);
                });
        targetMembership.setRole("ADMIN", now);
        memberRepo.save(targetMembership);
        UUID oldCaptainId = team.getCaptainUserId();
        team.setCaptain(newCaptainUserId, now);
        teamRepo.save(team);
        jdbc.update("""
                UPDATE conversation_members cm JOIN conversations c ON c.id = cm.conversation_id
                SET cm.role = IF(cm.user_id = ?, 'ADMIN', 'MEMBER')
                WHERE c.kind = 'TEAM_GROUP' AND c.team_a_id = ? AND cm.user_id IN (?, ?)
                """, newCaptainUserId, teamId, newCaptainUserId, oldCaptainId);
        authService.grantRoleInternal(newCaptainUserId, "TEAM_CAPTAIN", actorUserId);
        audit.record(actorUserId, "TEAM_ADMIN_TRANSFERRED", "TEAM", teamId, null, teamId,
                Map.of("fromAdmin", oldCaptainId.toString(), "toAdmin", newCaptainUserId.toString()));
        return team;
    }

    @Transactional
    public TeamMembership setCoCaptain(UUID actorUserId, UUID teamId, UUID memberUserId, boolean promote) {
        return setTeamRole(actorUserId, teamId, memberUserId, promote ? "CO_ADMIN" : "MEMBER");
    }

    @Transactional
    public TeamMembership setTeamRole(UUID actorUserId, UUID teamId, UUID memberUserId, String requestedRole) {
        Team team = teamRepo.findByIdForUpdate(teamId).orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND","Team not found"));
        requireCaptain(team, actorUserId);
        String targetRole = requestedRole == null ? "" : requestedRole.trim().toUpperCase();
        if ("CO_CAPTAIN".equals(targetRole)) targetRole = "CO_ADMIN";
        if (!List.of("CO_ADMIN", "CAPTAIN", "MEMBER").contains(targetRole)) {
            throw ApiException.badRequest("INVALID_ROLE", "Role must be CO_ADMIN, CAPTAIN, or MEMBER");
        }
        TeamMembership m = memberRepo.findByTeamIdAndUserIdAndStatus(teamId, memberUserId, "ACTIVE")
                .orElseThrow(() -> ApiException.notFound("MEMBERSHIP_NOT_FOUND", "Active member not found"));
        if (!m.isPermanent()) {
            throw ApiException.badRequest("GUEST_NOT_ELIGIBLE", "Guests cannot hold team leadership roles");
        }
        if ("ADMIN".equals(m.getRole())) {
            throw ApiException.badRequest("IS_ADMIN", "Transfer admin ownership to change the primary team admin");
        }
        Instant now = clock.instant();
        if ("CO_ADMIN".equals(targetRole) && !"CO_ADMIN".equals(m.getRole())) {
            var occupied = jdbc.queryForList(
                    "SELECT admin_slot FROM team_memberships WHERE team_id=? AND admin_slot IS NOT NULL FOR UPDATE",
                    Integer.class, teamId);
            if (occupied.size() >= 2) {
                throw ApiException.conflict("CO_ADMIN_LIMIT", "A team can have at most 2 co-admins alongside the team admin.");
            }
            m.appointCoAdmin(occupied.contains(2) ? 3 : 2, now);
            audit.record(actorUserId, "CO_ADMIN_APPOINTED", "TEAM", teamId, Map.of("user", memberUserId));
        } else if ("CAPTAIN".equals(targetRole) && !"CAPTAIN".equals(m.getRole())) {
            var occupied = jdbc.queryForList(
                    "SELECT captain_slot FROM team_memberships WHERE team_id=? AND captain_slot IS NOT NULL FOR UPDATE",
                    Integer.class, teamId);
            if (occupied.size() >= 2) {
                throw ApiException.conflict("CAPTAIN_LIMIT", "A team can have at most 2 captains.");
            }
            m.appointCaptain(occupied.contains(1) ? 2 : 1, now);
            audit.record(actorUserId, "CAPTAIN_APPOINTED", "TEAM", teamId, Map.of("user", memberUserId));
        } else if ("MEMBER".equals(targetRole)) {
            m.setRole("MEMBER", now);
            audit.record(actorUserId, "TEAM_ROLE_REMOVED", "TEAM", teamId, Map.of("user", memberUserId));
        }
        return memberRepo.save(m);
    }

    public boolean isOfficialRepresentative(UUID teamId, UUID userId) {
        Team team = teamRepo.findById(teamId).orElse(null);
        if (team == null || !"ACTIVE".equals(team.getStatus())) return false;
        return memberRepo.findByTeamIdAndUserIdAndStatus(teamId, userId, "ACTIVE")
                .map(m -> m.isPermanent() && List.of("ADMIN", "CO_ADMIN", "CAPTAIN").contains(m.getRole()))
                .orElse(false);
    }

    public boolean isPermanentActiveMember(UUID teamId, UUID userId) {
        return memberRepo.findByTeamIdAndUserIdAndStatus(teamId, userId, "ACTIVE")
                .map(TeamMembership::isPermanent)
                .orElse(false);
    }

    public void requireCaptain(Team team, UUID userId) {
        if (!team.getCaptainUserId().equals(userId) || !memberRepo.findByTeamIdAndUserIdAndStatus(team.getId(), userId, "ACTIVE")
                .map(m -> m.isPermanent() && "ADMIN".equals(m.getRole())).orElse(false)) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Only the team admin can perform this action");
        }
    }

    public void requireOfficialRepresentative(Team team, UUID userId) {
        if (!isOfficialRepresentative(team.getId(), userId)) {
            throw ApiException.forbidden("OFFICIAL_REPRESENTATIVE_REQUIRED", "Only the team admin, a co-admin, or a captain can perform this action");
        }
    }

    public Team requireTeam(UUID teamId) {
        return teamRepo.findById(teamId).orElseThrow(() -> ApiException.notFound("TEAM_NOT_FOUND", "Team not found"));
    }

    public boolean isClubAdmin(UUID clubId, UUID userId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM club_admins WHERE club_id = ? AND user_id = ?",
                Integer.class, clubId, userId);
        return count != null && count > 0;
    }

    private void ensurePlayerUnderPermanentLimit(UUID userId) {
        // Locking current read (FOR UPDATE) avoids InnoDB REPEATABLE READ stale snapshot reads.
        int activeCount = jdbc.queryForList(
                "SELECT id FROM team_memberships WHERE user_id = ? AND is_permanent = TRUE AND status = 'ACTIVE' FOR UPDATE",
                UUID.class, userId).size();
        if (activeCount >= MAX_PERMANENT_TEAMS_PER_PLAYER) {
            throw ApiException.conflict("MAX_TEAMS_REACHED",
                    "A player may belong to at most " + MAX_PERMANENT_TEAMS_PER_PLAYER + " active permanent teams across sports");
        }
    }

    private void ensureClubCapacityForNewPlayer(UUID clubId, UUID userId) {
        List<UUID> alreadyInClub = jdbc.queryForList(
                "SELECT m.id FROM team_memberships m JOIN teams t ON t.id = m.team_id " +
                "WHERE t.club_id = ? AND m.user_id = ? AND m.is_permanent = TRUE AND m.status = 'ACTIVE' LIMIT 1 FOR UPDATE OF m",
                UUID.class, clubId, userId);
        if (!alreadyInClub.isEmpty()) {
            return; // Distinct player already counted in club aggregate
        }
        SubscriptionPlan clubPlan = subscriptionService.getEffectivePlan("CLUB", clubId);
        long distinct = jdbc.queryForList(
                "SELECT m.user_id FROM team_memberships m JOIN teams t ON t.id = m.team_id " +
                "WHERE t.club_id = ? AND m.is_permanent = TRUE AND m.status = 'ACTIVE' FOR UPDATE OF m",
                UUID.class, clubId).stream().distinct().count();
        if (distinct >= clubPlan.getRosterCapacity()) {
            throw ApiException.conflict("CLUB_ROSTER_CAPACITY_REACHED",
                    "Club aggregate distinct player cap (" + clubPlan.getRosterCapacity() + ") reached");
        }
    }

    private void lockUser(UUID userId) {
        // Transaction-scoped InnoDB row lock
        jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR UPDATE", UUID.class, userId);
    }

    private void lockClub(UUID clubId) {
        // Transaction-scoped InnoDB row lock
        jdbc.queryForList("SELECT id FROM clubs WHERE id = ? FOR UPDATE", UUID.class, clubId);
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) return "MEMBER";
        String r = role.trim().toUpperCase();
        if (!List.of("MEMBER", "GUEST").contains(r)) {
            throw ApiException.badRequest("INVALID_ROLE", "Proposed role must be MEMBER or GUEST. Team admins can assign co-admins or captains separately.");
        }
        return r;
    }
}
