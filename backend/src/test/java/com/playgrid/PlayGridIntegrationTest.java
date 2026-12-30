package com.playgrid;
import com.playgrid.match.api.PreparationController.*;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.booking.application.BookingService;
import com.playgrid.booking.domain.Booking;
import com.playgrid.court.api.CourtController;
import com.playgrid.court.application.CourtService;
import com.playgrid.discovery.api.TeamSearchController;
import com.playgrid.discovery.application.PreferenceService;
import com.playgrid.discovery.domain.Preferences;
import com.playgrid.identity.application.AuthService;
import com.playgrid.identity.persistence.UserAccountRepository;
import com.playgrid.match.api.MatchController;
import com.playgrid.matchmaking.api.MatchmakingController;
import com.playgrid.messaging.api.MessagingController;
import com.playgrid.monitoring.application.VenueGuardService;
import com.playgrid.monitoring.domain.MonitoringInterfaces;
import com.playgrid.notification.application.OutboxDispatcher;
import com.playgrid.payment.application.PaymentService;
import com.playgrid.series.api.SeriesController;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.AuthPrincipal;
import com.playgrid.social.application.SportPhotos;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.domain.VenueStaff;
import com.playgrid.venue.persistence.ResourceRepository;
import com.playgrid.venue.persistence.VenueRepository;
import com.playgrid.venue.persistence.VenueStaffRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full end-to-end integration test suite against REAL MySQL 9.7.1 (playgrid_test via application-local.yml/.env).
 * Tests Flyway migrations, Hibernate schema validation, auth rotation/reuse detection,
 * 3-team membership limit, roster caps, booking overlap concurrency & triggers, active_member_guard,
 * ₹1,600/₹800 non-double-counting, VenueGuard privacy/dedup/cooldown/revocation/latency,
 * preferences/discovery, court games, proposal side ordering, sport photos, and series strikes/reversal.
 */
