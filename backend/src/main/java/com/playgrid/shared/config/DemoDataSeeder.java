package com.playgrid.shared.config;

import com.playgrid.club.domain.Club;
import com.playgrid.club.persistence.ClubRepository;
import com.playgrid.identity.domain.PlayerProfile;
import com.playgrid.identity.domain.UserAccount;
import com.playgrid.identity.domain.UserRoleEntity;
import com.playgrid.identity.persistence.PlayerProfileRepository;
import com.playgrid.identity.persistence.UserAccountRepository;
import com.playgrid.identity.persistence.UserRoleRepository;
import com.playgrid.monitoring.application.VenueGuardService;
import com.playgrid.ranking.application.RankingService;
import com.playgrid.sport.domain.District;
import com.playgrid.sport.domain.Sport;
import com.playgrid.sport.domain.SportFormat;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.sport.persistence.SportRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.subscription.domain.SubscriptionPlan;
import com.playgrid.subscription.persistence.SubscriptionPlanRepository;
import com.playgrid.team.domain.Team;
import com.playgrid.team.domain.TeamMembership;
import com.playgrid.team.persistence.TeamMembershipRepository;
import com.playgrid.team.persistence.TeamRepository;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.domain.VenueStaff;
import com.playgrid.venue.persistence.ResourceRepository;
import com.playgrid.venue.persistence.VenueRepository;
import com.playgrid.venue.persistence.VenueStaffRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic synthetic seed data for Coimbatore/Pollachi pilot.
 * Strictly gated by playgrid.seed.demo-data=true (ALWAYS false in production).
 */
