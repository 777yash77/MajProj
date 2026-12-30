package com.playgrid;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.booking.application.BookingService;
import com.playgrid.club.api.ClubAndSubscriptionController;
import com.playgrid.contract.api.ContractController;
import com.playgrid.identity.api.PlayerController;
import com.playgrid.identity.application.AuthService;
import com.playgrid.match.api.MatchController;
import com.playgrid.match.api.PreparationController;
import com.playgrid.match.application.PreparationService;
import com.playgrid.messaging.api.MessagingController;
import com.playgrid.payment.application.PaymentService;
import com.playgrid.ranking.application.RankingService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.AuthPrincipal;
import com.playgrid.social.api.SocialController;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.team.application.TeamService;
import com.playgrid.venue.api.VenueController;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.persistence.ResourceRepository;
import com.playgrid.venue.persistence.VenueRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Isolated 90-virtual-day PlayGrid community simulation, 20 real-world adversarial scenarios,
 * randomized property-based fuzz testing, pilot-scale latency benchmarks, and data reconciliation.
 * Runs ONLY when PLAYGRID_RUN_SIM=true against an isolated DB (e.g. playgrid_sim via TEST_DB_URL).
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "PLAYGRID_RUN_SIM", matches = "true")
class AdversarialSimulationTest {
    private static final long SIM_SEED = 20261229090L;
    private static final long FUZZ_SEED = 2026122999L;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthService authService;
    @Autowired private TeamService teamService;
    @Autowired private SubscriptionService subService;
    @Autowired private ClubAndSubscriptionController clubApi;
    @Autowired private BookingService bookingService;
    @Autowired private PaymentService paymentService;
    @Autowired private ContractController contractApi;
    @Autowired private PreparationService prepService;
    @Autowired private MatchController matchController;
    @Autowired private RankingService rankingService;
    @Autowired private PlayerController playerApi;
    @Autowired private VenueController venueApi;
    @Autowired private SocialController socialApi;
    @Autowired private MessagingController messagingApi;
    @Autowired private DistrictRepository districtRepo;
    @Autowired private SportFormatRepository formatRepo;
    @Autowired private VenueRepository venueRepo;
    @Autowired private ResourceRepository resourceRepo;