@SpringBootTest
@ActiveProfiles("test")
class PlayGridIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private TeamService teamService;
    @Autowired private SubscriptionService subService;
    @Autowired private BookingService bookingService;
    @Autowired private PaymentService paymentService;
    @Autowired private VenueGuardService venueGuard;
    @Autowired private OutboxDispatcher outboxDispatcher;
    @Autowired private PreferenceService preferenceService;
    @Autowired private CourtService courtService;
    @Autowired private TeamSearchController teamSearch;
    @Autowired private MatchmakingController matchmaking;
    @Autowired private MatchController matchController;
    @Autowired private MessagingController messagingController;
    @Autowired private SportPhotos sportPhotos;
    @Autowired private SeriesController seriesController;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DistrictRepository districtRepo;
    @Autowired private SportFormatRepository formatRepo;
    @Autowired private VenueRepository venueRepo;
    @Autowired private VenueStaffRepository staffRepo;
    @Autowired private ResourceRepository resourceRepo;
    @Autowired private UserAccountRepository userRepo;

    private UUID ensureDistrict(String code, String name, double lat, double lon) {
        var existing = districtRepo.findByCode(code);
        if (existing.isPresent()) return existing.get().getId();
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO districts (id, code, name, center_lat, center_lon) VALUES (?, ?, ?, ?, ?)", id, code, name, lat, lon);
        return id;
    }

    private UUID ensureFootball5v5() {
        var existing = formatRepo.findByCode("FOOTBALL_5V5");
        if (existing.isPresent()) return existing.get().getId();
        UUID sportId = UUID.randomUUID();
        UUID fmtId = UUID.randomUUID();
        jdbc.update("INSERT INTO sports (id, code, name) VALUES (?, 'FOOTBALL', 'Football')", sportId);
        jdbc.update("INSERT INTO sport_formats (id, sport_id, code, name, team_based, team_size, min_players_per_side, lineup_limit, expected_duration_min, score_type, draws_allowed, supports_goalkeeper, ranked_eligible, pilot_operational) " +
                "VALUES (?, ?, 'FOOTBALL_5V5', '5v5 Football', TRUE, 5, 5, 11, 60, 'GOALS', TRUE, TRUE, TRUE, TRUE)", fmtId, sportId);
        jdbc.update("INSERT IGNORE INTO subscription_plans (id, code, name, monthly_price_paise, roster_capacity, is_club_plan) VALUES (?, 'FREE', 'Free', 0, 11, FALSE), (?, 'PRO', 'Pro', 49900, 16, FALSE), (?, 'ELITE', 'Elite', 149900, 25, FALSE), (?, 'CLUB', 'Club', 299900, 120, TRUE)",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        return fmtId;
    }

    private UUID ensureBadmintonSingles() {
        var existing = formatRepo.findByCode("BADMINTON_SINGLES");
        if (existing.isPresent()) return existing.get().getId();
        UUID sportId = UUID.randomUUID();
        UUID fmtId = UUID.randomUUID();
        jdbc.update("INSERT IGNORE INTO sports (id, code, name, active) VALUES (?, 'BADMINTON', 'Badminton', TRUE)", sportId);
        UUID actualSportId = jdbc.queryForObject("SELECT id FROM sports WHERE code = 'BADMINTON'", UUID.class);
        jdbc.update("INSERT INTO sport_formats (id, sport_id, code, name, team_based, team_size, min_players_per_side, lineup_limit, expected_duration_min, score_type, draws_allowed, supports_goalkeeper, ranked_eligible, pilot_operational) " +
                "VALUES (?, ?, 'BADMINTON_SINGLES', 'Badminton Singles', FALSE, 1, 1, 1, 45, 'SETS_POINTS', FALSE, FALSE, TRUE, TRUE)", fmtId, actualSportId);
        return fmtId;
    }

    private void runAs(UUID userId, Set<String> roles, Runnable action) {
        var principal = new AuthPrincipal(userId, "test@playgrid.local", "PG-TEST", "Test User", roles);
        var ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        SecurityContextHolder.setContext(ctx);
        try {
            action.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void endToEndAuthTeamsBookingPaymentsAndVenueGuard() throws Exception {
        UUID cbeId = ensureDistrict("COIMBATORE", "Coimbatore", 11.0168, 76.9558);
        UUID fmtId = ensureFootball5v5();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        // 1. Auth registration, rotation & reuse detection
        var regOwnerA = authService.register("ownera." + suffix + "@test.local", "StrongPass#1", "Owner A", true, cbeId, true, "WEB");
        var regOwnerB = authService.register("ownerb." + suffix + "@test.local", "StrongPass#1", "Owner B", true, cbeId, true, "WEB");
        var regDesk = authService.register("desk." + suffix + "@test.local", "StrongPass#1", "Desk Staff", true, cbeId, false, "WEB");
        var regCapA = authService.register("capa." + suffix + "@test.local", "StrongPass#1", "Captain A", true, cbeId, false, "WEB");
        var regCapB = authService.register("capb." + suffix + "@test.local", "StrongPass#1", "Captain B", true, cbeId, false, "WEB");
        var regPlayer = authService.register("player." + suffix + "@test.local", "StrongPass#1", "Solo P", true, cbeId, false, "MOBILE");

        UUID ownerA = regOwnerA.principal().userId();
        UUID ownerB = regOwnerB.principal().userId();
        UUID deskStaff = regDesk.principal().userId();
        UUID capA = regCapA.principal().userId();
        UUID capB = regCapB.principal().userId();
        UUID player = regPlayer.principal().userId();

        // Generic login error & self-assign check
        assertThrows(ApiException.class, () -> authService.login("ownera." + suffix + "@test.local", "wrong", "WEB"));
        assertThrows(ApiException.class, () -> authService.checkSelfAssignable("PLATFORM_ADMIN"));

        // Refresh rotation succeeds once; replaying old refresh token fails & revokes family!
        String oldRefresh = regPlayer.refreshToken();
        var rotated = authService.refresh(oldRefresh, "MOBILE");
        assertNotEquals(oldRefresh, rotated.refreshToken());
        assertThrows(ApiException.class, () -> authService.refresh(oldRefresh, "MOBILE"));
        assertThrows(ApiException.class, () -> authService.refresh(rotated.refreshToken(), "MOBILE"));

        // 2. Permanent 3-team limit & captain transfer revokes former captain
        Team t1 = teamService.createTeam(player, "Team 1 " + suffix, fmtId, cbeId, null, "");
        Team t2 = teamService.createTeam(player, "Team 2 " + suffix, fmtId, cbeId, null, "");
        Team t3 = teamService.createTeam(player, "Team 3 " + suffix, fmtId, cbeId, null, "");
        assertThrows(ApiException.class, () -> teamService.createTeam(player, "Team 4 " + suffix, fmtId, cbeId, null, ""));

        // Guest does NOT consume permanent limit!
        Team teamA = teamService.createTeam(capA, "Kovai A " + suffix, fmtId, cbeId, null, "");
        Team teamB = teamService.createTeam(capB, "Pollachi B " + suffix, fmtId, cbeId, null, "");
        teamService.addMemberInternal(teamA, player, "GUEST", false, "GK", capA, Instant.now());

        // Transfer captaincy immediately revokes former captain's authority
        teamService.addMemberInternal(t1, capA, "MEMBER", true, "MF", player, Instant.now());
        teamService.transferCaptain(player, t1.getId(), capA);
        assertThrows(ApiException.class, () -> teamService.requireCaptain(teamService.requireTeam(t1.getId()), player));

        // 3. Venue, staff permissions & concurrent MySQL booking exclusion test
        Instant now = Instant.now();
        Venue vA = venueRepo.save(new Venue(UUID.randomUUID(), ownerA, "Arena A " + suffix, cbeId, "Peelamedu", "Addr A", "DM", "Synth", 11.02, 77.00, "APPROVED", true, now));
        Venue vB = venueRepo.save(new Venue(UUID.randomUUID(), ownerB, "Arena B " + suffix, cbeId, "Pollachi", "Addr B", "DM", "Synth", 10.66, 77.00, "APPROVED", true, now));
        staffRepo.save(new VenueStaff(vA.getId(), deskStaff, "Desk Only", true, false, false, false, false, ownerA, now.plus(30, ChronoUnit.DAYS), now));
        Resource pitchA = resourceRepo.save(new Resource(UUID.randomUUID(), vA.getId(), "Pitch A", "Turf", 10, 160000L, 60, 24, "Policy", now));

        Instant slotStart = now.plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Instant slotEnd = slotStart.plus(1, ChronoUnit.HOURS);
        var qA = bookingService.createQuote(capA, pitchA.getId(), fmtId, slotStart, slotEnd);
        var qB = bookingService.createQuote(capB, pitchA.getId(), fmtId, slotStart, slotEnd);
        assertEquals(160000L, qA.getTotalPaise()); // ₹1,600.00

        // Fire TWO simultaneous booking hold transactions on the exact same slot in real MySQL!
        ExecutorService exec = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch startGun = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger conflicted = new AtomicInteger();

        Future<?> f1 = exec.submit(() -> {
            ready.countDown();
            try { startGun.await(); bookingService.createHoldFromQuote(capA, qA.getId(), teamA.getId(), "DIRECT_PAYER", "idem-a-" + suffix, null); succeeded.incrementAndGet(); }
            catch (DataIntegrityViolationException | ApiException ex) { conflicted.incrementAndGet(); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        Future<?> f2 = exec.submit(() -> {
            ready.countDown();
            try { startGun.await(); bookingService.createHoldFromQuote(capB, qB.getId(), teamB.getId(), "DIRECT_PAYER", "idem-b-" + suffix, null); succeeded.incrementAndGet(); }
            catch (DataIntegrityViolationException | ApiException ex) { conflicted.incrementAndGet(); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        ready.await();
        startGun.countDown();
        f1.get();
        f2.get();
        exec.shutdown();

        assertEquals(1, succeeded.get(), "Exactly ONE concurrent booking hold must win");
        assertEquals(1, conflicted.get(), "Competing concurrent booking hold must conflict");

        // Idempotency check on a separate adjacent boundary slot [slotEnd, slotEnd+1h) (must NOT conflict with [slotStart, slotEnd)!)
        var qAdj = bookingService.createQuote(capA, pitchA.getId(), fmtId, slotEnd, slotEnd.plus(1, ChronoUnit.HOURS));
        Booking b1 = bookingService.createHoldFromQuote(capA, qAdj.getId(), teamA.getId(), "DIRECT_PAYER", "idem-adj-" + suffix, "Main turf");
        Booking b1Dup = bookingService.createHoldFromQuote(capA, qAdj.getId(), teamA.getId(), "DIRECT_PAYER", "idem-adj-" + suffix, "Retry");
        assertEquals(b1.getId(), b1Dup.getId(), "Idempotency key must return the original booking");

        // 4. ₹1,600 venue receipt vs ₹800 team share settlement (ZERO double-counting!)
        UUID venueObId = jdbc.queryForObject("SELECT id FROM payment_obligations WHERE booking_id = ? AND counts_as_venue_receipt = TRUE", UUID.class, b1.getId());
        var evVenue = paymentService.submitEvidence(capA, venueObId, 160000L, "UPI_EXTERNAL", "UTR-DEMO-1600", "ev-v-" + suffix);
        assertEquals(0L, evVenue.get("acknowledgedPaise"), "Claimed UTR must NOT auto-acknowledge");
        paymentService.acknowledgeEvidence(ownerA, (UUID) evVenue.get("evidenceId"), true, "Cash/UPI verified manually");
        bookingService.confirmBooking(ownerA, b1.getId());

        UUID shareObId = paymentService.createMatchShareObligation(b1.getId(), capB, teamB.getId(), capA, teamA.getId(), 80000L, "Half share ₹800", slotStart, "share-" + suffix);
        var evShare = paymentService.submitEvidence(capB, shareObId, 80000L, "UPI_EXTERNAL", "UTR-DEMO-800", "ev-s-" + suffix);
        paymentService.acknowledgeEvidence(capA, (UUID) evShare.get("evidenceId"), true, "Received ₹800 directly");

        var summary = paymentService.bookingPaymentSummary(capA, b1.getId());
        assertEquals(160000L, summary.get("venueAcknowledgedReceiptPaise"), "Venue receipt MUST remain ₹1,600");
        assertEquals(80000L, summary.get("teamShareSettledPaise"), "Team share settled tracked separately at ₹800");

        // 5. VenueGuard: security isolation, dedup, cooldown, agent revoke, evidence audit, offline/restore & latency!
        var camSim = venueGuard.registerCamera(ownerA, vA.getId(), pitchA.getId(), "Gate & Shed", "CAM-SIM", "SIMULATOR", true);
        UUID camSimId = (UUID) camSim.get("id");
        var camReal = venueGuard.registerCamera(ownerA, vA.getId(), pitchA.getId(), "Future RTSP", "CAM-RTSP", "RTSP", false);
        assertEquals("DETECTOR_UNAVAILABLE", camReal.get("detectorStatus"), "Non-simulated camera without model must truthfully report DETECTOR_UNAVAILABLE");

        var agent = venueGuard.issueAgentToken(ownerA, vA.getId(), camSimId, "Test Edge Agent");
        String rawToken = (String) agent.get("token");
        UUID agentId = (UUID) agent.get("agentId");

        // Benign short observation -> no incident
        var benign = venueGuard.simulateObservation(ownerA, vA.getId(), new MonitoringInterfaces.IngestEventPayload(
                "benign-" + suffix, camSimId, null, "POTENTIAL_ALTERCATION", Instant.now(),
                2, 0.85, null, "SIMULATOR_v1", 1, "Brief tackle", false, false, true, false));
        assertEquals(false, benign.get("incidentCreated"));

        // Sustained alert -> 1 incident + outbox + sample synthetic evidence
        var incRes = venueGuard.ingestFromAgent(rawToken, new MonitoringInterfaces.IngestEventPayload(
                "alert-1-" + suffix, camSimId, null, "AFTER_HOURS_PRESENCE", Instant.now(),
                8, 0.88, "REVIEW", "SIMULATOR_v1", 1, "Sustained closed-hours presence", true, false, true, true));
        assertEquals(true, incRes.get("incidentCreated"));
        UUID incId = (UUID) incRes.get("incidentId");

        // Duplicate externalEventId -> idempotent (no duplicate!)
        var dupRes = venueGuard.ingestFromAgent(rawToken, new MonitoringInterfaces.IngestEventPayload(
                "alert-1-" + suffix, camSimId, null, "AFTER_HOURS_PRESENCE", Instant.now(),
                8, 0.88, "REVIEW", "SIMULATOR_v1", 1, "Duplicate delivery", true, false, true, false));
        assertEquals(true, dupRes.get("duplicate"));
        assertEquals(false, dupRes.get("incidentCreated"));

        // Repeat observation within cooldown -> aggregated into same incident (event_count = 2)
        var repeatRes = venueGuard.ingestFromAgent(rawToken, new MonitoringInterfaces.IngestEventPayload(
                "alert-2-" + suffix, camSimId, null, "AFTER_HOURS_PRESENCE", Instant.now(),
                6, 0.85, "REVIEW", "SIMULATOR_v1", 1, "Continued presence", true, false, true, false));
        assertEquals(false, repeatRes.get("incidentCreated"));
        assertEquals(incId, repeatRes.get("deduplicatedIntoIncidentId"));
        assertEquals(2, repeatRes.get("eventCount"));

        // Drain outbox -> owner receives notification with measured latency_ms!
        int drained = outboxDispatcher.drainBatch(20);
        assertTrue(drained >= 1);
        Integer ownerNotifs = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE recipient_user_id = ? AND category = 'SECURITY_ALERT'", Integer.class, ownerA);
        assertTrue(ownerNotifs != null && ownerNotifs >= 1);
        Long deskNotifs = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE recipient_user_id = ? AND category = 'SECURITY_ALERT'", Long.class, deskStaff);
        assertEquals(0L, deskNotifs, "Ordinary booking staff MUST NOT receive security alerts");

        // Strict cross-tenant / role isolation!
        assertThrows(ApiException.class, () -> venueGuard.listIncidents(ownerB, vA.getId(), null, null), "Other venue owner forbidden");
        assertThrows(ApiException.class, () -> venueGuard.listIncidents(deskStaff, vA.getId(), null, null), "Booking-only staff forbidden");
        assertThrows(ApiException.class, () -> venueGuard.listIncidents(capA, vA.getId(), null, null), "Player/captain forbidden");

        // Incident lifecycle: ACKNOWLEDGE -> RESOLVE(BENIGN)
        venueGuard.transitionIncident(ownerA, vA.getId(), incId, "ACKNOWLEDGED", null, "Checking camera");
        venueGuard.transitionIncident(ownerA, vA.getId(), incId, "RESOLVED", "BENIGN", "Security confirmed cleaning crew");

        // Revoked agent token rejected
        venueGuard.revokeAgent(ownerA, vA.getId(), agentId);
        assertThrows(ApiException.class, () -> venueGuard.ingestFromAgent(rawToken, new MonitoringInterfaces.IngestEventPayload(
                "after-revoke-" + suffix, camSimId, null, "AFTER_HOURS_PRESENCE", Instant.now(),
                8, 0.88, "REVIEW", "SIMULATOR_v1", 1, "After revoke", true, false, true, false)));

        // Camera offline detection -> emits once, restore -> emits once
        venueGuard.recordHeartbeat(
                (String) venueGuard.issueAgentToken(ownerA, vA.getId(), camSimId, "HB Agent").get("token"),
                camSimId, "DEMO");
        jdbc.update("UPDATE cameras SET last_heartbeat_at = ? WHERE id = ?", java.sql.Timestamp.from(Instant.now().minusSeconds(600)), camSimId);
        assertEquals(1, venueGuard.detectStaleCameras());
        assertEquals(0, venueGuard.detectStaleCameras(), "Offline alert must fire once until restored");
    }

    @Test
    void mysqlTriggersGeneratedColumnsAndNewFeaturePaths() throws Exception {
        UUID cbeId = ensureDistrict("COIMBATORE", "Coimbatore", 11.0168, 76.9558);
        UUID f5Id = ensureFootball5v5();
        UUID badSinglesId = ensureBadmintonSingles();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        var regOwner = authService.register("myowner." + suffix + "@test.local", "StrongPass#1", "My Owner", true, cbeId, true, "WEB");
        var regP1 = authService.register("myp1." + suffix + "@test.local", "StrongPass#1", "My Player 1", true, cbeId, false, "WEB");
        var regP2 = authService.register("myp2." + suffix + "@test.local", "StrongPass#1", "My Player 2", true, cbeId, false, "WEB");
        var regMod = authService.register("mymod." + suffix + "@test.local", "StrongPass#1", "My Mod", true, cbeId, false, "WEB");
        UUID owner = regOwner.principal().userId();
        UUID p1 = regP1.principal().userId();
        UUID p2 = regP2.principal().userId();
        UUID mod = regMod.principal().userId();

        // 1. Trigger: user_blocks rejects self-block directly in SQL
        DataAccessException selfBlockEx = assertThrows(DataAccessException.class, () ->
                jdbc.update("INSERT INTO user_blocks (blocker_id, blocked_id, reason) VALUES (?, ?, 'self')", p1, p1));
        assertTrue(String.valueOf(selfBlockEx.getMostSpecificCause()).contains("chk_no_self_block"));

        // 2. Generated unique column: active_member_guard blocks duplicate ACTIVE member but allows LEFT + ACTIVE history
        Team teamA = teamService.createTeam(p1, "MySQL FC " + suffix, f5Id, cbeId, null, "Testing MySQL");
        Team teamB = teamService.createTeam(p2, "Kovai SQL " + suffix, f5Id, cbeId, null, "Testing MySQL");
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("INSERT INTO team_memberships (id, team_id, user_id, role, is_permanent, status) VALUES (?, ?, ?, 'MEMBER', TRUE, 'ACTIVE')",
                        UUID.randomUUID(), teamA.getId(), p1));
        UUID oldMemberId = UUID.randomUUID();
        jdbc.update("INSERT INTO team_memberships (id, team_id, user_id, role, is_permanent, status) VALUES (?, ?, ?, 'MEMBER', TRUE, 'LEFT')",
                oldMemberId, teamA.getId(), p2);
        jdbc.update("INSERT INTO team_memberships (id, team_id, user_id, role, is_permanent, status) VALUES (?, ?, ?, 'MEMBER', TRUE, 'ACTIVE')",
                UUID.randomUUID(), teamA.getId(), p2);
        jdbc.update("DELETE FROM team_memberships WHERE id IN (?, (SELECT id FROM (SELECT id FROM team_memberships WHERE team_id=? AND user_id=? AND status='ACTIVE') x))",
                oldMemberId, teamA.getId(), p2);

        // 3. Triggers: booking_allocations BEFORE INSERT & BEFORE UPDATE reject overlapping active intervals directly in SQL
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Venue venue = venueRepo.save(new Venue(UUID.randomUUID(), owner, "Trigger Arena " + suffix, cbeId, "RS Puram", "Addr", "DM", "Turf", 11.01, 76.95, "APPROVED", true, now));
        Resource pitch = resourceRepo.save(new Resource(UUID.randomUUID(), venue.getId(), "Trigger Pitch", "Turf", 10, 160000L, 60, 24, "Policy", now));
        Instant s1 = now.plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Instant e1 = s1.plus(1, ChronoUnit.HOURS);
        UUID alloc1 = UUID.randomUUID();
        UUID allocAdj = UUID.randomUUID();
        jdbc.update("INSERT INTO booking_allocations (id, resource_id, start_at, end_at, allocation_status) VALUES (?, ?, ?, ?, 'CONFIRMED')",
                alloc1, pitch.getId(), java.sql.Timestamp.from(s1), java.sql.Timestamp.from(e1));
        // Adjacent boundary [e1, e1+1h) must SUCCEED
        jdbc.update("INSERT INTO booking_allocations (id, resource_id, start_at, end_at, allocation_status) VALUES (?, ?, ?, ?, 'CONFIRMED')",
                allocAdj, pitch.getId(), java.sql.Timestamp.from(e1), java.sql.Timestamp.from(e1.plus(1, ChronoUnit.HOURS)));
        // Overlapping INSERT must FAIL via trg_alloc_no_overlap_ins
        DataAccessException overlapInsEx = assertThrows(DataAccessException.class, () ->
                jdbc.update("INSERT INTO booking_allocations (id, resource_id, start_at, end_at, allocation_status) VALUES (?, ?, ?, ?, 'HOLD')",
                        UUID.randomUUID(), pitch.getId(), java.sql.Timestamp.from(s1.plus(30, ChronoUnit.MINUTES)), java.sql.Timestamp.from(e1.plus(30, ChronoUnit.MINUTES))));
        assertTrue(String.valueOf(overlapInsEx.getMostSpecificCause()).contains("ex_no_overlapping_active_allocation"));
        // Overlapping UPDATE must FAIL via trg_alloc_no_overlap_upd
        DataAccessException overlapUpdEx = assertThrows(DataAccessException.class, () ->
                jdbc.update("UPDATE booking_allocations SET start_at = ? WHERE id = ?",
                        java.sql.Timestamp.from(s1.plus(30, ChronoUnit.MINUTES)), allocAdj));
        assertTrue(String.valueOf(overlapUpdEx.getMostSpecificCause()).contains("ex_no_overlapping_active_allocation"));

        // 4. PreferenceService (JSON settings + LocalDate + NOW(6)) & TeamSearchController (LIKE + SqlUuid)
        var badPref = new Preferences.Sport("BADMINTON", Preferences.Experience.INTERMEDIATE, "",
                Preferences.Intent.FRIENDLY, List.of(1, 3, 6), LocalTime.of(18, 0), LocalTime.of(21, 0),
                Preferences.Goal.OPPONENT, Preferences.Mode.SINGLES, 30, 50000L, Preferences.Opponent.ANY, true);
        var footPref = new Preferences.Sport("FOOTBALL", Preferences.Experience.INTERMEDIATE, "MF",
                Preferences.Intent.FRIENDLY, List.of(6), LocalTime.of(18, 0), LocalTime.of(21, 0),
                Preferences.Goal.HAVE, null, 30, 30000L, Preferences.Opponent.ANY, true);
        var savedP1 = preferenceService.save(p1, new Preferences("My", "My Player 1", Preferences.Gender.MALE,
                LocalDate.of(1995, 5, 10), cbeId, "RS Puram", 30, 3, true, 0, List.of(badPref, footPref)));
        assertTrue(savedP1.completed());
        assertEquals(2, savedP1.sports().size());
        var savedP2 = preferenceService.save(p2, new Preferences("My2", "My Player 2", Preferences.Gender.MALE,
                LocalDate.of(1996, 6, 12), cbeId, "Gandhipuram", 30, 3, true, 0, List.of(badPref, footPref)));
        assertEquals(1, savedP2.revision());

        runAs(p1, Set.of("PLAYER"), () -> {
            var picks = teamSearch.search("Kovai SQL " + suffix, "FOOTBALL", cbeId, 30, 0, "", false, 0, 0, "", "", "", "", 0);
            assertEquals(1, picks.size());
            assertEquals(teamB.getId(), picks.get(0).id());
        });

        // 5. CourtService (JSON_EXTRACT discoverable, FOR UPDATE OF g, COALESCE(MIN(attended)), COUNT(DISTINCT home_score, away_score))
        var candidates = courtService.players(p1, "BADMINTON");
        assertTrue(candidates.stream().anyMatch(c -> c.userId().equals(p2)));
        UUID gameId = courtService.create(p1, new CourtController.Invitation(badSinglesId, null, p2, false,
                "RS Puram Court", now.plus(3, ChronoUnit.HOURS), now.plus(4, ChronoUnit.HOURS), 40001L));
        assertEquals("AGREED", courtService.act(p2, gameId, "join", null, 1).get("status"));
        UUID tennis = formatRepo.findByCode("TENNIS_DOUBLES").orElseThrow().getId();
        assertThrows(ApiException.class,()->teamService.createTeam(p1,"No permanent doubles",tennis,cbeId,null,""));
        assertThrows(ApiException.class,()->courtService.create(p1,new CourtController.Invitation(tennis,null,null,true,
                "Court",now.plus(3,ChronoUnit.HOURS),now.plus(5,ChronoUnit.HOURS),40000L)));
        assertNotNull(courtService.create(p1,new CourtController.Invitation(tennis,null,null,true,
                "Court",now.plus(4,ChronoUnit.HOURS),now.plus(5,ChronoUnit.HOURS),40000L)));
        jdbc.update("UPDATE court_games SET start_at = ? WHERE id = ?", java.sql.Timestamp.from(now.minus(1, ChronoUnit.MINUTES)), gameId);
        courtService.act(p1, gameId, "attend", null, null);
        courtService.act(p2, gameId, "attend", null, null);
        assertEquals("AGREED", courtService.act(p1, gameId, "scores", new CourtController.Score(21, 18), null).get("status"));
        assertEquals("VERIFIED", courtService.act(p2, gameId, "scores", new CourtController.Score(21, 18), null).get("status"));
        assertFalse(courtService.record(p1).isEmpty());

        // 6. MatchmakingController proposal participant ordinal ordering (replaces PG jsonb LATERAL)
        var propRes = matchmaking.createProposal(new MatchmakingController.CreateProposalRequest(
                f5Id, venue.getId(), pitch.getId(),
                now.plus(3, ChronoUnit.DAYS).toString(), now.plus(3, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS).toString(),
                1001L, 1,
                List.of(
                        new MatchmakingController.PartyInput("A", List.of(new MatchmakingController.PlayerInput(p1, "P1", 1200, false))),
                        new MatchmakingController.PartyInput("B", List.of(new MatchmakingController.PlayerInput(p2, "P2", 1200, false)))
                )
        ));
        UUID propId = (UUID) propRes.getBody().get("proposalId");
        runAs(p1, Set.of("PLAYER"), () -> {
            var mine = matchmaking.proposals();
            var match = mine.stream().filter(x -> x.id().equals(propId)).findFirst().orElseThrow();
            assertEquals(501L, match.sharePaise(), "First ordinal gets residual paise");
            matchmaking.acceptProposal(propId, new MatchmakingController.AcceptProposalRequest(1));
        });
        runAs(p2, Set.of("PLAYER"), () -> {
            var mine = matchmaking.proposals();
            var match = mine.stream().filter(x -> x.id().equals(propId)).findFirst().orElseThrow();
            assertEquals(500L, match.sharePaise(), "Second ordinal gets base paise");
            matchmaking.declineProposal(propId, new MatchmakingController.AcceptProposalRequest(1));
        });

        // 7. SportPhotos (MEDIUMBLOB write/read/gallery)
        UUID postId = UUID.randomUUID();
        jdbc.update("INSERT INTO posts (id, author_user_id, district_id, state_code, audience, post_type, sport_code, body, created_at, updated_at) VALUES (?, ?, ?, 'TN', 'DISTRICT', 'UPDATE', 'FOOTBALL', 'Photo post', ?, ?)",
                postId, p1, cbeId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "jpeg", baos);
        sportPhotos.attach(p1, postId, teamA.getId(), "DISTRICT", "Tiny test photo", Base64.getEncoder().encodeToString(baos.toByteArray()));
        assertTrue(sportPhotos.read(postId).length > 0);
        assertEquals(1, sportPhotos.gallery(teamA.getId()).size());

        // 8. SeriesController: create, approve, 2 strikes -> 1 admin loss (distinct from played losses), reversal
        var sFix1 = new SeriesController.SeriesFixtureInput(venue.getId(), pitch.getId(),
                now.plus(6, ChronoUnit.DAYS).toString(), now.plus(6, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS).toString(), 160000L);
        var sFix2 = new SeriesController.SeriesFixtureInput(venue.getId(), pitch.getId(),
                now.plus(7, ChronoUnit.DAYS).toString(), now.plus(7, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS).toString(), 160000L);
        UUID[] seriesHolder = new UUID[1];
        runAs(p1, Set.of("PLAYER"), () -> {
            var created = seriesController.create(new SeriesController.CreateSeriesRequest(
                    "SQL Series " + suffix, teamA.getId(), teamB.getId(), "FRIENDLY", 48, 15, "Reschedule on rain", List.of(sFix1, sFix2)));
            seriesHolder[0] = (UUID) created.getBody().get("id");
            seriesController.approve(seriesHolder[0], 1, new SeriesController.ApproveRequest("HOME_CAPTAIN", null, true, "OK"));
        });
        runAs(p2, Set.of("PLAYER"), () -> {
            var res = seriesController.approve(seriesHolder[0], 1, new SeriesController.ApproveRequest("AWAY_CAPTAIN", null, true, "OK"));
            assertEquals("ACTIVE", res.get("seriesStatus"));
        });
        List<UUID> seriesFixIds = jdbc.queryForList("SELECT id FROM fixtures WHERE series_id = ? ORDER BY start_at", UUID.class, seriesHolder[0]);
        runAs(mod, Set.of("PLAYER", "MODERATOR"), () -> {
            var st1 = seriesController.recordStrike(seriesHolder[0], new SeriesController.StrikeRequest(seriesFixIds.get(0), teamB.getId(), "Strike 1"));
            assertEquals(false, st1.getBody().get("administrativeLossTriggered"));
            var st2 = seriesController.recordStrike(seriesHolder[0], new SeriesController.StrikeRequest(seriesFixIds.get(1), teamB.getId(), "Strike 2"));
            assertEquals(true, st2.getBody().get("administrativeLossTriggered"));
            Integer adminLoss = jdbc.queryForObject("SELECT admin_losses FROM verified_team_stats WHERE team_id = ?", Integer.class, teamB.getId());
            Integer playedLoss = jdbc.queryForObject("SELECT losses FROM verified_team_stats WHERE team_id = ?", Integer.class, teamB.getId());
            assertEquals(1, adminLoss);
            assertEquals(0, playedLoss);
            seriesController.reverseStrike(seriesHolder[0], (UUID) st2.getBody().get("strikeId"), new SeriesController.ReverseRequest("Valid weather excuse"));
            assertEquals(0, jdbc.queryForObject("SELECT admin_losses FROM verified_team_stats WHERE team_id = ?", Integer.class, teamB.getId()));
        });
    }

    @Test
    void section17SecurityCapsLifecycleEloAndRetentionMatrix() throws Exception {
        UUID cbeId = ensureDistrict("COIMBATORE", "Coimbatore", 11.0168, 76.9558);
        UUID f5Id = ensureFootball5v5();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        var ownerReg = authService.register("s17owner." + suffix + "@test.local", "StrongPass#1", "S17 Owner", true, cbeId, true, "WEB");
        var capAReg = authService.register("s17capa." + suffix + "@test.local", "StrongPass#1", "S17 Cap A", true, cbeId, false, "WEB");
        var capBReg = authService.register("s17capb." + suffix + "@test.local", "StrongPass#1", "S17 Cap B", true, cbeId, false, "WEB");
        var guestReg = authService.register("s17guest." + suffix + "@test.local", "StrongPass#1", "S17 Guest", true, cbeId, false, "WEB");
        var staffReg = authService.register("s17staff." + suffix + "@test.local", "StrongPass#1", "S17 Staff", true, cbeId, false, "WEB");
        var modReg = authService.register("s17mod." + suffix + "@test.local", "StrongPass#1", "S17 Mod", true, cbeId, false, "WEB");

        UUID owner = ownerReg.principal().userId();
        UUID capA = capAReg.principal().userId();
        UUID capB = capBReg.principal().userId();
        UUID guest = guestReg.principal().userId();
        UUID staff = staffReg.principal().userId();
        UUID mod = modReg.principal().userId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        // 1. Unverified (PENDING) venue cannot be quoted/booked
        Venue pendingVenue = venueRepo.save(new Venue(UUID.randomUUID(), owner, "Pending Arena " + suffix, cbeId, "Peelamedu", "Addr", "DM", "Turf", 11.02, 77.0, "PENDING", true, now));
        Resource pendingPitch = resourceRepo.save(new Resource(UUID.randomUUID(), pendingVenue.getId(), "Pending Pitch", "Turf", 10, 160000L, 60, 24, "Policy", now));
        assertThrows(ApiException.class, () -> bookingService.createQuote(capA, pendingPitch.getId(), f5Id,
                now.plus(2, ChronoUnit.DAYS), now.plus(2, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS)));
        pendingVenue.setApproval("APPROVED", mod, "Approved for test", now);
        venueRepo.saveAndFlush(pendingVenue);

        // 2. Staff grant then revocation immediately blocks security access
        VenueStaff vs = staffRepo.saveAndFlush(new VenueStaff(pendingVenue.getId(), staff, "Sec Officer", true, false, true, false, true, owner, now.plus(10, ChronoUnit.DAYS), now));
        assertTrue(venueGuard.listIncidents(staff, pendingVenue.getId(), "NEW", null).isEmpty());
        vs.revoke(now);
        staffRepo.saveAndFlush(vs);
        assertThrows(ApiException.class, () -> venueGuard.listIncidents(staff, pendingVenue.getId(), null, null));

        // 3. Hold expiry releases slot cleanly + maintenance block conflicts
        Instant sHold = now.plus(4, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        Instant eHold = sHold.plus(1, ChronoUnit.HOURS);
        var qExp = bookingService.createQuote(capA, pendingPitch.getId(), f5Id, sHold, eHold);
        Booking bExp = bookingService.createHoldFromQuote(capA, qExp.getId(), null, "DIRECT_PAYER", "exp-" + suffix, null);
        jdbc.update("UPDATE bookings SET hold_expires_at = ? WHERE id = ?", java.sql.Timestamp.from(now.minusSeconds(10)), bExp.getId());
        assertTrue(bookingService.releaseAllExpiredHolds() >= 1);
        var qRebook = bookingService.createQuote(capB, pendingPitch.getId(), f5Id, sHold, eHold);
        Booking bRebook = bookingService.createHoldFromQuote(capB, qRebook.getId(), null, "CONDITIONAL_SPLIT", "rebook-" + suffix, null);
        assertThrows(ApiException.class, () -> bookingService.confirmBooking(owner, bRebook.getId()), "Conditional split must block confirm without full venue payment");

        // 4. Subscription caps (Free=11 -> Pro=16 -> downgrade blocks #12 without ejecting)
        Team teamA = teamService.createTeam(capA, "Cap Team A " + suffix, f5Id, cbeId, null, "");
        Team teamB = teamService.createTeam(capB, "Cap Team B " + suffix, f5Id, cbeId, null, "");
        for (int i = 2; i <= 11; i++) {
            UUID uid = authService.register("s17m" + i + "." + suffix + "@test.local", "StrongPass#1", "M" + i, true, cbeId, false, "WEB").principal().userId();
            teamService.addMemberInternal(teamA, uid, "MEMBER", true, "MF", capA, now);
        }
        UUID extra12 = authService.register("s17m12." + suffix + "@test.local", "StrongPass#1", "M12", true, cbeId, false, "WEB").principal().userId();
        assertThrows(ApiException.class, () -> teamService.addMemberInternal(teamA, extra12, "MEMBER", true, "DF", capA, now));
        subService.changePlan("TEAM", teamA.getId(), "PRO", capA, "Test upgrade");
        teamService.addMemberInternal(teamA, extra12, "MEMBER", true, "DF", capA, now);
        subService.changePlan("TEAM", teamA.getId(), "FREE", capA, "Test downgrade");
        Long stillActive = jdbc.queryForObject("SELECT COUNT(*) FROM team_memberships WHERE team_id = ? AND status = 'ACTIVE' AND is_permanent = TRUE", Long.class, teamA.getId());
        assertEquals(12L, stillActive, "Downgrade must NEVER eject existing members");
        UUID extra13 = authService.register("s17m13." + suffix + "@test.local", "StrongPass#1", "M13", true, cbeId, false, "WEB").principal().userId();
        assertThrows(ApiException.class, () -> teamService.addMemberInternal(teamA, extra13, "MEMBER", true, "FW", capA, now));

        // 5. Blocked users cannot start PLAYER_DM; guest cannot enter TEAM_GROUP chat
        teamService.addMemberInternal(teamA, guest, "GUEST", false, "GK", capA, now);
        runAs(guest, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                messagingController.createConversation(new MessagingController.CreateConvRequest("TEAM_GROUP", teamA.getId(), null, null, null, null, null, null, null))));
        jdbc.update("INSERT INTO user_blocks (blocker_id, blocked_id, reason) VALUES (?, ?, 'test')", capA, capB);
        runAs(capA, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                messagingController.createConversation(new MessagingController.CreateConvRequest("PLAYER_DM", null, null, capB, "Hi", null, null, null, null))));

        // 6. Fixtures: QR check-in replay blocked, guest blocked from RANKED check-in, score dispute -> moderator resolve -> Elo +12/-12 -> correction without double-counting player stats!
        UUID currentSeason = UUID.randomUUID(), otherSeason = UUID.randomUUID();
        for (UUID season : List.of(currentSeason, otherSeason)) {
            jdbc.update("""
                    INSERT INTO seasons (id,code,name,district_id,sport_format_id,starts_at,ends_at,provisional_min_fixtures)
                    SELECT ?,?,'Season QA',district_id,sport_format_id,UTC_TIMESTAMP()-INTERVAL 1 DAY,UTC_TIMESTAMP()+INTERVAL 1 DAY,1
                    FROM teams WHERE id=?
                    """,season,season.toString(),teamA.getId());
        }
        UUID rankedFix = UUID.randomUUID();
        jdbc.update("INSERT INTO fixtures (id, fixture_ref, venue_id, resource_id, sport_format_id, home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'RANKED', TRUE, ?, ?, 'SCHEDULED', ?, ?)",
                rankedFix, "PG-R-" + suffix, pendingVenue.getId(), pendingPitch.getId(), f5Id, teamA.getId(), teamB.getId(),
                java.sql.Timestamp.from(now.minus(2, ChronoUnit.HOURS)), java.sql.Timestamp.from(now.minus(1, ChronoUnit.HOURS)),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        String[] codeHolder = new String[1];
        jdbc.update("UPDATE fixtures SET season_id=? WHERE id=?",currentSeason,rankedFix);
        runAs(owner, Set.of("PLAYER", "VENUE_OWNER"), () -> codeHolder[0] = (String) matchController.openCheckIn(rankedFix).get("checkInCode"));
        runAs(guest, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                matchController.checkIn(rankedFix, new MatchController.CheckInRequest(teamA.getId(), codeHolder[0], false, null))));
        runAs(capA, Set.of("PLAYER"), () -> {
            matchController.checkIn(rankedFix, new MatchController.CheckInRequest(teamA.getId(), codeHolder[0], false, null));
            assertThrows(ApiException.class, () -> matchController.checkIn(rankedFix, new MatchController.CheckInRequest(teamA.getId(), codeHolder[0], false, null)));
        });
        runAs(extra12, Set.of("PLAYER"), () -> matchController.checkIn(rankedFix,
                new MatchController.CheckInRequest(teamA.getId(), codeHolder[0], false, null)));
        runAs(capB, Set.of("PLAYER"), () -> matchController.checkIn(rankedFix,
                new MatchController.CheckInRequest(teamB.getId(), codeHolder[0], false, null)));
        runAs(capA, Set.of("PLAYER"), () -> {
            assertThrows(ApiException.class, () -> matchController.submitScore(rankedFix,
                    new MatchController.SubmitScoreRequest(teamA.getId(), 3, 1, "One side",List.of(capA))));
            matchController.submitScore(rankedFix, new MatchController.SubmitScoreRequest(teamA.getId(), 3, 1, "A view",List.of(capA,capB)));
        });
        runAs(capB, Set.of("PLAYER"), () -> {
            var res = matchController.submitScore(rankedFix, new MatchController.SubmitScoreRequest(teamB.getId(), 1, 2, "B view",List.of(capA,capB,extra12)));
            assertEquals("DISPUTED", res.get("status"));
        });
        runAs(mod, Set.of("PLAYER", "MODERATOR"), () -> {
            assertThrows(ApiException.class, () -> matchController.moderatorResolve(rankedFix,
                    new MatchController.ResolveScoreRequest(3, 1, "Unresolved participation")));
        });
        runAs(capB, Set.of("PLAYER"), () -> {
            assertThrows(ApiException.class, () -> matchController.submitScore(rankedFix,
                    new MatchController.SubmitScoreRequest(teamB.getId(), 3, 1, "Cannot rewrite",List.of(capA,capB))));
            var review = matchController.submitScore(rankedFix,
                    new MatchController.SubmitScoreRequest(teamB.getId(), 1, 2, "Bench correction",List.of(capB,capA)));
            assertEquals(false, review.get("participantDispute"));
            assertEquals("DISPUTED", review.get("status"));
        });
        runAs(mod, Set.of("PLAYER", "MODERATOR"), () -> {
            var ver = matchController.moderatorResolve(rankedFix, new MatchController.ResolveScoreRequest(3, 1, "Video review confirmed 3-1"));
            assertEquals("VERIFIED", ver.get("status"));
            assertEquals(1212, jdbc.queryForObject("SELECT elo_rating FROM teams WHERE id = ?", Integer.class, teamA.getId()));
            assertEquals(1188, jdbc.queryForObject("SELECT elo_rating FROM teams WHERE id = ?", Integer.class, teamB.getId()));
            String games = "SELECT verified_assigned_games FROM district_standings WHERE team_id=? AND season_id=?";
            assertEquals(1, jdbc.queryForObject(games,Integer.class,teamA.getId(),currentSeason));
            assertEquals(0, jdbc.queryForObject(games,Integer.class,teamA.getId(),otherSeason));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM fixture_participants WHERE fixture_id=? AND user_id=?",Integer.class,rankedFix,extra12));
            // Correct score -> player stats MUST stay appearances=1, wins=1, win_rate_pct=100.0 (NO double-count!)
            matchController.moderatorResolve(rankedFix, new MatchController.ResolveScoreRequest(4, 1, "Corrected final goal"));
            assertEquals(1, jdbc.queryForObject("SELECT appearances FROM verified_player_stats WHERE user_id = ?", Integer.class, capA));
            assertEquals(100.0, jdbc.queryForObject("SELECT win_rate_pct FROM verified_player_stats WHERE user_id = ?", Double.class, capA));
        });

        runAs(capA, Set.of("PLAYER"), () -> {
            var profile = playerApi.overview(capA);
            assertEquals(1, ((List<?>)profile.get("sports")).size());
            assertFalse(((List<?>)profile.get("memberships")).isEmpty());
        });

        // 7. VenueGuard evidence signed link expiry & retention purge
        var cam = venueGuard.registerCamera(owner, pendingVenue.getId(), pendingPitch.getId(), "Gate", "CAM-RET", "SIMULATOR", true);
        UUID camId = (UUID) cam.get("id");
        UUID evId = venueGuard.storeSyntheticEvidence(pendingVenue.getId(), camId, "Retention test", "AFTER_HOURS_PRESENCE");
        assertThrows(ApiException.class, () -> venueGuard.fetchSignedEvidence(evId, now.minusSeconds(60).getEpochSecond(), "bad"));
        jdbc.update("UPDATE evidence_objects SET retention_until = ? WHERE id = ?", java.sql.Timestamp.from(now.minusSeconds(60)), evId);
        assertTrue(venueGuard.purgeExpiredEvidence() >= 1);
        assertThrows(ApiException.class, () -> venueGuard.requestEvidenceLink(owner, pendingVenue.getId(), evId, "After purge"));
    }

    @Autowired private com.playgrid.admin.api.AdminAndOwnerController moderation;
    @Autowired private com.playgrid.team.api.TeamController teamsApi;
    @Autowired private com.playgrid.venue.api.VenueController venueApi;
    @Autowired private com.playgrid.match.application.PreparationService prep;
    @Autowired private com.playgrid.social.api.SocialController social;
    @Autowired private com.playgrid.notification.application.NotificationService notificationService;
    @Autowired private com.playgrid.contract.api.ContractController contractApi;
    @Autowired private com.playgrid.challenge.api.ChallengeController challengeApi;
    @Autowired private com.playgrid.identity.api.PlayerController playerApi;
    @Autowired private com.playgrid.club.api.ClubAndSubscriptionController clubApi;

    @Test
    void cricketPreparationOfficialChatAndFeed() {
        UUID district = ensureDistrict("COIMBATORE","Coimbatore",11.0168,76.9558);
        UUID sport = formatRepo.findByCode("CRICKET_BOX").orElseThrow().getId();
        var now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        var players = new java.util.ArrayList<UUID>();
        for (int i=0;i<18;i++)
            players.add(authService.register(UUID.randomUUID()+"@test.local","PlayGrid_21#","Member "+i,true,district,false,"WEB").principal().userId());
        UUID a=players.get(0), b=players.get(8), owner=players.get(16), sub=players.get(17);
        Team home=teamService.createTeam(a,"City Blues",sport,district,null,"");
        Team away=teamService.createTeam(b,"City Gold",sport,district,null,"");
        UUID h=home.getId(),v=away.getId();
        for (int i=1;i<16;i++) if (i!=8)
            teamService.addMemberInternal(i<8?home:away,players.get(i),"MEMBER",true,null,i<8?a:b,now);
        teamService.addMemberInternal(home,sub,"MEMBER",true,null,a,now);
        teamService.setCoCaptain(a,h,players.get(1),true);
        teamService.setCoCaptain(a,h,players.get(2),true);
        assertThrows(ApiException.class,()->teamService.setCoCaptain(a,h,players.get(3),true));
        // Team admin can ALSO appoint up to 2 captains (separate from 2 co-admins)
        teamService.setTeamRole(a,h,players.get(3),"CAPTAIN");
        teamService.setTeamRole(a,h,players.get(4),"CAPTAIN");
        assertThrows(ApiException.class,()->teamService.setTeamRole(a,h,players.get(5),"CAPTAIN"));
        // Regular member cannot edit team profile; captain & co-admin can!
        runAs(players.get(5),Set.of("PLAYER"),()->assertThrows(ApiException.class,
                ()->teamsApi.update(h,new com.playgrid.team.api.TeamController.UpdateTeamRequest("Hacked",null,null,null,null,null))));
        runAs(players.get(3),Set.of("PLAYER"),()->
                assertEquals("Play loud",teamsApi.update(h,new com.playgrid.team.api.TeamController.UpdateTeamRequest(null,"Bio","Play loud","Oval Ground","Navy & Lime",null)).tagline()));
        // Match mode guard: team-sport FREE_AGENT cannot request RANKED; GROUP requires >= 2 players!
        runAs(a, Set.of("PLAYER"), () -> {
            assertThrows(ApiException.class, () -> matchmaking.createPlayRequest(new MatchmakingController.PlayRequestInput(
                    null, null, sport, "RANKED", now.plusSeconds(86400).toString(), now.plusSeconds(90000).toString(),
                    60, district, null, null, 15.0, 20000L, 1200, null, false, false, 1, 8, "FREE_AGENT")));
            assertThrows(ApiException.class, () -> matchmaking.createPlayRequest(new MatchmakingController.PlayRequestInput(
                    null, null, sport, "FRIENDLY", now.plusSeconds(86400).toString(), now.plusSeconds(90000).toString(),
                    60, district, null, null, 15.0, 20000L, 1200, null, false, false, 1, 8, "GROUP")));
        });
        // Auto squad TEAM_GROUP chat exists right after team creation!
        runAs(a,Set.of("PLAYER"),()->assertTrue(messagingController.myConversations().stream()
                .anyMatch(c->"TEAM_GROUP".equals(c.get("kind")) && h.toString().equals(c.get("teamId")))));
        // Custom GROUP chat creation + wallpaper settings work cleanly!
        UUID[] customGroup = new UUID[1];
        runAs(a,Set.of("PLAYER"),()->{
            var created = messagingController.createConversation(new MessagingController.CreateConvRequest(
                    "GROUP",null,null,null,"Weekend Five","Morning turf squad","NIGHT_PITCH",java.util.List.of(players.get(1),players.get(3)),null));
            customGroup[0] = (UUID) created.getBody().get("id");
            var details = messagingController.updateSettings(customGroup[0],
                    new MessagingController.ChatSettingsRequest("Weekend Crew","Updated desc","WARM_SAND",null,false));
            assertEquals("WARM_SAND", details.get("wallpaper"));
            assertEquals("Weekend Crew", details.get("title"));
        });
        UUID[] chat=new UUID[1];
        runAs(a,Set.of("PLAYER"),()->chat[0]=(UUID)messagingController.createConversation(
                new MessagingController.CreateConvRequest("TEAM_OFFICIAL_DM",h,v,null,null,null,null,null,null)).getBody().get("id"));
        for (UUID u:players.subList(0,3)) runAs(u,Set.of("PLAYER"),()->{
            var input=new MessagingController.SendMessageRequest("Game?",h,UUID.randomUUID(),null);
            messagingController.send(chat[0],input);
            messagingController.send(chat[0],input);
        });
        // Regression: own-team co-admin's official DM messages must NOT count as unread for team admin A!
        runAs(a,Set.of("PLAYER"),()->{
            var mine = messagingController.myConversations().stream().filter(c -> chat[0].equals(c.get("id"))).findFirst().orElseThrow();
            assertEquals(0, mine.get("unread"));
        });
        runAs(b,Set.of("PLAYER"),()->{
            assertEquals(chat[0],messagingController.createConversation(
                    new MessagingController.CreateConvRequest("TEAM_OFFICIAL_DM",v,h,null,null,null,null,null,null)).getBody().get("id"));
            var messages=messagingController.messages(chat[0],null);
            assertEquals(3,messages.size());
            assertEquals(home.getPublicTeamId(),messages.get(0).get("publicTeamId"));
            assertFalse(messages.toString().contains("actingUser"));
            assertFalse(messages.toString().contains(players.get(1).toString()));
            assertFalse(messagingController.myConversations().isEmpty());
            messagingController.preferences(chat[0],new MessagingController.Preferences(true,(UUID)messages.get(2).get("id")));
            assertEquals(0,messagingController.myConversations().get(0).get("unread"));
        });
        UUID report = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO content_reports(id,reporter_user_id,target_type,target_id,reason_code)
                SELECT ?,?,'MESSAGE',id,'CHAT' FROM chat_messages WHERE conversation_id=? LIMIT 1
                """,report,b,chat[0]);
        runAs(b,Set.of("PLAYER"),()->assertThrows(ApiException.class,()->moderation.review(report,
                new com.playgrid.admin.api.AdminAndOwnerController.Review("Review",true))));
        runAs(owner,Set.of("MODERATOR"),()->{
            assertTrue(moderation.adminReports().stream().anyMatch(r->report.equals(r.get("id")) && "Game?".equals(r.get("excerpt"))));
            moderation.review(report,new com.playgrid.admin.api.AdminAndOwnerController.Review("Synthetic review",true));
        });
        teamService.setCoCaptain(a,h,players.get(1),false);
        runAs(players.get(1),Set.of("PLAYER"),()->{
            assertThrows(ApiException.class,()->messagingController.messages(chat[0],null));
            assertThrows(ApiException.class,()->messagingController.send(chat[0],new MessagingController.SendMessageRequest("x",h,null,null)));
        });
        var venue=new Venue(UUID.randomUUID(),owner,"Oval",district,"Area","Addr","DM","Turf",11.02,77.0,"PENDING",true,now);
        venue.setApproval("APPROVED",owner,"Synthetic",now);
        venueRepo.saveAndFlush(venue);
        var pitch=resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(),venue.getId(),"Oval","Grass",20,160000L,60,24,"Policy",now));
        jdbc.update("INSERT INTO resource_sport_formats VALUES(?,?)",pitch.getId(),sport);
        UUID booking=UUID.randomUUID();
        jdbc.update("""
            INSERT INTO bookings(id,booking_ref,venue_id,resource_id,booked_by_user_id,sport_format_id,
            start_at,end_at,booking_status,quoted_total_paise) VALUES(?,?,?,?,?,?,?,?,'CONFIRMED',160000)
            """,booking,booking.toString().substring(0,24),venue.getId(),pitch.getId(),a,sport,
            java.sql.Timestamp.from(now.plusSeconds(600)),java.sql.Timestamp.from(now.plusSeconds(4200)));
        runAs(a,Set.of("PLAYER"),()->{
            assertTrue(teamsApi.myTeams().get(0).canManage());
            assertEquals(9,teamsApi.get(h).activeMembers().size());
            assertFalse(teamsApi.list(district,sport,0,20).items().isEmpty());
            assertFalse(venueApi.discover(district,sport,null,11.02,77.0,2.0).isEmpty());
            assertTrue(matchmaking.recommendOpponents(new MatchmakingController.RecommendRequest(
                h,now.plusSeconds(600).toString(),now.plusSeconds(4200).toString(),10.0,8))
                .stream().anyMatch(c -> c.teamId().equals(v)));
        });
        UUID[] journey = new UUID[3];
        runAs(a,Set.of("PLAYER"),()->{
            journey[0]=(UUID)challengeApi.create(new com.playgrid.challenge.api.ChallengeController.CreateChallengeRequest(
                    h,v,booking,null,now.plusSeconds(600).toString(),now.plusSeconds(4200).toString(),"FRIENDLY",160000L,80000L,"Eight overs",8)).getBody().get("id");
            assertTrue(challengeApi.listOpen(sport,district,"OPEN",80000L,8,now,now.plusSeconds(3600)).stream()
                    .anyMatch(c -> journey[0].equals(c.get("id"))));
        });
        runAs(b,Set.of("PLAYER"),()->{
            var input = new com.playgrid.challenge.api.ChallengeController.ApplyChallengeRequest(v,"Ready");
            journey[1]=(UUID)challengeApi.apply(journey[0],input).getBody().get("applicationId");
            assertThrows(ApiException.class,()->challengeApi.apply(journey[0],input));
        });
        runAs(owner,Set.of("PLAYER"),()->assertTrue(((List<?>)challengeApi.get(journey[0]).get("applications")).isEmpty()));
        runAs(a,Set.of("PLAYER"),()->{
            var accepted = challengeApi.acceptApplication(journey[0],journey[1]);
            journey[2]=UUID.fromString(accepted.get("fixtureId").toString());
            assertFalse(accepted.get("matchShareObligationId").toString().isBlank());
            assertThrows(ApiException.class,()->challengeApi.acceptApplication(journey[0],journey[1]));
            assertThrows(ApiException.class,()->challengeApi.privateFallback(journey[0]));
        });
        assertThrows(ApiException.class,()->prep.configure(journey[2],a,new Agreement(booking,h,v,7,1,true,"8 overs","Runs","Water",0)));
        UUID id=prep.configure(journey[2],a,new Agreement(booking,h,v,8,1,true,"8 overs","Runs","Water",0));
        runAs(a,Set.of("PLAYER"),()->{
            assertEquals(1,matchController.list(id).size());
            assertThrows(ApiException.class,()->matchController.submitScore(id,new MatchController.SubmitScoreRequest(h,7,3,null)));
            assertThrows(ApiException.class,()->matchController.checkIn(id,new MatchController.CheckInRequest(h,"",false,null)));
        });
        prep.act(id,b,"approve",1);
        prep.configure(id,a,new Agreement(booking,h,v,8,1,true,"9 overs","Runs","Water",1));
        assertThrows(ApiException.class,()->prep.act(id,b,"approve",1));
        prep.act(id,b,"approve",2);
        assertThrows(ApiException.class,()->prep.select(id,b,new Selection(h,players.subList(0,8),List.of(),2)));
        assertThrows(ApiException.class,()->prep.select(id,a,new Selection(h,players.subList(0,8),List.of(a),2)));
        prep.select(id,a,new Selection(h,players.subList(0,8),List.of(sub),2));
        prep.select(id,b,new Selection(v,players.subList(8,16),List.of(),2));
        assertEquals(17,jdbc.queryForObject("SELECT COUNT(DISTINCT recipient_user_id) FROM notifications WHERE reference_id=? AND title LIKE '%lineup%'",Integer.class,id));
        for (UUID player:players.subList(0,16)) prep.act(id,player,"confirm",2);
        assertEquals(16,jdbc.queryForObject("SELECT COUNT(DISTINCT recipient_user_id) FROM notifications WHERE reference_id=? AND title='PlayGrid Check-In'",Integer.class,id));
        assertThrows(ApiException.class,()->prep.act(id,a,"start",2));
        assertThrows(ApiException.class,()->prep.checkIn(id,a,new Location(11.5,77.0,5.0,now,2),null));
        assertThrows(ApiException.class,()->prep.checkIn(id,a,new Location(11.02,77.0,95.0,now,2),null));
        assertThrows(ApiException.class,()->prep.checkIn(id,a,new Location(11.02,77.0,2.0,now.minusSeconds(70),2),null));
        assertThrows(ApiException.class,()->prep.checkIn(id,a,null,new Assistance(b,"Override",2)));
        for (UUID player:players.subList(0,15)) prep.checkIn(id,player,new Location(11.02,77.0,8.0,Instant.now(),2),null);
        assertThrows(ApiException.class,()->prep.checkIn(id,a,new Location(11.02,77.0,8.0,Instant.now(),2),null));
        prep.checkIn(id,owner,null,new Assistance(players.get(15),"In person",2));
        assertEquals("READY_TO_START",prep.detail(id,a).get("status"));
        assertFalse(prep.detail(id,b).toString().contains("latitude"));
        prep.act(id,sub,"confirm",2);
        var alternates = new java.util.ArrayList<>(players.subList(0,7));
        alternates.add(sub);
        prep.select(id,a,new Selection(h,alternates,List.of(players.get(7)),2));
        assertThrows(ApiException.class,()->prep.act(id,a,"start",2));
        prep.checkIn(id,sub,new Location(11.02,77.0,6.0,Instant.now(),2),null);
        prep.act(id,a,"start",2);
        assertEquals("IN_PROGRESS",prep.detail(id,b).get("status"));
        var played = new java.util.ArrayList<>(players.subList(0,16));
        played.remove(players.get(7)); // checked in, replaced and never played
        played.add(sub);
        runAs(a,Set.of("PLAYER"),()->{
            assertThrows(ApiException.class,()->matchController.submitScore(id,new MatchController.SubmitScoreRequest(h,48,40,null)));
            assertThrows(ApiException.class,()->matchController.submitScore(id,new MatchController.SubmitScoreRequest(h,48,40,null,List.of(a,b,owner))));
            var scoreReport = new MatchController.SubmitScoreRequest(h,48,40,null,played);
            assertEquals("RESULT_PENDING",matchController.submitScore(id,scoreReport).get("status"));
            assertEquals("RESULT_PENDING",matchController.submitScore(id,scoreReport).get("status"));
            assertThrows(ApiException.class,()->matchController.submitScore(id,new MatchController.SubmitScoreRequest(h,49,40,null,played)));
        });
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM fixture_participants WHERE fixture_id=?",Integer.class,id));
        java.util.Collections.reverse(played);
        runAs(b,Set.of("PLAYER"),()->{
            var scoreReport = new MatchController.SubmitScoreRequest(v,48,40,null,played);
            assertEquals("VERIFIED",matchController.submitScore(id,scoreReport).get("status"));
            assertThrows(ApiException.class,()->matchController.submitScore(id,scoreReport));
        });
        assertEquals(16,jdbc.queryForObject("SELECT COUNT(*) FROM fixture_participants WHERE fixture_id=?",Integer.class,id));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM fixture_participants WHERE user_id=?",Integer.class,players.get(7)));
        assertEquals(1,jdbc.queryForObject("SELECT appearances FROM verified_player_stats WHERE user_id=?",Integer.class,sub));
        UUID future=UUID.randomUUID();
        jdbc.update("""
            INSERT INTO bookings(id,booking_ref,venue_id,resource_id,booked_by_user_id,sport_format_id,
            start_at,end_at,booking_status,quoted_total_paise) VALUES(?,?,?,?,?,?,?,?,'CONFIRMED',160000)
            """,future,future.toString().substring(0,24),venue.getId(),pitch.getId(),a,sport,
            java.sql.Timestamp.from(now.plusSeconds(4200)),java.sql.Timestamp.from(now.plusSeconds(7800)));
        UUID[] offer = new UUID[2];
        runAs(a,Set.of("PLAYER"),()->{
            var proposal=contractApi.create(new com.playgrid.contract.api.ContractController.CreateContractRequest(
                    sport,h,"SINGLE_MATCH","FRIENDLY","Rematch","Same squads",1,8,1,60,"Runs","8 overs",null,
                    district,"Area",null,null,"FLEXIBLE",null,null,null,null,160000L,"EQUAL",null,null,
                    null,null,null,null,false,2,null,"ANY",null,false));
            offer[0]=(UUID)((java.util.Map<?,?>)proposal.getBody().get("contract")).get("id");
        });
        runAs(b,Set.of("PLAYER"),()->offer[1]=(UUID)contractApi.apply(offer[0],
                new com.playgrid.contract.api.ContractController.ApplyContractRequest(v,null,null,null)).getBody().get("applicationId"));
        var v1=new com.playgrid.contract.api.ContractController.AcceptContractRequest(1);
        var v2=new com.playgrid.contract.api.ContractController.AcceptContractRequest(2);
        runAs(a,Set.of("PLAYER"),()->{
            jdbc.update("UPDATE team_memberships SET status='LEFT' WHERE team_id=? AND user_id=?", v, b);
            assertThrows(ApiException.class, () -> contractApi.selectOpponent(offer[0],offer[1]));
            jdbc.update("UPDATE team_memberships SET status='ACTIVE' WHERE team_id=? AND user_id=?", v, b);
            contractApi.selectOpponent(offer[0],offer[1]);
            contractApi.accept(offer[0],v1);
            assertThrows(ApiException.class,()->contractApi.accept(offer[0],v1));
        });
        runAs(b,Set.of("PLAYER"),()->contractApi.accept(offer[0],v1));
        runAs(a,Set.of("PLAYER"),()->{
            var changed=contractApi.confirmVenue(offer[0],new com.playgrid.contract.api.ContractController.ConfirmVenueRequest(future));
            assertEquals(false,changed.get("organizerAccepted"));
            assertEquals(false,changed.get("opponentAccepted"));
            assertThrows(ApiException.class,()->contractApi.accept(offer[0],v1));
            contractApi.accept(offer[0],v2);
        });
        runAs(b,Set.of("PLAYER"),()->{
            contractApi.accept(offer[0],v2);
            assertThrows(ApiException.class,()->contractApi.accept(offer[0],v2));
        });
        UUID linked=jdbc.queryForObject("SELECT fixture_id FROM contract_fixtures WHERE contract_id=?",UUID.class,offer[0]);
        assertEquals("OPPONENT_CONFIRMED",prep.detail(linked,a).get("status"));
        assertThrows(ApiException.class,()->prep.configure(linked,a,new Agreement(future,h,v,7,0,true,null,null,null,2)));
        prep.act(linked,b,"cancel",2);
        assertEquals("CANCELLED",jdbc.queryForObject("SELECT status FROM open_contracts WHERE id=?",String.class,offer[0]));
        runAs(a,Set.of("PLAYER"),()->{
            UUID post=(UUID)social.create(new com.playgrid.social.api.SocialController.CreatePostRequest(
                    h,null,district,"CRICKET","DISTRICT","UPDATE","#innings "+id,null,null,null)).getBody().get("id");
            social.react(post,"like",true);
            assertEquals(1,social.react(post,"like",true).get("likes"));
            social.react(post,"bookmark",true);
            social.react(post,"follow",true);
            social.comment(post,new com.playgrid.social.api.SocialController.CommentRequest("Welcome",null));
            for (String category:List.of("FOR_YOU","FOLLOWING","DISTRICT","SAVED")) {
                var page=social.feed(category,null,null,"CRICKET",id.toString(),null,null,null);
                assertEquals(1,page.size());
                assertEquals(true,page.get(0).get("saved"));
                assertEquals(1L,page.get(0).get("comments"));
                assertTrue(social.feed(category,null,null,null,id.toString(),post,null,null).isEmpty());
            }
            assertEquals(1,social.comments(post).size());
            // Tied timestamps exercise the UUID tiebreaker independently of recommendation rank.
            for (int i=0;i<24;i++) jdbc.update("""
                    INSERT INTO posts(id,author_user_id,sport_code,district_id,state_code,audience,post_type,body,created_at)
                    VALUES(?,?,?,?,'TN','DISTRICT','UPDATE',?,?)
                    """,UUID.randomUUID(),b,i%2==0?"FOOTBALL":"CRICKET",district,"#page "+id,java.sql.Timestamp.from(now));
            var first=social.feed("FOR_YOU",null,null,null,id.toString(),null,null,null);
            assertEquals(20,first.size());
            var second=social.feed("FOR_YOU",null,null,null,id.toString(),(UUID)first.get(19).get("cursor"),null,null);
            assertEquals(5,second.size());
            assertEquals(25,java.util.stream.Stream.concat(first.stream(),second.stream()).map(p->p.get("id")).distinct().count());
            // Regression: markAllRead clears all unread notifications for the acting user only
            assertTrue(notificationService.markAllRead(a) >= 0);
            assertTrue(notificationService.inboxForUser(a, true, 50).isEmpty());
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void playGrid3ContractsProfilesClubsAndSports() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID cricketFmt = formatRepo.findByCode("CRICKET_BOX").orElseThrow().getId();
        UUID footballFmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        assertEquals("Cricket", formatRepo.findByCode("CRICKET_BOX").orElseThrow().getName());
        assertEquals("Football", formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getName());
        assertTrue(formatRepo.findByCode("TABLE_TENNIS_SINGLES").isPresent());

        UUID org = authService.register(UUID.randomUUID() + "@pg3.local", "PlayGrid_21#", "Org Captain", true, district, false, "WEB").principal().userId();
        UUID opp = authService.register(UUID.randomUUID() + "@pg3.local", "PlayGrid_21#", "Opp Captain", true, district, false, "WEB").principal().userId();
        UUID outsider = authService.register(UUID.randomUUID() + "@pg3.local", "PlayGrid_21#", "Outsider", true, district, false, "WEB").principal().userId();
        UUID mod = authService.register(UUID.randomUUID() + "@pg3.local", "PlayGrid_21#", "Mod User", true, district, false, "WEB").principal().userId();

        Team tOrg = teamService.createTeam(org, "Kovai Eleven", cricketFmt, district, null, "");
        Team tOpp = teamService.createTeam(opp, "Pollachi XI", cricketFmt, district, null, "");

        // 1. Player profile username uniqueness + lookingForTeam discovery filter
        String uname = "p_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        runAs(outsider, Set.of("PLAYER"), () -> {
            playerApi.updateMyProfile(new com.playgrid.identity.api.PlayerController.UpdateProfileRequest(
                    "Outsider Pro", uname, "Looking for weekend cricket", district, "CRICKET", "Bowler",
                    "INTERMEDIATE", "Weekends", "Available This Weekend", 7, "Right",
                    true, true, true, "PUBLIC", null, null, true, true, "RS Puram", null,
                    null, null, null, null, null, null, null));
            assertTrue(playerApi.search(district, true, true, true, "CRICKET", null, uname, 0, 10)
                    .items().stream().anyMatch(p -> outsider.equals(p.userId())));
        });
        runAs(opp, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                playerApi.updateMyProfile(new com.playgrid.identity.api.PlayerController.UpdateProfileRequest(
                        null, uname, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, null, null))));

        jdbc.update("UPDATE player_profiles SET profile_visibility='PRIVATE', notification_prefs_json='{}', avatar_jpeg=?, cover_jpeg=? WHERE user_id=?",new byte[]{1},new byte[]{2},outsider);
        runAs(opp,Set.of("PLAYER"),()->{
            assertThrows(ApiException.class,()->playerApi.getProfile(outsider));
            assertThrows(ApiException.class,()->playerApi.overview(outsider));
            assertThrows(ApiException.class,()->playerApi.getPhoto(outsider));
            assertThrows(ApiException.class,()->playerApi.getCover(outsider));
        });
        runAs(outsider,Set.of("PLAYER"),()->assertNotNull(playerApi.getPhoto(outsider).getBody()));
        jdbc.update("UPDATE player_profiles SET profile_visibility='PLAYERS_ONLY' WHERE user_id=?",outsider);
        assertThrows(ApiException.class,()->playerApi.getProfile(outsider));
        runAs(opp,Set.of("PLAYER"),()->assertNull(playerApi.getProfile(outsider).notificationPrefsJson()));
        jdbc.update("UPDATE player_profiles SET profile_visibility='PUBLIC' WHERE user_id=?",outsider);

        // 2. Series BOLA guard: outsider cannot see other teams' series
        runAs(outsider, Set.of("PLAYER"), () -> assertTrue(seriesController.listMine().isEmpty()));

        // 3. Open Contract Marketplace: 5-match Cricket contract lifecycle + version invalidation + independent fixture cancel + no-show dispute
        UUID[] cid = new UUID[1];
        UUID[] appId = new UUID[1];
        UUID[] firstFixId = new UUID[1];
        runAs(org, Set.of("PLAYER"), () -> {
            var created = contractApi.create(new com.playgrid.contract.api.ContractController.CreateContractRequest(
                    cricketFmt, tOrg.getId(), "MULTI_MATCH", "FRIENDLY", "5-Match Cricket Series",
                    "Evening turf series", 5, 8, 2, 90, "10 overs", "Fair play", "Bring own ball",
                    district, "Gandhipuram", null, null, "FLEXIBLE", null, null, "Sat 6 PM IST", null,
                    800000L, "EQUAL", null, null, "Pay venue directly", null, null, null,
                    true, 2, "Agreed 2-strike rule", "INTERMEDIATE", null, false)).getBody();
            var contract = (java.util.Map<String, Object>) created.get("contract");
            cid[0] = (UUID) contract.get("id");
            assertEquals("OPEN", contract.get("status"));
            var fixtures = (java.util.List<java.util.Map<String, Object>>) created.get("fixtures");
            assertEquals(5, fixtures.size());
            firstFixId[0] = (UUID) fixtures.get(0).get("id");
        });
        runAs(opp, Set.of("PLAYER"), () -> {
            var app = contractApi.apply(cid[0], new com.playgrid.contract.api.ContractController.ApplyContractRequest(
                    tOpp.getId(), 350000L, "Sunday works better", "Keen to play!")).getBody();
            appId[0] = (UUID) app.get("applicationId");
            assertEquals("NEGOTIATING", app.get("status"));
        });
        runAs(org, Set.of("PLAYER"), () -> {
            var sel = contractApi.selectOpponent(cid[0], appId[0]);
            assertEquals("AWAITING_ACCEPTANCE", ((java.util.Map<String, Object>) sel.get("contract")).get("status"));
            contractApi.accept(cid[0], new com.playgrid.contract.api.ContractController.AcceptContractRequest(1));
        });
        // Material revision v2 invalidates prior organizer acceptance!
        runAs(opp, Set.of("PLAYER"), () -> {
            var rev = contractApi.revise(cid[0], new com.playgrid.contract.api.ContractController.ReviseContractRequest(
                    "Adjusted split to 3.5k", 750000L, "CUSTOM", 400000L, 350000L, 5, 8, "Sun 6 PM IST", "10 overs"));
            assertFalse((Boolean) rev.get("organizerAccepted"));
            assertThrows(ApiException.class, () ->
                    contractApi.accept(cid[0], new com.playgrid.contract.api.ContractController.AcceptContractRequest(1)));
            contractApi.accept(cid[0], new com.playgrid.contract.api.ContractController.AcceptContractRequest(2));
        });
        runAs(org, Set.of("PLAYER"), () -> {
            var done = contractApi.accept(cid[0], new com.playgrid.contract.api.ContractController.AcceptContractRequest(2));
            assertEquals("AWAITING_VENUE_CONFIRMATION", ((java.util.Map<String, Object>) done.get("contract")).get("status"));
            // Cancel fixture #1 independently: contract itself stays open/awaiting venue, NOT cancelled!
            var afterFx = contractApi.updateFixtureStatus(cid[0], firstFixId[0],
                    new com.playgrid.contract.api.ContractController.FixtureStatusRequest("CANCELLED", "Rainout"));
            assertNotEquals("CANCELLED", ((java.util.Map<String, Object>) afterFx.get("contract")).get("status"));
        });

        // 4. Club distinct member count + announcement authorization isolation
        UUID[] clubId = new UUID[1];
        runAs(org, Set.of("PLAYER"), () -> {
            var club = clubApi.createClub(new com.playgrid.club.api.ClubAndSubscriptionController.CreateClubRequest(
                    "Kovai Sports Club", district, "Multi-sport club", 10)).getBody();
            clubId[0] = club.id();
            Team c1 = teamService.createTeam(org, "Club Cricket", cricketFmt, district, clubId[0], "");
            Team c2 = teamService.createTeam(org, "Club Football", footballFmt, district, clubId[0], "");
            assertNotNull(c1);
            assertNotNull(c2);
            var details = clubApi.clubDetails(clubId[0]);
            // Same player org is in BOTH child teams — must count ONCE!
            assertEquals(1, ((com.playgrid.club.api.ClubAndSubscriptionController.ClubDto) details.get("club")).distinctActivePlayers());
            assertEquals(201, clubApi.postAnnouncement(clubId[0],
                    new com.playgrid.club.api.ClubAndSubscriptionController.AnnouncementRequest("Trial Day", "Saturday 7 AM")).getStatusCode().value());
        });
        runAs(outsider, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                clubApi.postAnnouncement(clubId[0],
                        new com.playgrid.club.api.ClubAndSubscriptionController.AnnouncementRequest("Spam", "No access"))));
        assertNotNull(mod);
    }
}