@Component
@ConditionalOnProperty(name = "playgrid.seed.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    public static final String DEV_PASSWORD = "PlayGrid@Dev2026";

    private final DistrictRepository districtRepo;
    private final SportRepository sportRepo;
    private final SportFormatRepository formatRepo;
    private final SubscriptionPlanRepository planRepo;
    private final UserAccountRepository userRepo;
    private final UserRoleRepository roleRepo;
    private final PlayerProfileRepository profileRepo;
    private final ClubRepository clubRepo;
    private final TeamRepository teamRepo;
    private final TeamMembershipRepository memberRepo;
    private final SubscriptionService subService;
    private final VenueRepository venueRepo;
    private final VenueStaffRepository staffRepo;
    private final ResourceRepository resourceRepo;
    private final VenueGuardService venueGuard;
    private final RankingService rankingService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public DemoDataSeeder(DistrictRepository districtRepo, SportRepository sportRepo, SportFormatRepository formatRepo,
                          SubscriptionPlanRepository planRepo, UserAccountRepository userRepo,
                          UserRoleRepository roleRepo, PlayerProfileRepository profileRepo,
                          ClubRepository clubRepo, TeamRepository teamRepo, TeamMembershipRepository memberRepo,
                          SubscriptionService subService, VenueRepository venueRepo, VenueStaffRepository staffRepo,
                          ResourceRepository resourceRepo, VenueGuardService venueGuard, RankingService rankingService,
                          PasswordEncoder passwordEncoder, JdbcTemplate jdbc, Clock clock) {
        this.districtRepo = districtRepo; this.sportRepo = sportRepo; this.formatRepo = formatRepo;
        this.planRepo = planRepo; this.userRepo = userRepo; this.roleRepo = roleRepo; this.profileRepo = profileRepo;
        this.clubRepo = clubRepo; this.teamRepo = teamRepo; this.memberRepo = memberRepo;
        this.subService = subService; this.venueRepo = venueRepo; this.staffRepo = staffRepo;
        this.resourceRepo = resourceRepo; this.venueGuard = venueGuard; this.rankingService = rankingService;
        this.passwordEncoder = passwordEncoder; this.jdbc = jdbc; this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepo.count() > 0) {
            return; // Idempotent: skip if demo users already seeded
        }
        Instant now = clock.instant();
        if (districtRepo.count() == 0) {
            seedCatalog(now);
        }

        District cbe = districtRepo.findByCode("COIMBATORE").orElseThrow();
        District pol = districtRepo.findByCode("POLLACHI").orElseThrow();
        SportFormat f5 = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow();
        SportFormat badSingles = formatRepo.findByCode("BADMINTON_SINGLES").orElseThrow();
        SportFormat badDoubles = formatRepo.findByCode("BADMINTON_DOUBLES").orElseThrow();

        UserAccount admin = mkUser("PG-P-1000", "admin@playgrid.local", "Platform Admin (Demo)", List.of("PLAYER", "PLATFORM_ADMIN", "MODERATOR"), cbe.getId(), now);
        UserAccount ownerCbe = mkUser("PG-P-1001", "owner.cbe@playgrid.local", "Karthik Menon (Owner CBE)", List.of("PLAYER", "VENUE_OWNER"), cbe.getId(), now);
        UserAccount ownerPol = mkUser("PG-P-1002", "owner.pollachi@playgrid.local", "Meera Sundar (Owner Pollachi)", List.of("PLAYER", "VENUE_OWNER"), pol.getId(), now);
        UserAccount staffCbe = mkUser("PG-P-1003", "staff.cbe@playgrid.local", "Surya Desk Staff", List.of("PLAYER", "VENUE_STAFF"), cbe.getId(), now);
        UserAccount secCbe = mkUser("PG-P-1004", "security.cbe@playgrid.local", "Arjun Security Officer", List.of("PLAYER", "VENUE_SECURITY"), cbe.getId(), now);
        UserAccount capA = mkUser("PG-P-1005", "captain.a@playgrid.local", "Aravind (Captain A)", List.of("PLAYER", "TEAM_CAPTAIN"), cbe.getId(), now);
        UserAccount capB = mkUser("PG-P-1006", "captain.b@playgrid.local", "Vikram (Captain B)", List.of("PLAYER", "TEAM_CAPTAIN"), pol.getId(), now);
        UserAccount capC = mkUser("PG-P-1007", "captain.c@playgrid.local", "Dinesh (Captain C)", List.of("PLAYER", "TEAM_CAPTAIN"), cbe.getId(), now);
        UserAccount solo = mkUser("PG-P-1008", "solo@playgrid.local", "Nithya (Solo Player)", List.of("PLAYER"), cbe.getId(), now);

        // Seed Club (Club plan = 120 aggregate distinct active players)
        Club club = clubRepo.saveAndFlush(new Club(UUID.randomUUID(), "PG-C-3001", "Coimbatore Metro Club (Demo)", cbe.getId(),
                "Multi-sport pilot club organisation managing football and badminton squads.", capA.getId(), 12, now));
        jdbc.update("INSERT INTO club_admins (id, club_id, user_id, granted_by, created_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), club.getId(), capA.getId(), capA.getId(), java.sql.Timestamp.from(now));
        subService.assignClubPlan(club.getId(), capA.getId());

        // Seed Teams
        Team teamA = mkTeam("PG-T-2001", "Kovai Strikers 5s", f5.getId(), cbe.getId(), null, capA.getId(), 1200, "Regular adult 5v5 squad near Gandhipuram.", now);
        Team teamB = mkTeam("PG-T-2002", "Pollachi Raiders 5s", f5.getId(), pol.getId(), null, capB.getId(), 1200, "Pollachi weekend 5v5 turf regulars.", now);
        Team teamC = mkTeam("PG-T-2003", "Gandhipuram Rovers", f5.getId(), cbe.getId(), club.getId(), capC.getId(), 1200, "Metro Club child football squad.", now);

        // Seed Venues & Resources (ALL synthetic fictional data)
        Venue vCbe = venueRepo.save(new Venue(UUID.randomUUID(), ownerCbe.getId(), "Kovai Turf Arena (SYNTHETIC)", cbe.getId(),
                "Peelamedu, Coimbatore", "Plot 12, Avinashi Demo Road, Peelamedu, Coimbatore (Fictional)",
                "In-app official DM preferred", "Fictional pilot venue with two 5v5 pitches and one badminton court.",
                11.0283, 77.0028, "APPROVED", true, now));
        vCbe.setMonitoringNotice("DEMO MODE: Simulated VenueGuard monitoring active in public/common areas only. No real CCTV or biometric tracking.", now);
        vCbe.setApproval("APPROVED", admin.getId(), "Seeded synthetic pilot venue", now);
        venueRepo.save(vCbe);

        Venue vPol = venueRepo.save(new Venue(UUID.randomUUID(), ownerPol.getId(), "Pollachi Green Pitch (SYNTHETIC)", pol.getId(),
                "Mahalingapuram, Pollachi", "Block B, Demo Sports Lane, Pollachi (Fictional)",
                "In-app booking confirmation", "Fictional Pollachi community turf facility.",
                10.6609, 77.0048, "APPROVED", true, now));
        vPol.setApproval("APPROVED", admin.getId(), "Seeded synthetic pilot venue", now);
        venueRepo.save(vPol);

        // Staff permissions: ordinary booking staff has NO security/evidence access; security officer has explicit access.
        staffRepo.save(new VenueStaff(vCbe.getId(), staffCbe.getId(), "Front Desk Booking Staff", true, false, false, false, false, ownerCbe.getId(), now.plus(365, ChronoUnit.DAYS), now));
        staffRepo.save(new VenueStaff(vCbe.getId(), secCbe.getId(), "Security Review Staff", false, false, true, true, true, ownerCbe.getId(), now.plus(365, ChronoUnit.DAYS), now));

        Resource pitchA = resourceRepo.save(new Resource(UUID.randomUUID(), vCbe.getId(), "Pitch A", "Artificial Turf", 10, 160000L, 60, 24, "Full direct reconciliation eligible up to 24h before kickoff.", now));
        Resource pitchB = resourceRepo.save(new Resource(UUID.randomUUID(), vCbe.getId(), "Pitch B", "Artificial Turf", 10, 140000L, 60, 24, "Full direct reconciliation eligible up to 24h before kickoff.", now));
        Resource court1 = resourceRepo.save(new Resource(UUID.randomUUID(), vCbe.getId(), "Court 1 (Badminton)", "Synthetic Mat", 4, 40000L, 60, 12, "Cancel 12h ahead for reconciliation.", now));
        Resource polPitch = resourceRepo.save(new Resource(UUID.randomUUID(), vPol.getId(), "Main Turf", "Artificial Turf", 10, 150000L, 60, 24, "Full reconciliation eligible up to 24h prior.", now));

        for (Resource r : List.of(pitchA, pitchB, polPitch)) {
            resourceRepo.flush();
            jdbc.update("INSERT IGNORE INTO resource_sport_formats (resource_id, sport_format_id) VALUES (?, ?)", r.getId(), f5.getId());
        }
        Resource field = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), vCbe.getId(), "Multi-sport field", "Turf", 26, 160000L, 60, 24, "Synthetic training venue", now));
        jdbc.update("INSERT INTO resource_sport_formats(resource_id,sport_format_id) SELECT ?,id FROM sport_formats WHERE team_based",field.getId());
        for (UUID fid : List.of(badSingles.getId(), badDoubles.getId())) {
            jdbc.update("INSERT IGNORE INTO resource_sport_formats (resource_id, sport_format_id) VALUES (?, ?)", court1.getId(), fid);
        }

        // Seed active season
        UUID seasonId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO seasons (id, code, name, district_id, sport_format_id, starts_at, ends_at, provisional_min_fixtures, championship_min_fixtures, available_windows, active, created_at) " +
                "VALUES (?, 'CBE-5V5-2026', 'Coimbatore District 5v5 Pilot Season 2026', ?, ?, ?, ?, 5, 25, 10, TRUE, ?)",
                seasonId, cbe.getId(), f5.getId(),
                java.sql.Timestamp.from(now.minus(30, ChronoUnit.DAYS)),
                java.sql.Timestamp.from(now.plus(180, ChronoUnit.DAYS)),
                java.sql.Timestamp.from(now)
        );

        // Seed one demo post & one demo challenge
        jdbc.update("INSERT INTO posts (id, author_user_id, district_id, state_code, audience, post_type, sport_code, body, created_at, updated_at) VALUES (?, ?, ?, 'TN', 'DISTRICT', 'RECRUITMENT', 'FOOTBALL', ?, ?, ?)",
                UUID.randomUUID(), capA.getId(), cbe.getId(),
                "Looking for a goalkeeper and one utility defender for Saturday evening 5v5 at Kovai Turf Arena (synthetic demo post).",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        jdbc.update("INSERT INTO posts (id, author_user_id, state_code, audience, post_type, sport_code, body, created_at, updated_at) VALUES (?, ?, 'TN', 'STATE', 'UPDATE', 'FOOTBALL', ?, ?, ?)",
                UUID.randomUUID(), capB.getId(),
                "Pollachi Raiders 5s ready for friendly district exchanges across Tamil Nadu pilot towns.",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));

        // Seed VenueGuard DEMO camera, zones, and rules at Kovai Turf Arena (SIMULATED ONLY)
        districtRepo.flush(); formatRepo.flush(); userRepo.flush(); venueRepo.flush(); resourceRepo.flush();
        var cam = venueGuard.registerCamera(ownerCbe.getId(), vCbe.getId(), pitchA.getId(), "Pitch A & Equipment Area", "CAM-DEMO-01", "SIMULATOR", true);
        UUID camId = (UUID) cam.get("id");
        venueGuard.simulateHeartbeat(ownerCbe.getId(), vCbe.getId(), camId, "DEMO");
        var gateZone = venueGuard.createZone(ownerCbe.getId(), vCbe.getId(), camId, "Restricted Staff Gate", "RESTRICTED_GATE",
                "[{\"x\":0.70,\"y\":0.10},{\"x\":0.98,\"y\":0.10},{\"x\":0.98,\"y\":0.55},{\"x\":0.70,\"y\":0.55}]",
                "{\"mode\":\"AFTER_HOURS\"}");
        var eqZone = venueGuard.createZone(ownerCbe.getId(), vCbe.getId(), camId, "Equipment Storage Rack", "EQUIPMENT",
                "[{\"x\":0.05,\"y\":0.60},{\"x\":0.32,\"y\":0.60},{\"x\":0.32,\"y\":0.95},{\"x\":0.05,\"y\":0.95}]",
                "{\"mode\":\"ALWAYS\"}");
        venueGuard.upsertRule(ownerCbe.getId(), vCbe.getId(), camId, (UUID) gateZone.get("id"), "RESTRICTED_ZONE_ENTRY", true, 0.70, 3, 60, "REVIEW", "CLOSED_HOURS_ONLY");
        venueGuard.upsertRule(ownerCbe.getId(), vCbe.getId(), camId, (UUID) gateZone.get("id"), "AFTER_HOURS_PRESENCE", true, 0.70, 3, 60, "REVIEW", "CLOSED_HOURS_ONLY");
        venueGuard.upsertRule(ownerCbe.getId(), vCbe.getId(), camId, (UUID) eqZone.get("id"), "PROTECTED_OBJECT_REMOVAL", true, 0.70, 4, 60, "REVIEW", "ALWAYS");
        venueGuard.upsertRule(ownerCbe.getId(), vCbe.getId(), camId, null, "POTENTIAL_ALTERCATION", true, 0.75, 4, 60, "URGENT", "ALWAYS");

        rankingService.rebuildAllRankings(1);
        log.info("PlayGrid synthetic demo seed complete (dev-only). Password for demo accounts: see docs/DEMO_SCRIPT.md");
    }

    private void seedCatalog(Instant now) {
        districtRepo.saveAll(List.of(
                new District(UUID.randomUUID(), "COIMBATORE", "Coimbatore", "TN", "Tamil Nadu", "IN", 11.0168, 76.9558, now),
                new District(UUID.randomUUID(), "POLLACHI", "Pollachi", "TN", "Tamil Nadu", "IN", 10.6609, 77.0048, now),
                new District(UUID.randomUUID(), "METTUPALAYAM", "Mettupalayam", "TN", "Tamil Nadu", "IN", 11.3000, 76.9400, now),
                new District(UUID.randomUUID(), "UDUMALPET", "Udumalpet", "TN", "Tamil Nadu", "IN", 10.5881, 77.2478, now),
                new District(UUID.randomUUID(), "TIRUPPUR", "Tiruppur", "TN", "Tamil Nadu", "IN", 11.1085, 77.3411, now),
                new District(UUID.randomUUID(), "VALPARAI", "Valparai", "TN", "Tamil Nadu", "IN", 10.3269, 76.9554, now)
        ));

    }

    private UserAccount mkUser(String pid, String email, String name, List<String> roles, UUID districtId, Instant now) {
        UserAccount u = userRepo.save(new UserAccount(UUID.randomUUID(), pid, email, passwordEncoder.encode(DEV_PASSWORD), name, true, now));
        roles.forEach(r -> roleRepo.save(new UserRoleEntity(u.getId(), r, now)));
        profileRepo.save(new PlayerProfile(u.getId(), districtId, now));
        return u;
    }

    private Team mkTeam(String pid, String name, UUID formatId, UUID districtId, UUID clubId, UUID captainId, int elo, String bio, Instant now) {
        Team t = teamRepo.saveAndFlush(new Team(UUID.randomUUID(), pid, name, formatId, districtId, clubId, captainId, bio, elo, now));
        memberRepo.saveAndFlush(new TeamMembership(t.getId(), captainId, "ADMIN", true, null, captainId, now));
        if (clubId == null) {
            subService.assignDefaultTeamPlan(t.getId(), captainId);
        }
        jdbc.update("INSERT IGNORE INTO verified_team_stats (team_id, updated_at) VALUES (?, ?)", t.getId(), java.sql.Timestamp.from(now));
        UUID squadChatId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, wallpaper, created_by_user_id, created_at, updated_at)
                VALUES (?, 'TEAM_GROUP', ?, 'ACCEPTED', ?, ?, 'TURF_DOODLE', ?, ?, ?)
                """, squadChatId, t.getId(), t.getName() + " Squad Chat", "Official squad chat for " + t.getName(),
                captainId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, 'ADMIN', ?)",
                squadChatId, captainId, java.sql.Timestamp.from(now));
        return t;
    }
}