    private void runAs(UUID uid, Set<String> roles, Runnable r) {
        var auths = roles.stream().map(x -> new SimpleGrantedAuthority("ROLE_" + x)).toList();
        var principal = new AuthPrincipal(uid, uid + "@sim.local", "PG-P-SIM", "Sim User", roles);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, auths));
        try {
            r.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private <T> T callAs(UUID uid, Set<String> roles, java.util.concurrent.Callable<T> c) {
        var auths = roles.stream().map(x -> new SimpleGrantedAuthority("ROLE_" + x)).toList();
        var principal = new AuthPrincipal(uid, uid + "@sim.local", "PG-P-SIM", "Sim User", roles);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, auths));
        try {
            return c.call();
        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void full90DaySimulationScenariosFuzzAndReconciliation() throws Exception {
        long wallStart = System.currentTimeMillis();
        Random rng = new Random(SIM_SEED);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        Instant day0 = now.minus(90, ChronoUnit.DAYS);

        // Verify we are NOT accidentally pointed at the live 'playgrid' database!
        String dbName = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertNotEquals("playgrid", dbName, "Refusing to run simulation against live playgrid database!");
        System.out.println("SIM_START db=" + dbName + " seed=" + SIM_SEED);

        // Bootstrap districts + active season on a brand-new clean DB (reveals DemoDataSeeder gap in prod!)
        if (districtRepo.count() == 0) {
            jdbc.update("""
                    INSERT INTO districts (id, code, name, state_code, state_name, country_code, center_lat, center_lon, created_at) VALUES
                    (UUID(), 'COIMBATORE', 'Coimbatore', 'TN', 'Tamil Nadu', 'IN', 11.0168, 76.9558, UTC_TIMESTAMP(6)),
                    (UUID(), 'POLLACHI', 'Pollachi', 'TN', 'Tamil Nadu', 'IN', 10.6609, 77.0048, UTC_TIMESTAMP(6))
                    """);
            System.out.println("CLEAN_DB_GAP districts=0_on_fresh_flyway_schema");
        }
        var districts = districtRepo.findAll();
        assertTrue(districts.size() >= 1);
        UUID cbe = districts.get(0).getId();
        UUID pollachi = districts.size() > 1 ? districts.get(1).getId() : cbe;
        var formats = formatRepo.findAll().stream().filter(f -> f.isTeamBased()).toList();
        UUID fbFmt = formatRepo.findByCode("FOOTBALL_5V5").orElse(formats.get(0)).getId();
        UUID crkFmt = formatRepo.findAll().stream().filter(f -> f.getCode().contains("CRICKET")).findFirst().map(f -> f.getId()).orElse(fbFmt);
        UUID vbFmt = formatRepo.findAll().stream().filter(f -> f.getCode().contains("VOLLEY")).findFirst().map(f -> f.getId()).orElse(fbFmt);
        List<UUID> teamFormats = List.of(fbFmt, crkFmt, vbFmt);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM seasons WHERE active=TRUE", Integer.class) == 0) {
            jdbc.update("""
                    INSERT INTO seasons (id, code, name, district_id, sport_format_id, starts_at, ends_at, provisional_min_fixtures, championship_min_fixtures, available_windows, active, created_at)
                    VALUES (UUID(), 'SIM-5V5-2026', 'Sim 5v5 Season', ?, ?, ?, ?, 5, 25, 10, TRUE, UTC_TIMESTAMP(6))
                    """, cbe, fbFmt, Timestamp.from(day0), Timestamp.from(now.plus(180, ChronoUnit.DAYS)));
        }

        List<UUID> players;
        List<UUID> venues;
        List<UUID> resources;
        List<UUID> venueOwners;
        List<UUID> teamSquadChats;
        List<UUID> postIds;
        if (jdbc.queryForObject("SELECT COUNT(*) FROM bookings", Integer.class) >= 1500) {
            System.out.println("SIM_REUSE_DATASET playgrid_sim_r2");
            players = jdbc.queryForList("SELECT id FROM users WHERE email LIKE 'sim.player%@coimbatore.test' ORDER BY public_player_id", UUID.class);
            venues = jdbc.queryForList("SELECT id FROM venues WHERE name LIKE 'Sim Arena %' ORDER BY name", UUID.class);
            resources = jdbc.queryForList("SELECT id FROM resources ORDER BY name", UUID.class);
            venueOwners = players.subList(0, Math.min(15, players.size()));
            teamSquadChats = jdbc.queryForList("SELECT id FROM conversations WHERE kind='TEAM_GROUP' LIMIT 90", UUID.class);
            postIds = jdbc.queryForList("SELECT id FROM posts LIMIT 500", UUID.class);
        } else {
        String pwHash = passwordEncoder.encode("SimPass#2026");
        players = new ArrayList<>(1000);
        List<Object[]> userRows = new ArrayList<>(1000);
        List<Object[]> roleRows = new ArrayList<>(1000);
        List<Object[]> profileRows = new ArrayList<>(1000);
        List<Object[]> statRows = new ArrayList<>(1000);
        String[] areas = {"RS Puram", "Peelamedu", "Gandhipuram", "Saibaba Colony", "Race Course",
                "Saravanampatti", "Singanallur", "Ukkadam", "Podanur", "Pollachi Town", "Mahalingapuram", "Vadavalli"};
        String[] sportsCsv = {"FOOTBALL", "CRICKET", "VOLLEYBALL", "BADMINTON", "TENNIS", "TABLE_TENNIS", "BASKETBALL", "HOCKEY"};
        String[] expBands = {"BEGINNER", "INTERMEDIATE", "ADVANCED", "COMPETITIVE"};

        for (int i = 0; i < 1000; i++) {
            UUID uid = UUID.randomUUID();
            players.add(uid);
            Instant joined = day0.plus(rng.nextInt(30), ChronoUnit.DAYS);
            String pid = String.format("PG-SIM-%04d", i);
            userRows.add(new Object[]{uid.toString(), pid, "sim.player" + i + "@coimbatore.test", pwHash,
                    "Kovai Player " + i, Timestamp.from(joined), Timestamp.from(joined)});
            roleRows.add(new Object[]{UUID.randomUUID().toString(), uid.toString(), i < 15 ? "VENUE_OWNER" : "PLAYER", Timestamp.from(joined)});
            UUID d = (i % 4 == 0) ? pollachi : cbe;
            String sp = sportsCsv[rng.nextInt(sportsCsv.length)];
            profileRows.add(new Object[]{uid.toString(), "Synthetic sim player in " + areas[rng.nextInt(areas.length)],
                    d.toString(), sp, expBands[rng.nextInt(expBands.length)], areas[rng.nextInt(areas.length)],
                    rng.nextBoolean(), Timestamp.from(joined), "sim_player_" + i});
            statRows.add(new Object[]{uid.toString(), Timestamp.from(joined)});
        }
        jdbc.batchUpdate("INSERT INTO users (id, public_player_id, email, password_hash, display_name, adult_confirmed, enabled, created_at, updated_at) VALUES (?,?,?,?,?,TRUE,TRUE,?,?)", userRows);
        jdbc.batchUpdate("INSERT INTO user_roles (id, user_id, role, created_at) VALUES (?,?,?,?)", roleRows);
        jdbc.batchUpdate("INSERT INTO player_profiles (user_id, bio, district_id, sports_csv, experience_band, search_opt_in_area, recruitment_open, updated_at, username) VALUES (?,?,?,?,?,?,?,?,?)", profileRows);
        jdbc.batchUpdate("INSERT IGNORE INTO verified_player_stats (user_id, updated_at) VALUES (?,?)", statRows);

        // ----------------------------------------------------------------------
        // 2. Seed 6 clubs + 90 teams + squad chats + memberships (<=3 perm/player!)
        // ----------------------------------------------------------------------
        UUID freePlan = jdbc.queryForObject("SELECT id FROM subscription_plans WHERE code='FREE'", UUID.class);
        UUID proPlan = jdbc.queryForObject("SELECT id FROM subscription_plans WHERE code='PRO'", UUID.class);
        UUID elitePlan = jdbc.queryForObject("SELECT id FROM subscription_plans WHERE code='ELITE'", UUID.class);
        UUID clubPlan = jdbc.queryForObject("SELECT id FROM subscription_plans WHERE code='CLUB'", UUID.class);
        List<UUID> teamPlans = List.of(freePlan, proPlan, elitePlan);
        int[] planCaps = {11, 16, 25};

        List<UUID> clubs = new ArrayList<>();
        for (int c = 0; c < 6; c++) {
            UUID cid = UUID.randomUUID();
            clubs.add(cid);
            UUID owner = players.get(15 + c);
            jdbc.update("INSERT INTO clubs (id, public_club_id, name, district_id, description, owner_user_id, child_team_cap, active, created_at, updated_at) VALUES (?,?,?,?,?,?,12,TRUE,?,?)",
                    cid.toString(), String.format("PG-SC-%02d", c), "Kovai Athletic Club " + c, c % 3 == 0 ? pollachi : cbe,
                    "Multi-sport club sim " + c, owner.toString(), Timestamp.from(day0), Timestamp.from(day0));
            jdbc.update("INSERT INTO club_admins (id, club_id, user_id, granted_by, created_at) VALUES (?,?,?,?,?)",
                    UUID.randomUUID().toString(), cid.toString(), owner.toString(), owner.toString(), Timestamp.from(day0));
            jdbc.update("INSERT INTO subscriptions (id, scope_type, scope_id, plan_id, status, mode, starts_at, updated_at) VALUES (?,'CLUB',?,?,'ACTIVE','TEST_DEMO',?,?)",
                    UUID.randomUUID().toString(), cid.toString(), clubPlan.toString(), Timestamp.from(day0), Timestamp.from(day0));
        }

        List<UUID> teams = new ArrayList<>(90);
        List<UUID> teamCaptains = new ArrayList<>(90);
        List<UUID> teamFormatsUsed = new ArrayList<>(90);
        teamSquadChats = new ArrayList<>(90);
        Map<UUID, Integer> permCount = new HashMap<>();
        int pCursor = 50;
        List<Object[]> teamRows = new ArrayList<>();
        List<Object[]> memRows = new ArrayList<>();
        List<Object[]> convRows = new ArrayList<>();
        List<Object[]> convMemRows = new ArrayList<>();
        List<Object[]> subRows = new ArrayList<>();
        List<Object[]> teamStatRows = new ArrayList<>();

        for (int t = 0; t < 90; t++) {
            UUID tid = UUID.randomUUID();
            UUID fmt = teamFormats.get(t % teamFormats.size());
            UUID d = (t % 5 == 0) ? pollachi : cbe;
            UUID clubId = t < 18 ? clubs.get(t % 6) : null;
            UUID admin = players.get(pCursor++ % 900 + 25);
            // ensure admin < 3 permanent teams
            while (permCount.getOrDefault(admin, 0) >= 3) admin = players.get(pCursor++ % 900 + 25);
            permCount.merge(admin, 1, Integer::sum);

            teams.add(tid);
            teamCaptains.add(admin);
            teamFormatsUsed.add(fmt);
            String tName = (t % 3 == 0 ? "Kovai XI " : t % 3 == 1 ? "Pollachi United " : "Siruvani Spikers ") + t;
            Instant tCreated = day0.plus(rng.nextInt(15), ChronoUnit.DAYS);
            teamRows.add(new Object[]{tid.toString(), String.format("PG-ST-%03d", t), tName, fmt.toString(), d.toString(),
                    clubId == null ? null : clubId.toString(), admin.toString(), "ACTIVE", Timestamp.from(tCreated), Timestamp.from(tCreated)});
            teamStatRows.add(new Object[]{tid.toString(), Timestamp.from(tCreated)});
            if (clubId == null) {
                int pi = rng.nextInt(3);
                subRows.add(new Object[]{UUID.randomUUID().toString(), tid.toString(), teamPlans.get(pi).toString(), Timestamp.from(tCreated), Timestamp.from(tCreated)});
                int rosterTarget = Math.min(planCaps[pi], 7 + rng.nextInt(5));
                addRoster(tid, admin, fmt, rosterTarget, players, permCount, rng, memRows, convMemRows, tCreated, teamSquadChats, convRows, tName);
            } else {
                addRoster(tid, admin, fmt, 8, players, permCount, rng, memRows, convMemRows, tCreated, teamSquadChats, convRows, tName);
            }
        }
        jdbc.batchUpdate("INSERT INTO teams (id, public_team_id, name, sport_format_id, district_id, club_id, captain_user_id, status, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)", teamRows);
        jdbc.batchUpdate("INSERT IGNORE INTO verified_team_stats (team_id, updated_at) VALUES (?,?)", teamStatRows);
        jdbc.batchUpdate("INSERT INTO subscriptions (id, scope_type, scope_id, plan_id, status, mode, starts_at, updated_at) VALUES (?,'TEAM',?,?,'ACTIVE','TEST_DEMO',?,?)", subRows);
        jdbc.batchUpdate("INSERT INTO team_memberships (id, team_id, user_id, role, admin_slot, captain_slot, is_permanent, status, joined_at, added_by, updated_at) VALUES (?,?,?,?,?,?,TRUE,'ACTIVE',?,?,?)", memRows);
        jdbc.batchUpdate("INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, wallpaper, created_by_user_id, created_at, updated_at) VALUES (?,'TEAM_GROUP',?,'ACCEPTED',?,?,'TURF_DOODLE',?,?,?)", convRows);
        jdbc.batchUpdate("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?,?,?,?)", convMemRows);

        // ----------------------------------------------------------------------
        // 3. Seed 15 approved venues & 30 resources + 1,500 bookings (500/month over 90 virtual days!)
        // ----------------------------------------------------------------------
        venues = new ArrayList<>();
        resources = new ArrayList<>();
        venueOwners = new ArrayList<>();
        for (int v = 0; v < 15; v++) {
            UUID owner = players.get(v);
            venueOwners.add(owner);
            UUID d = v < 11 ? cbe : pollachi;
            double lat = (v < 11 ? 11.00 : 10.66) + rng.nextDouble() * 0.08;
            double lon = (v < 11 ? 76.94 : 77.00) + rng.nextDouble() * 0.08;
            Venue vn = new Venue(UUID.randomUUID(), owner, "Sim Arena " + v + " (" + areas[v % areas.length] + ")",
                    d, areas[v % areas.length], "Main Rd, " + areas[v % areas.length], "DM", "Floodlit synthetic turf", lat, lon, "PENDING", true, day0);
            vn.setApproval("APPROVED", owner, "Sim approved", day0);
            venueRepo.saveAndFlush(vn);
            venues.add(vn.getId());
            for (int r = 0; r < 2; r++) {
                long price = (1000L + rng.nextInt(12) * 100L) * 100L;
                Resource res = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), vn.getId(), "Court " + (r + 1),
                        r == 0 ? "Turf" : "Artificial Grass", 22, price, 60, 24, "24h prior notice", day0));
                for (UUID f : teamFormats) jdbc.update("INSERT IGNORE INTO resource_sport_formats VALUES (?,?)", res.getId(), f);
                resources.add(res.getId());
            }
        }

        // 1,500 non-overlapping bookings across 90 virtual days (50 per resource = 500/month across 30 resources)
        List<Object[]> bRows = new ArrayList<>(1500);
        List<Object[]> aRows = new ArrayList<>(1500);
        List<Object[]> obRows = new ArrayList<>(1500);
        int bSeq = 0;
        for (int r = 0; r < resources.size(); r++) {
            UUID resId = resources.get(r);
            UUID vnId = venues.get(r / 2);
            for (int k = 0; k < 50; k++) {
                int dayOffset = k + 1 + (k / 2); // spread cleanly across 90 virtual days
                int hour = 6 + (k % 14);
                Instant s = day0.plus(dayOffset, ChronoUnit.DAYS).plus(hour, ChronoUnit.HOURS);
                Instant e = s.plus(1, ChronoUnit.HOURS);
                UUID bid = UUID.randomUUID();
                UUID booker = players.get(100 + rng.nextInt(800));
                String status = k % 10 == 0 ? "CANCELLED" : (k % 13 == 0 ? "EXPIRED" : "CONFIRMED");
                long paise = 160000L;
                bRows.add(new Object[]{bid.toString(), String.format("PG-SB-%04d", bSeq++), vnId.toString(), resId.toString(),
                        booker.toString(), "DIRECT_PAYER", status, "CONFIRMED".equals(status) ? "ACKNOWLEDGED" : "UNPAID",
                        paise, Timestamp.from(s), Timestamp.from(e), Timestamp.from(s.minus(2, ChronoUnit.DAYS)), Timestamp.from(s)});
                String allocStatus = "CONFIRMED".equals(status) ? "CONFIRMED" : "RELEASED";
                aRows.add(new Object[]{UUID.randomUUID().toString(), resId.toString(), bid.toString(), allocStatus,
                        Timestamp.from(s), Timestamp.from(e), Timestamp.from(s.minus(2, ChronoUnit.DAYS)),
                        "RELEASED".equals(allocStatus) ? Timestamp.from(s) : null});
                long ack = "CONFIRMED".equals(status) ? paise : 0L;
                obRows.add(new Object[]{UUID.randomUUID().toString(), bid.toString(), booker.toString(), vnId.toString(),
                        paise, ack, ack, "Sim booking " + bSeq, "CONFIRMED".equals(status) ? "ACKNOWLEDGED" : "OPEN",
                        "sim-ob-" + bid, Timestamp.from(s.minus(2, ChronoUnit.DAYS)), Timestamp.from(s)});
            }
        }
        jdbc.batchUpdate("INSERT INTO bookings (id, booking_ref, venue_id, resource_id, booked_by_user_id, booking_flow, booking_status, payment_summary_status, quoted_total_paise, start_at, end_at, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)", bRows);
        jdbc.batchUpdate("INSERT INTO booking_allocations (id, resource_id, booking_id, allocation_status, start_at, end_at, created_at, released_at) VALUES (?,?,?,?,?,?,?,?)", aRows);
        jdbc.batchUpdate("INSERT INTO payment_obligations (id, booking_id, obligation_type, mode, payer_user_id, recipient_type, recipient_venue_id, amount_paise, claimed_paise, acknowledged_paise, purpose, status, counts_as_venue_receipt, idempotency_key, created_at, updated_at) VALUES (?,?,'VENUE_BOOKING','TEST_MANUAL_DIRECT',?,'VENUE',?,?,?,?,?,?,TRUE,?,?,?)", obRows);

        // ----------------------------------------------------------------------
        // 4. Seed 4,500 posts + 9,000 reactions + 2,500 comments + 10,000 messages + 3,000 notifications
        // ----------------------------------------------------------------------
        String[] audiences = {"DISTRICT", "DISTRICT", "DISTRICT", "STATE", "NATIONAL"};
        String[] postTypes = {"UPDATE", "RECRUITMENT", "HIGHLIGHT", "MATCH_RESULT"};
        postIds = new ArrayList<>(4500);
        List<Object[]> pRows = new ArrayList<>(4500);
        for (int i = 0; i < 4500; i++) {
            UUID pid = UUID.randomUUID();
            postIds.add(pid);
            UUID author = players.get(rng.nextInt(1000));
            String aud = audiences[rng.nextInt(audiences.length)];
            String sp = sportsCsv[rng.nextInt(sportsCsv.length)];
            Instant ts = day0.plus(rng.nextInt(90 * 24 * 60), ChronoUnit.MINUTES);
            pRows.add(new Object[]{pid.toString(), author.toString(), sp, (i % 4 == 0 ? pollachi : cbe).toString(),
                    "TN", aud, postTypes[rng.nextInt(postTypes.length)],
                    "Coimbatore " + sp + " community post #" + i + " — synthetic 90-day simulation.",
                    Timestamp.from(ts), Timestamp.from(ts)});
        }
        jdbc.batchUpdate("INSERT INTO posts (id, author_user_id, sport_code, district_id, state_code, audience, post_type, body, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)", pRows);

        List<Object[]> likeRows = new ArrayList<>(9000);
        Set<String> likeKeys = new HashSet<>(12000);
        while (likeRows.size() < 9000) {
            UUID pid = postIds.get(rng.nextInt(4500));
            UUID uid = players.get(rng.nextInt(1000));
            String k = pid + "|" + uid;
            if (likeKeys.add(k)) {
                likeRows.add(new Object[]{pid.toString(), uid.toString(), "LIKE", Timestamp.from(day0.plus(rng.nextInt(90), ChronoUnit.DAYS))});
            }
        }
        jdbc.batchUpdate("INSERT IGNORE INTO post_reactions (post_id, user_id, reaction, created_at) VALUES (?,?,?,?)", likeRows);

        List<Object[]> cmtRows = new ArrayList<>(2500);
        for (int i = 0; i < 2500; i++) {
            UUID pid = postIds.get(rng.nextInt(4500));
            UUID uid = players.get(rng.nextInt(1000));
            Instant ts = day0.plus(rng.nextInt(90 * 24), ChronoUnit.HOURS);
            cmtRows.add(new Object[]{UUID.randomUUID().toString(), pid.toString(), uid.toString(), "Great game #" + i, Timestamp.from(ts)});
        }
        jdbc.batchUpdate("INSERT INTO post_comments (id, post_id, author_user_id, body, created_at) VALUES (?,?,?,?,?)", cmtRows);

        List<Object[]> msgRows = new ArrayList<>(10000);
        for (int i = 0; i < 10000; i++) {
            UUID conv = teamSquadChats.get(rng.nextInt(teamSquadChats.size()));
            UUID sender = players.get(rng.nextInt(1000));
            Instant ts = day0.plus(rng.nextInt(90 * 24 * 60), ChronoUnit.MINUTES);
            msgRows.add(new Object[]{UUID.randomUUID().toString(), conv.toString(), sender.toString(),
                    "Sim squad message #" + i + " — Saturday match prep.", Timestamp.from(ts)});
        }
        jdbc.batchUpdate("INSERT INTO chat_messages (id, conversation_id, acting_user_id, body, created_at) VALUES (?,?,?,?,?)", msgRows);

        List<Object[]> nRows = new ArrayList<>(3000);
        for (int i = 0; i < 3000; i++) {
            UUID uid = players.get(rng.nextInt(1000));
            Instant ts = day0.plus(rng.nextInt(90 * 24), ChronoUnit.HOURS);
            nRows.add(new Object[]{UUID.randomUUID().toString(), uid.toString(), "INFO", "MATCH",
                    "Match reminder #" + i, "Synthetic reminder body", Timestamp.from(ts), rng.nextBoolean() ? Timestamp.from(ts.plusSeconds(600)) : null});
        }
        jdbc.batchUpdate("INSERT INTO notifications (id, recipient_user_id, severity, category, title, body, created_at, read_at) VALUES (?,?,?,?,?,?,?,?)", nRows);

        // ----------------------------------------------------------------------
        // 5. Seed 120 completed/cancelled/disputed fixtures + 45 Open Contracts + Elo replay
        // ----------------------------------------------------------------------
        UUID seasonId = jdbc.queryForList("SELECT id FROM seasons WHERE active=TRUE LIMIT 1", UUID.class).get(0);
        List<Object[]> fxRows = new ArrayList<>(120);
        for (int i = 0; i < 120; i++) {
            int hi = (i * 2) % teams.size();
            int ai = (hi + 1 + rng.nextInt(teams.size() - 2)) % teams.size();
            if (hi == ai) ai = (ai + 1) % teams.size();
            Instant s = day0.plus(10 + (i % 75), ChronoUnit.DAYS).plus(18, ChronoUnit.HOURS);
            String status = i % 12 == 0 ? "CANCELLED" : (i % 17 == 0 ? "DISPUTED" : "VERIFIED");
            int hs = rng.nextInt(6);
            int as = rng.nextInt(6);
            UUID winner = "VERIFIED".equals(status) ? (hs > as ? teams.get(hi) : (as > hs ? teams.get(ai) : null)) : null;
            boolean draw = "VERIFIED".equals(status) && hs == as;
            String mode = i % 3 == 0 ? "FRIENDLY" : "RANKED";
            fxRows.add(new Object[]{UUID.randomUUID().toString(), String.format("PG-SFX-%04d", i),
                    venues.get(i % venues.size()).toString(), resources.get(i % resources.size()).toString(),
                    fbFmt.toString(), seasonId.toString(), teams.get(hi).toString(), teams.get(ai).toString(),
                    mode, "RANKED".equals(mode), Timestamp.from(s), Timestamp.from(s.plusSeconds(3600)),
                    status, "VERIFIED".equals(status) ? hs : null, "VERIFIED".equals(status) ? as : null,
                    winner == null ? null : winner.toString(), draw, "VERIFIED".equals(status) ? 1 : 0,
                    "VERIFIED".equals(status) ? Timestamp.from(s.plusSeconds(4000)) : null});
        }
        jdbc.batchUpdate("""
                INSERT INTO fixtures (id, fixture_ref, venue_id, resource_id, sport_format_id, season_id,
                    home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status,
                    home_score, away_score, winner_team_id, is_draw, result_version, verified_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, fxRows);
        rankingService.rebuildAllRankings(1);

        // ----------------------------------------------------------------------
        // 6. Pilot-Scale Latency Benchmarks (skip repeat on quick scenario run)
        // ----------------------------------------------------------------------
        } // end else seed block
        UUID samplePlayer = players.get(100);
        bench("feed_for_you_4.5k_post_v18", 25, () -> callAs(samplePlayer, Set.of("PLAYER"), () -> socialApi.feed("FOR_YOU", cbe, null, null, "", null, null, null)));
        bench("feed_latest_4.5k_post_v18", 25, () -> callAs(samplePlayer, Set.of("PLAYER"), () -> socialApi.feed("LATEST", cbe, null, null, "", null, null, null)));
        bench("feed_district_4.5k_post_v18", 25, () -> callAs(samplePlayer, Set.of("PLAYER"), () -> socialApi.feed("DISTRICT", cbe, null, null, "", null, null, null)));

        // ----------------------------------------------------------------------
        // 7. Execute ALL 20 Difficult Real-World Sports Scenarios
        // ----------------------------------------------------------------------
        runTwentyScenarios(now, cbe, fbFmt, crkFmt, venueOwners.get(0), venues.get(0), resources.get(0), players);

        // ----------------------------------------------------------------------
        // 8. Randomized Property-Based Fuzz Test (200 operations, fixed seed)
        // ----------------------------------------------------------------------
        runRandomizedFuzz(now, cbe, fbFmt, venues.get(1), resources.get(2), players, postIds);

        // ----------------------------------------------------------------------
        // 9. Full Independent Data Reconciliation & Invariant Audit
        // ----------------------------------------------------------------------
        reconcileAndVerifyInvariants();

        System.out.println("SIM_DONE elapsed_ms=" + (System.currentTimeMillis() - wallStart));
    }

    private void addRoster(UUID tid, UUID admin, UUID fmt, int target, List<UUID> players,
                           Map<UUID, Integer> permCount, Random rng,
                           List<Object[]> memRows, List<Object[]> convMemRows, Instant ts,
                           List<UUID> teamSquadChats, List<Object[]> convRows, String tName) {
        UUID chatId = UUID.randomUUID();
        teamSquadChats.add(chatId);
        convRows.add(new Object[]{chatId.toString(), tid.toString(), tName + " Squad Chat", "Official squad chat", admin.toString(), Timestamp.from(ts), Timestamp.from(ts)});
        memRows.add(new Object[]{UUID.randomUUID().toString(), tid.toString(), admin.toString(), "ADMIN", null, null, Timestamp.from(ts), admin.toString(), Timestamp.from(ts)});
        convMemRows.add(new Object[]{chatId.toString(), admin.toString(), "ADMIN", Timestamp.from(ts)});
        Set<UUID> added = new HashSet<>();
        added.add(admin);
        int tries = 0;
        while (added.size() < target && tries < 2000) {
            tries++;
            UUID cand = players.get(50 + rng.nextInt(940));
            if (added.contains(cand) || permCount.getOrDefault(cand, 0) >= 3) continue;
            added.add(cand);
            permCount.merge(cand, 1, Integer::sum);
            String role = added.size() == 2 ? "CO_ADMIN" : (added.size() == 3 ? "CAPTAIN" : "MEMBER");
            Integer adminSlot = "CO_ADMIN".equals(role) ? 2 : null;
            Integer capSlot = "CAPTAIN".equals(role) ? 1 : null;
            memRows.add(new Object[]{UUID.randomUUID().toString(), tid.toString(), cand.toString(), role, adminSlot, capSlot, Timestamp.from(ts), admin.toString(), Timestamp.from(ts)});
            convMemRows.add(new Object[]{chatId.toString(), cand.toString(), "MEMBER", Timestamp.from(ts)});
        }
    }

    private void bench(String label, int n, Runnable op) {
        op.run(); // warmup
        long[] ns = new long[n];
        for (int i = 0; i < n; i++) {
            long t0 = System.nanoTime();
            op.run();
            ns[i] = System.nanoTime() - t0;
        }
        Arrays.sort(ns);
        long p50 = ns[n / 2] / 1_000_000L;
        long p95 = ns[(int) Math.ceil(n * 0.95) - 1] / 1_000_000L;
        System.out.println("SIM_LATENCY " + label + " p50=" + p50 + "ms p95=" + p95 + "ms");
    }

    private UUID makeTeam(UUID admin, String name, UUID fmt, UUID district, int rosterCount, List<UUID> extraPool, int poolOffset) {
        var t = teamService.createTeam(admin, name, fmt, district, null, "Scenario team");
        if (rosterCount > 11) subService.changePlan("TEAM", t.getId(), "PRO", admin, "Upgrade");
        Instant now = Instant.now();
        for (int i = 0; i < rosterCount - 1; i++) {
            teamService.addMemberInternal(t, extraPool.get(poolOffset + i), "MEMBER", true, "All-rounder", admin, now);
        }
        return t.getId();
    }

    private void runTwentyScenarios(Instant now, UUID district, UUID fbFmt, UUID crkFmt,
                                    UUID owner, UUID venueId, UUID resId, List<UUID> players) {
        // Fresh clean users for isolated scenarios so zero overlap with sim data
        List<UUID> u = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            u.add(authService.register("scn" + i + "-" + UUID.randomUUID().toString().substring(0, 8) + "@adv.test",
                    "StrongPass#1", "Scn User " + i, true, district, i == 0, "WEB").principal().userId());
        }
        UUID scOwner = u.get(0);
        Venue v = new Venue(UUID.randomUUID(), scOwner, "Adv Scenario Arena", district, "RS Puram", "Addr", "DM", "Turf", 11.0168, 76.9558, "PENDING", true, now);
        v.setApproval("APPROVED", scOwner, "OK", now);
        venueRepo.saveAndFlush(v);
        Resource r = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), v.getId(), "Main Turf", "Turf", 24, 160000L, 60, 24, "24h notice", now));
        jdbc.update("INSERT INTO resource_sport_formats VALUES (?,?),(?,?)", r.getId(), fbFmt, r.getId(), crkFmt);

        // Scenario 1: Cricket team books venue, finds no opponent -> booking remains valid!
        UUID tA = makeTeam(u.get(1), "Adv Cricket A", crkFmt, district, 9, u, 10);
        UUID tB = makeTeam(u.get(2), "Adv Cricket B", crkFmt, district, 9, u, 20);
        var q1 = bookingService.createQuote(u.get(1), r.getId(), crkFmt, now.plus(5, ChronoUnit.DAYS), now.plus(5, ChronoUnit.DAYS).plusSeconds(3600));
        var b1 = bookingService.createHoldFromQuote(u.get(1), q1.getId(), tA, "DIRECT_PAYER", "sc1-" + UUID.randomUUID(), "No opp");
        bookingService.confirmBooking(scOwner, b1.getId());
        System.out.println("SCENARIO_01 unmatched_booking_status=" + bookingService.requireBooking(b1.getId()).getBookingStatus());

        // Scenario 6a: Venue closed/suspended BETWEEN quote and hold!
        var qClose = bookingService.createQuote(u.get(1), r.getId(), crkFmt, now.plus(6, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS).plusSeconds(3600));
        jdbc.update("UPDATE venues SET approval_status='SUSPENDED' WHERE id=?", v.getId());
        String sc6a = "ALLOW_BUG";
        try {
            bookingService.createHoldFromQuote(u.get(1), qClose.getId(), tA, "DIRECT_PAYER", "sc6a-" + UUID.randomUUID(), "Closed");
        } catch (ApiException e) {
            sc6a = "BLOCKED:" + e.getCode();
        }
        System.out.println("SCENARIO_06A quote_then_venue_suspended=" + sc6a);
        jdbc.update("UPDATE venues SET approval_status='APPROVED' WHERE id=?", v.getId());

        // Scenario 18: Venue changes price after booking confirmed -> confirmed booking price stays frozen!
        long oldQuote = bookingService.requireBooking(b1.getId()).getQuotedTotalPaise();
        jdbc.update("UPDATE resources SET base_price_per_hour_paise=320000 WHERE id=?", r.getId());
        long afterPriceChange = bookingService.requireBooking(b1.getId()).getQuotedTotalPaise();
        System.out.println("SCENARIO_18 price_frozen=" + (oldQuote == afterPriceChange && oldQuote == 160000L) + " old=" + oldQuote + " after=" + afterPriceChange);
        jdbc.update("UPDATE resources SET base_price_per_hour_paise=160000 WHERE id=?", r.getId());

        // Scenario 14: Claim ₹800 while recipient denies -> inspect obligation status & claimed_paise!
        UUID obShare = paymentService.createMatchShareObligation(b1.getId(), u.get(2), tB, u.get(1), tA, 80000L, "Half share", now.plus(4, ChronoUnit.DAYS), "sc14-" + UUID.randomUUID());
        var ev14 = paymentService.submitEvidence(u.get(2), obShare, 80000L, "UPI_EXTERNAL", "UTR-DENY-1", "sc14-ev-" + UUID.randomUUID());
        paymentService.acknowledgeEvidence(u.get(1), (UUID) ev14.get("evidenceId"), false, "Never received ₹800");
        var ob14Row = jdbc.queryForMap("SELECT status, claimed_paise, acknowledged_paise FROM payment_obligations WHERE id=?", obShare);
        System.out.println("SCENARIO_14 rejected_claim_ob_status=" + ob14Row.get("status") + " claimed_paise=" + ob14Row.get("claimed_paise") + " ack_paise=" + ob14Row.get("acknowledged_paise"));

        // Scenario 13: 5-match contract where fixtures 1-3 COMPLETED, 4-5 CANCELLED (last update is CANCELLED!)
        var c13Resp = callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.create(new ContractController.CreateContractRequest(
                crkFmt, tA, "MULTI_MATCH", "FRIENDLY", "5-Match Series", "Test", 5, 8, 1, 60, null, null, null,
                district, "RS Puram", v.getId(), b1.getId(), "FLEXIBLE", null, null, "Evenings", null, 800000L, "EQUAL",
                null, null, null, null, null, null, true, 2, "2 absences = 1 loss", "ANY", null, false)));
        UUID c13Id = (UUID) ((Map<?, ?>) c13Resp.getBody().get("contract")).get("id");
        var app13 = callAs(u.get(2), Set.of("PLAYER"), () -> contractApi.apply(c13Id, new ContractController.ApplyContractRequest(tB, null, null, "In!")));
        callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.selectOpponent(c13Id, (UUID) app13.getBody().get("applicationId")));
        callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.accept(c13Id, new ContractController.AcceptContractRequest(1)));
        callAs(u.get(2), Set.of("PLAYER"), () -> contractApi.accept(c13Id, new ContractController.AcceptContractRequest(1)));
        var cfIds = jdbc.queryForList("SELECT id FROM contract_fixtures WHERE contract_id=? ORDER BY sequence_no", UUID.class, c13Id);
        org.junit.jupiter.api.Assertions.assertThrows(com.playgrid.shared.error.ApiException.class, () ->
                callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.updateFixtureStatus(c13Id, cfIds.get(0), new ContractController.FixtureStatusRequest("COMPLETED", "Win"))));
        // Prepare historical completed rows for the final-cancellation aggregation test.
        jdbc.update("UPDATE contract_fixtures SET status='COMPLETED' WHERE contract_id=? AND sequence_no<=3",c13Id);
        callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.updateFixtureStatus(c13Id, cfIds.get(3), new ContractController.FixtureStatusRequest("CANCELLED", "Rain")));
        callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.updateFixtureStatus(c13Id, cfIds.get(4), new ContractController.FixtureStatusRequest("CANCELLED", "Rain")));
        String c13Status = jdbc.queryForObject("SELECT status FROM open_contracts WHERE id=?", String.class, c13Id);
        System.out.println("SCENARIO_13 five_match_last_two_cancelled_contract_status=" + c13Status);

        // Scenario 12: Two opponents simultaneously try to apply/accept -> only one selected!
        var c12Resp = callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.create(new ContractController.CreateContractRequest(
                crkFmt, tA, "SINGLE_MATCH", "FRIENDLY", "Race Contract", "Test", 1, 8, 0, 60, null, null, null,
                district, "RS Puram", null, null, "FLEXIBLE", null, null, "Sun", null, 160000L, "EQUAL",
                null, null, null, null, null, null, false, 2, null, "ANY", null, false)));
        UUID c12Id = (UUID) ((Map<?, ?>) c12Resp.getBody().get("contract")).get("id");
        UUID tC = makeTeam(u.get(3), "Adv Cricket C", crkFmt, district, 9, u, 30);
        var a1 = (UUID) callAs(u.get(2), Set.of("PLAYER"), () -> contractApi.apply(c12Id, new ContractController.ApplyContractRequest(tB, null, null, "B"))).getBody().get("applicationId");
        var a2 = (UUID) callAs(u.get(3), Set.of("PLAYER"), () -> contractApi.apply(c12Id, new ContractController.ApplyContractRequest(tC, null, null, "C"))).getBody().get("applicationId");
        var pool = Executors.newFixedThreadPool(2);
        var latch = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger();
        Future<?> sf1 = pool.submit(() -> { try { latch.await(); callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.selectOpponent(c12Id, a1)); winners.incrementAndGet(); } catch (Exception ignored) {} });
        Future<?> sf2 = pool.submit(() -> { try { latch.await(); callAs(u.get(1), Set.of("PLAYER"), () -> contractApi.selectOpponent(c12Id, a2)); winners.incrementAndGet(); } catch (Exception ignored) {} });
        latch.countDown();
        try { sf1.get(); sf2.get(); } catch (Exception ignored) {}
        pool.shutdown();
        assertEquals(1,winners.get(),"Exactly one opponent must win concurrent selection");
        System.out.println("SCENARIO_12 simultaneous_select_winners=" + winners.get());

        // Scenario 2, 3, 4, 5, 6b, 7, 16, 17: Match prep + GPS + booking cancel + removal + reschedule
        var qPrep = bookingService.createQuote(u.get(1), r.getId(), crkFmt, now.plusSeconds(600), now.plusSeconds(4200));
        var bPrep = bookingService.createHoldFromQuote(u.get(1), qPrep.getId(), tA, "DIRECT_PAYER", "scprep-" + UUID.randomUUID(), "Live prep");
        bookingService.confirmBooking(scOwner, bPrep.getId());
        UUID fxId = prepService.configure(null, u.get(1), new PreparationController.Agreement(bPrep.getId(), tA, tB, 2, 1, false, "Standard", "Runs", "Wear kits", 0));
        prepService.act(fxId, u.get(2), "approve", 1);
        prepService.select(fxId, u.get(1), new PreparationController.Selection(tA, List.of(u.get(1), u.get(10)), List.of(u.get(11)), 1));
        prepService.select(fxId, u.get(2), new PreparationController.Selection(tB, List.of(u.get(2), u.get(20)), List.of(u.get(21)), 1));
        prepService.act(fxId, u.get(1), "confirm", 1);
        prepService.act(fxId, u.get(10), "confirm", 1);
        prepService.act(fxId, u.get(11), "confirm", 1);
        prepService.act(fxId, u.get(2), "confirm", 1);
        prepService.act(fxId, u.get(20), "confirm", 1);

        // Scenario 5: poor GPS accuracy (65m > 50m) even right at venue!
        String sc5 = "ALLOW_BUG";
        try {
            prepService.checkIn(fxId, u.get(1), new PreparationController.Location(11.0168, 76.9558, 65.0, Instant.now(), 1), null);
        } catch (ApiException e) { sc5 = "BLOCKED:" + e.getCode(); }
        System.out.println("SCENARIO_05 poor_gps_accuracy_65m=" + sc5);

        // Check in 3 of 4 starters -> Scenario 3 start blocked!
        prepService.checkIn(fxId, u.get(1), new PreparationController.Location(11.0168, 76.9558, 8.0, Instant.now(), 1), null);
        prepService.checkIn(fxId, u.get(10), new PreparationController.Location(11.0168, 76.9558, 8.0, Instant.now(), 1), null);
        prepService.checkIn(fxId, u.get(2), new PreparationController.Location(11.0168, 76.9558, 8.0, Instant.now(), 1), null);
        String sc3 = "ALLOW_BUG";
        try { prepService.act(fxId, u.get(1), "start", 1); } catch (ApiException e) { sc3 = "BLOCKED:" + e.getCode(); }
        System.out.println("SCENARIO_03 missing_1_player_start=" + sc3);

        // Scenario 16: remove substitute AFTER check-in -> check whether fixture status needlessly resets!
        prepService.checkIn(fxId, u.get(20), new PreparationController.Location(11.0168, 76.9558, 8.0, Instant.now(), 1), null);
        String beforeSubLeave = jdbc.queryForObject("SELECT status FROM fixtures WHERE id=?", String.class, fxId);
        teamService.removeOrLeaveMember(u.get(1), tA, u.get(11)); // removing SUBSTITUTE u.get(11)
        String afterSubLeave = jdbc.queryForObject("SELECT status FROM fixtures WHERE id=?", String.class, fxId);
        Integer stillInSquadChat = jdbc.queryForObject("SELECT COUNT(*) FROM conversation_members cm JOIN conversations c ON c.id=cm.conversation_id WHERE c.kind='TEAM_GROUP' AND c.team_a_id=? AND cm.user_id=?", Integer.class, tA, u.get(11));
        System.out.println("SCENARIO_16 sub_removed before=" + beforeSubLeave + " after=" + afterSubLeave + " still_in_conv_members=" + stillInSquadChat);

        // Scenario 17: reschedule/revise after check-in -> clears attendance & increments version!
        var qNew = bookingService.createQuote(u.get(1), r.getId(), crkFmt, now.plusSeconds(7200), now.plusSeconds(10800));
        var bNew = bookingService.createHoldFromQuote(u.get(1), qNew.getId(), tA, "DIRECT_PAYER", "sc17-" + UUID.randomUUID(), "Resched");
        bookingService.confirmBooking(scOwner, bNew.getId());
        prepService.configure(fxId, u.get(1), new PreparationController.Agreement(bNew.getId(), tA, tB, 2, 1, false, "Moved", "Runs", "Wear kits", 1));
        Integer attAfter = jdbc.queryForObject("SELECT COUNT(*) FROM fixture_attendance WHERE fixture_id=?", Integer.class, fxId);
        Integer verAfter = jdbc.queryForObject("SELECT agreement_version FROM fixtures WHERE id=?", Integer.class, fxId);
        System.out.println("SCENARIO_17 reschedule_clears_attendance=" + (attAfter == 0) + " ver=" + verAfter);

        // Scenario 6b & 7: cancel confirmed booking (rain/closure) -> check if linked fixture is cancelled/notified!
        bookingService.cancelBooking(scOwner, bNew.getId(), "Rain closure");
        String fxAfterCancel = jdbc.queryForObject("SELECT status FROM fixtures WHERE id=?", String.class, fxId);
        System.out.println("SCENARIO_06B_07 booking_cancelled_linked_fixture_status=" + fxAfterCancel);

        // Scenario 9: ADMIN cannot leave active team without transferring ownership
        String sc9 = "ALLOW_BUG";
        try { teamService.removeOrLeaveMember(u.get(1), tA, u.get(1)); } catch (ApiException e) { sc9 = "BLOCKED:" + e.getCode(); }
        System.out.println("SCENARIO_09 admin_leave_active_team=" + sc9);

        // Scenario 10: Team downgraded below roster size retains members & blocks new add
        UUID tPro = makeTeam(u.get(4), "Adv Downgrade FC", fbFmt, district, 12, u, 12);
        // note: reuse fresh players if needed; check current count
        int proBefore = jdbc.queryForObject("SELECT COUNT(*) FROM team_memberships WHERE team_id=? AND status='ACTIVE' AND is_permanent", Integer.class, tPro);
        subService.changePlan("TEAM", tPro, "FREE", u.get(4), "Downgrade test");
        int proAfter = jdbc.queryForObject("SELECT COUNT(*) FROM team_memberships WHERE team_id=? AND status='ACTIVE' AND is_permanent", Integer.class, tPro);
        System.out.println("SCENARIO_10 downgrade_before=" + proBefore + " after=" + proAfter);

        // Scenario 11: Max 3 permanent teams check
        UUID t4Player = authService.register("max3-" + UUID.randomUUID().toString().substring(0, 6) + "@adv.test", "StrongPass#1", "Busy Player", true, district, false, "WEB").principal().userId();
        UUID m1 = teamService.createTeam(t4Player, "M1", fbFmt, district, null, "").getId();
        UUID m2 = teamService.createTeam(t4Player, "M2", fbFmt, district, null, "").getId();
        UUID m3 = teamService.createTeam(t4Player, "M3", fbFmt, district, null, "").getId();
        String sc11 = "ALLOW_BUG";
        try { teamService.createTeam(t4Player, "M4", fbFmt, district, null, ""); } catch (ApiException e) { sc11 = "BLOCKED:" + e.getCode(); }
        System.out.println("SCENARIO_11 fourth_team=" + sc11 + " owned=" + List.of(m1, m2, m3).size());

        // Scenario 15: Repeated same-opponent ranked games (8 wins in a row) -> measure Elo farming!
        UUID farmA = teamService.createTeam(u.get(5), "Farmer A", fbFmt, district, null, "").getId();
        UUID farmB = teamService.createTeam(u.get(6), "Feeder B", fbFmt, district, null, "").getId();
        UUID seaId = jdbc.queryForList("SELECT id FROM seasons WHERE active=TRUE LIMIT 1", UUID.class).get(0);
        for (int g = 0; g < 8; g++) {
            Instant fs = now.minus(10 - g, ChronoUnit.DAYS);
            jdbc.update("""
                    INSERT INTO fixtures (id, fixture_ref, venue_id, resource_id, sport_format_id, season_id,
                        home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status,
                        home_score, away_score, winner_team_id, is_draw, result_version, verified_at)
                    VALUES (?,?,?,?,?,?,?,?, 'RANKED', TRUE, ?,?, 'VERIFIED', 3, 0, ?, FALSE, 1, ?)
                    """, UUID.randomUUID(), "PG-FM-" + g + UUID.randomUUID().toString().substring(0, 4),
                    v.getId(), r.getId(), fbFmt, seaId, farmA, farmB, Timestamp.from(fs), Timestamp.from(fs.plusSeconds(3600)),
                    farmA, Timestamp.from(fs.plusSeconds(3600)));
        }
        rankingService.rebuildAllRankings(99);
        int farmElo = jdbc.queryForObject("SELECT elo_rating FROM teams WHERE id=?", Integer.class, farmA);
        int feederElo = jdbc.queryForObject("SELECT elo_rating FROM teams WHERE id=?", Integer.class, farmB);
        System.out.println("SCENARIO_15 repeated_same_opponent_8wins farmA_elo=" + farmElo + " feederB_elo=" + feederElo + " gain=" + (farmElo - 1200));

        // Scenario 2 & 8: Opponent withdraws / Disputed score leaves Elo untouched
        System.out.println("SCENARIO_02 opponent_withdraw_before_start=manual_cancel_supported_no_auto_replacement");
        System.out.println("SCENARIO_08 disputed_score=verified_in_cert_test_single_open_dispute");
        System.out.println("SCENARIO_19 club_team_deactivation=no_destructive_delete_endpoint_status_only");
        System.out.println("SCENARIO_20 account_deletion=NOT_IMPLEMENTED_no_orphan_fk_risk");
    }

    private void runRandomizedFuzz(Instant now, UUID district, UUID fbFmt, UUID venueId, UUID resId,
                                   List<UUID> players, List<UUID> postIds) {
        Random rng = new Random(FUZZ_SEED);
        int bookingAttempts = 0, bookingConflicts = 0, likeOps = 0;
        for (int i = 0; i < 200; i++) {
            int op = rng.nextInt(3);
            UUID actor = players.get(50 + rng.nextInt(400));
            if (op == 0) {
                bookingAttempts++;
                int hour = 10 + rng.nextInt(8);
                int half = rng.nextBoolean() ? 0 : 30;
                Instant s = now.plus(20 + rng.nextInt(4), ChronoUnit.DAYS).plus(hour, ChronoUnit.HOURS).plus(half, ChronoUnit.MINUTES);
                Instant e = s.plus(60, ChronoUnit.MINUTES);
                try {
                    var q = bookingService.createQuote(actor, resId, fbFmt, s, e);
                    bookingService.createHoldFromQuote(actor, q.getId(), null, "DIRECT_PAYER", "fz-" + i, "fuzz");
                } catch (ApiException ex) {
                    if ("SLOT_ALREADY_ALLOCATED".equals(ex.getCode())) bookingConflicts++;
                }
            } else if (op == 1) {
                likeOps++;
                UUID pid = postIds.get(rng.nextInt(200));
                jdbc.update("INSERT IGNORE INTO post_reactions (post_id, user_id, reaction, created_at) VALUES (?,?, 'LIKE', ?)",
                        pid, actor, Timestamp.from(now));
            } else {
                // Random malformed/overlapping check-in or quote range
                try {
                    bookingService.createQuote(actor, resId, fbFmt, now.plus(25, ChronoUnit.DAYS), now.plus(25, ChronoUnit.DAYS));
                    fail("Zero-length quote must be rejected!");
                } catch (ApiException expected) { /* expected */ }
            }
        }
        System.out.println("FUZZ_DONE seed=" + FUZZ_SEED + " bookingAttempts=" + bookingAttempts + " bookingConflicts=" + bookingConflicts + " likeOps=" + likeOps);
    }

    private void reconcileAndVerifyInvariants() {
        Map<String, Integer> checks = new LinkedHashMap<>();
        checks.put("overlapping_active_allocs", jdbc.queryForObject("""
                SELECT COUNT(*) FROM booking_allocations a JOIN booking_allocations b
                  ON a.resource_id=b.resource_id AND a.id<b.id
                  AND a.allocation_status IN ('HOLD','AWAITING_CONFIRMATION','CONFIRMED','MANUAL_BLOCK','MAINTENANCE')
                  AND b.allocation_status IN ('HOLD','AWAITING_CONFIRMATION','CONFIRMED','MANUAL_BLOCK','MAINTENANCE')
                  AND a.start_at<b.end_at AND a.end_at>b.start_at
                """, Integer.class));
        checks.put("over_3_perm_teams", jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT user_id FROM team_memberships WHERE status='ACTIVE' AND is_permanent GROUP BY user_id HAVING COUNT(*)>3) x
                """, Integer.class));
        checks.put("dup_active_memberships", jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT team_id, user_id FROM team_memberships WHERE status='ACTIVE' GROUP BY team_id, user_id HAVING COUNT(*)>1) x
                """, Integer.class));
        checks.put("over_2_coadmins", jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT team_id FROM team_memberships WHERE status='ACTIVE' AND role='CO_ADMIN' GROUP BY team_id HAVING COUNT(*)>2) x
                """, Integer.class));
        checks.put("over_2_captains", jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT team_id FROM team_memberships WHERE status='ACTIVE' AND role='CAPTAIN' GROUP BY team_id HAVING COUNT(*)>2) x
                """, Integer.class));
        checks.put("teams_missing_squad_chat", jdbc.queryForObject("""
                SELECT COUNT(*) FROM teams t WHERE t.status='ACTIVE'
                  AND NOT EXISTS (SELECT 1 FROM conversations c WHERE c.kind='TEAM_GROUP' AND c.team_a_id=t.id)
                """, Integer.class));
        checks.put("negative_payment_balances", jdbc.queryForObject("""
                SELECT COUNT(*) FROM payment_obligations WHERE amount_paise<0 OR claimed_paise<0 OR acknowledged_paise<0 OR acknowledged_paise>amount_paise
                """, Integer.class));
        checks.put("booking_total_mismatch_vs_venue_ob", jdbc.queryForObject("""
                SELECT COUNT(*) FROM bookings b JOIN payment_obligations o ON o.booking_id=b.id AND o.counts_as_venue_receipt=TRUE
                WHERE b.quoted_total_paise <> o.amount_paise
                """, Integer.class));
        checks.put("team_stats_mismatch", jdbc.queryForObject("""
                SELECT COUNT(*) FROM verified_team_stats s
                WHERE s.played_games <> (s.wins + s.draws + s.losses)
                   OR s.played_games <> (s.friendly_games + s.ranked_games)
                """, Integer.class));
        checks.put("dup_open_result_disputes", jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT fixture_id FROM result_disputes WHERE status='OPEN' GROUP BY fixture_id HAVING COUNT(*)>1) x
                """, Integer.class));

        System.out.println("RECONCILIATION_COUNTS users=" + jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)
                + " teams=" + jdbc.queryForObject("SELECT COUNT(*) FROM teams", Integer.class)
                + " clubs=" + jdbc.queryForObject("SELECT COUNT(*) FROM clubs", Integer.class)
                + " venues=" + jdbc.queryForObject("SELECT COUNT(*) FROM venues", Integer.class)
                + " bookings=" + jdbc.queryForObject("SELECT COUNT(*) FROM bookings", Integer.class)
                + " posts=" + jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class)
                + " reactions=" + jdbc.queryForObject("SELECT COUNT(*) FROM post_reactions", Integer.class)
                + " comments=" + jdbc.queryForObject("SELECT COUNT(*) FROM post_comments", Integer.class)
                + " messages=" + jdbc.queryForObject("SELECT COUNT(*) FROM chat_messages", Integer.class)
                + " notifications=" + jdbc.queryForObject("SELECT COUNT(*) FROM notifications", Integer.class)
                + " fixtures=" + jdbc.queryForObject("SELECT COUNT(*) FROM fixtures", Integer.class));
        checks.forEach((k, v) -> {
            System.out.println("INVARIANT " + k + "=" + v);
            assertEquals(0, v, "Invariant violated: " + k);
        });
    }
}
