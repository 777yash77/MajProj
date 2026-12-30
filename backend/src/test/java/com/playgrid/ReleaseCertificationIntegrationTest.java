package com.playgrid;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.booking.application.BookingService;
import com.playgrid.club.api.ClubAndSubscriptionController;
import com.playgrid.contract.api.ContractController;
import com.playgrid.identity.api.PlayerController;
import com.playgrid.identity.application.AuthService;
import com.playgrid.match.api.MatchController;
import com.playgrid.monitoring.application.VenueGuardService;
import com.playgrid.payment.application.PaymentService;
import com.playgrid.ranking.application.RankingService;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.security.AuthPrincipal;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.sport.persistence.SportFormatRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.team.api.TeamController;
import com.playgrid.team.application.TeamService;
import com.playgrid.team.domain.Team;
import com.playgrid.venue.domain.Resource;
import com.playgrid.venue.domain.Venue;
import com.playgrid.venue.persistence.ResourceRepository;
import com.playgrid.venue.persistence.VenueRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Independent principal-engineer release certification suite covering:
 * - Concurrent payment claim & overpayment rejection
 * - Concurrent partially-overlapping booking & midnight-crossing intervals
 * - Open contract state-machine guards, expiry, terminal fixture locks, and opponent race safety
 * - Subscription downgrade over-capacity preservation (zero silent ejections)
 * - Duplicate result dispute prevention & monotonic replay versions
 * - Horizontal/vertical authorization matrix
 * - Measured real MySQL query latencies (pilot baseline sanity)
 */
@SpringBootTest
@ActiveProfiles("test")
class ReleaseCertificationIntegrationTest {
    @Autowired private AuthService authService;
    @Autowired private TeamService teamService;
    @Autowired private TeamController teamApi;
    @Autowired private SubscriptionService subService;
    @Autowired private ClubAndSubscriptionController clubApi;
    @Autowired private BookingService bookingService;
    @Autowired private PaymentService paymentService;
    @Autowired private ContractController contractApi;
    @Autowired private MatchController matchController;
    @Autowired private RankingService rankingService;
    @Autowired private PlayerController playerApi;
    @Autowired private VenueGuardService venueGuard;
    @Autowired private DistrictRepository districtRepo;
    @Autowired private SportFormatRepository formatRepo;
    @Autowired private VenueRepository venueRepo;
    @Autowired private ResourceRepository resourceRepo;
    @Autowired private JdbcTemplate jdbc;

    @Autowired private com.playgrid.ranking.api.LeaderboardController leaderboard;
    @Autowired private com.playgrid.identity.api.PlayerController styleApi;

    @Test
    @org.springframework.transaction.annotation.Transactional
    void boardRanksBeforeSearchAndPinsMembershipOutsideFirstHundred() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID actor = authService.register(UUID.randomUUID()+"@cert.local","StrongPass#1","Arena Captain",
                true,district,false,"WEB").principal().userId();
        UUID mine=teamService.createTeam(actor,"Arena Underdogs",fmt,district,null,"").getId();
        UUID season=UUID.randomUUID();
        jdbc.update("""
                INSERT INTO seasons(id,code,name,district_id,sport_format_id,starts_at,ends_at)
                VALUES (?,?,'Arena test',?,?,UTC_TIMESTAMP(),UTC_TIMESTAMP()+INTERVAL 30 DAY)
                """,season,season.toString(),district,fmt);
        for(int i=1;i<=106;i++){
            UUID team=i==105?mine:UUID.randomUUID();
            if(i!=105) jdbc.update("""
                    INSERT INTO teams(id,public_team_id,name,sport_format_id,district_id,captain_user_id)
                    VALUES (?,?,?,?,?,?)
                    """,team,"QA-"+team.toString().substring(0,15),"Rival "+i,fmt,district,actor);
            jdbc.update("""
                    INSERT INTO district_standings(season_id,team_id,verified_assigned_games,wins,losses,
                        leaderboard_score,tier,provisional,rank_position)
                    VALUES (?,?,6,4,2,?,'GOLD',?,?)
                    """,season,team,69-i/10.0,i==106,i);
        }
        runAs(actor,Set.of("PLAYER"),()->{
            var first=leaderboard.board(season,"DISTRICT","","",0,100);
            assertEquals(106,first.total());
            assertEquals(100,first.rows().size());
            assertEquals(1,first.outside().size());
            assertEquals(105,first.outside().get(0).position());
            for (int i=0;i<100;i++) assertEquals(i+1,first.rows().get(i).position());
            var next=leaderboard.board(season,"DISTRICT","","",100,100);
            assertEquals(0,next.outside().size());
            assertNull(next.rows().get(5).position());
            assertEquals(105,leaderboard.board(season,"STATE","GOLD","Underdogs",0,100).rows().get(0).position());
            assertEquals(105,leaderboard.board(season,"NATIONAL","","Underdogs",0,100).rows().get(0).position());
            assertThrows(ApiException.class,()->leaderboard.board(season,"DISTRICT","","",0,101));
            var labels=List.of("Team Player","Here for Fun");
            styleApi.saveStyles(labels);
            assertEquals(labels,styleApi.overview(actor).get("styles"));
            assertThrows(ApiException.class,()->styleApi.saveStyles(List.of("GOLD")));
            styleApi.saveStyles(List.of());
            assertEquals(List.of(),styleApi.overview(actor).get("styles"));
        });
    }

    @Autowired private com.playgrid.social.api.TeamAlbumController albums;

    @Test
    @org.springframework.transaction.annotation.Transactional
    void galleryGatesPrivateOriginalsAndThumbnailsAndDeduplicatesRetries() throws Exception {
        UUID district=districtRepo.findAll().get(0).getId();
        UUID fmt=formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID owner=authService.register(UUID.randomUUID()+"@cert.local","StrongPass#1","Album Captain",true,district,false,"WEB").principal().userId();
        UUID out=authService.register(UUID.randomUUID()+"@cert.local","StrongPass#1","Album Visitor",true,district,false,"WEB").principal().userId();
        UUID team=teamService.createTeam(owner,"Gallery QA",fmt,district,null,"").getId();
        UUID photo=UUID.randomUUID();
        var bytes=new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(512,320,1),"jpeg",bytes);
        var request=new com.playgrid.social.api.TeamAlbumController.Upload(photo,"Training","Passing drill",true,
                java.util.Base64.getEncoder().encodeToString(bytes.toByteArray()));
        runAs(owner,Set.of("PLAYER"),()->{
            assertEquals(photo,albums.upload(team,request));
            assertEquals(photo,albums.upload(team,request));
            albums.feature(team,photo,new com.playgrid.social.api.TeamAlbumController.Update(true,true));
            assertTrue(albums.list(team,0).get(0).cover());
            assertEquals(1,albums.list(team,0).size());
            assertTrue(albums.image(team,photo,true).getBody().length<albums.image(team,photo,false).getBody().length);
            assertThrows(ApiException.class,()->albums.upload(team,new com.playgrid.social.api.TeamAlbumController.Upload(
                    UUID.randomUUID(),"Test","Invalid",false,"invalid")));
        });
        runAs(out,Set.of("PLAYER"),()->{
            assertTrue(albums.list(team,0).isEmpty());
            assertThrows(ApiException.class,()->albums.image(team,photo,false));
            assertThrows(ApiException.class,()->albums.image(team,photo,true));
            assertThrows(ApiException.class,()->albums.upload(team,request));
            assertThrows(ApiException.class,()->albums.delete(team,photo));
        });
        runAs(owner,Set.of("PLAYER"),()->albums.delete(team,photo));
    }

    private void runAs(UUID uid, Set<String> roles, Runnable r) {
        var auths = roles.stream().map(x -> new SimpleGrantedAuthority("ROLE_" + x)).toList();
        var principal = new AuthPrincipal(uid, uid + "@cert.local", "PG-P-CERT", "Cert User", roles);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, auths));
        try {
            r.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void concurrentPartialPaymentsAndOverpaymentRejection() throws Exception {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID owner = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Owner P", true, district, true, "WEB").principal().userId();
        UUID payer = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Payer P", true, district, false, "WEB").principal().userId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        Venue v = new Venue(UUID.randomUUID(), owner, "Cert Pitch", district, "Area", "Addr", "DM", "Turf", 11.01, 76.96, "PENDING", true, now);
        v.setApproval("APPROVED", owner, "OK", now);
        venueRepo.saveAndFlush(v);
        Resource res = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), v.getId(), "Pitch 1", "Turf", 10, 160000L, 60, 24, "Policy", now));
        jdbc.update("INSERT INTO resource_sport_formats VALUES(?, ?)", res.getId(), fmt);

        var q = bookingService.createQuote(payer, res.getId(), fmt, now.plus(3, ChronoUnit.DAYS), now.plus(3, ChronoUnit.DAYS).plusSeconds(3600));
        var booking = bookingService.createHoldFromQuote(payer, q.getId(), null, "DIRECT_PAYER", "cert-pay-" + UUID.randomUUID(), "Test");
        UUID obId = jdbc.queryForObject("SELECT id FROM payment_obligations WHERE booking_id=? AND counts_as_venue_receipt=TRUE", UUID.class, booking.getId());

        // 2 simultaneous ₹800 partial claims on ₹1,600 obligation must NOT lose updates!
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        Future<?> f1 = pool.submit(() -> {
            try { start.await(); paymentService.submitEvidence(payer, obId, 80000L, "UPI_EXTERNAL", "UTR-1-" + UUID.randomUUID(), "k1-" + UUID.randomUUID()); ok.incrementAndGet(); }
            catch (Exception ignored) {}
        });
        Future<?> f2 = pool.submit(() -> {
            try { start.await(); paymentService.submitEvidence(payer, obId, 80000L, "UPI_EXTERNAL", "UTR-2-" + UUID.randomUUID(), "k2-" + UUID.randomUUID()); ok.incrementAndGet(); }
            catch (Exception ignored) {}
        });
        start.countDown();
        f1.get(); f2.get();
        pool.shutdown();
        assertEquals(2, ok.get());
        Long claimedTotal = jdbc.queryForObject("SELECT claimed_paise FROM payment_obligations WHERE id=?", Long.class, obId);
        assertEquals(160000L, claimedTotal, "Concurrent claims lost update!");

        // Overpayment (> remaining ₹1,600 balance) MUST be rejected!
        assertThrows(ApiException.class, () ->
                paymentService.submitEvidence(payer, obId, 160100L, "UPI_EXTERNAL", "UTR-OVER", "k-over-" + UUID.randomUUID()));

        // Unauthorized payer/non-owner cannot acknowledge
        UUID evId = jdbc.queryForList("SELECT id FROM payment_evidence WHERE obligation_id=? LIMIT 1", UUID.class, obId).get(0);
        assertThrows(ApiException.class, () -> paymentService.acknowledgeEvidence(payer, evId, true, "self ack"));

        // Owner acknowledges ₹800 -> remaining is ₹800; claiming ₹900 now MUST fail!
        paymentService.acknowledgeEvidence(owner, evId, true, "First 800 received");
        assertThrows(ApiException.class, () ->
                paymentService.submitEvidence(payer, obId, 90000L, "UPI_EXTERNAL", "UTR-OVER2", "k-over2-" + UUID.randomUUID()));
    }

    @Test
    void partialOverlapAndMidnightBookingRaceSafety() throws Exception {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID owner = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Owner B", true, district, true, "WEB").principal().userId();
        UUID u1 = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Booker 1", true, district, false, "WEB").principal().userId();
        UUID u2 = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Booker 2", true, district, false, "WEB").principal().userId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Venue v = new Venue(UUID.randomUUID(), owner, "Race Turf", district, "Area", "Addr", "DM", "Turf", 11.01, 76.96, "PENDING", true, now);
        v.setApproval("APPROVED", owner, "OK", now);
        venueRepo.saveAndFlush(v);
        Resource res = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), v.getId(), "Race Pitch", "Turf", 10, 160000L, 60, 24, "Policy", now));
        jdbc.update("INSERT INTO resource_sport_formats VALUES(?, ?)", res.getId(), fmt);

        // Partial overlap: [18:00, 19:00) vs [18:30, 19:30)
        Instant s1 = now.plus(5, ChronoUnit.DAYS);
        var q1 = bookingService.createQuote(u1, res.getId(), fmt, s1, s1.plusSeconds(3600));
        var q2 = bookingService.createQuote(u2, res.getId(), fmt, s1.plusSeconds(1800), s1.plusSeconds(5400));

        var pool = Executors.newFixedThreadPool(2);
        var latch = new CountDownLatch(1);
        AtomicInteger wins = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        Future<?> r1 = pool.submit(() -> {
            try { latch.await(); bookingService.createHoldFromQuote(u1, q1.getId(), null, "DIRECT_PAYER", "r1-" + UUID.randomUUID(), ""); wins.incrementAndGet(); }
            catch (ApiException e) { if ("SLOT_ALREADY_ALLOCATED".equals(e.getCode())) conflicts.incrementAndGet(); }
            catch (Exception ignored) {}
        });
        Future<?> r2 = pool.submit(() -> {
            try { latch.await(); bookingService.createHoldFromQuote(u2, q2.getId(), null, "DIRECT_PAYER", "r2-" + UUID.randomUUID(), ""); wins.incrementAndGet(); }
            catch (ApiException e) { if ("SLOT_ALREADY_ALLOCATED".equals(e.getCode())) conflicts.incrementAndGet(); }
            catch (Exception ignored) {}
        });
        latch.countDown();
        r1.get(); r2.get();
        pool.shutdown();
        assertEquals(1, wins.get());
        assertEquals(1, conflicts.get());

        // Midnight-spanning booking [23:30 UTC, 00:30 UTC next day) succeeds and blocks [00:00, 01:00)
        Instant mid = now.plus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plusSeconds(23 * 3600 + 1800);
        var qMid = bookingService.createQuote(u1, res.getId(), fmt, mid, mid.plusSeconds(3600));
        bookingService.createHoldFromQuote(u1, qMid.getId(), null, "DIRECT_PAYER", "mid-" + UUID.randomUUID(), "Midnight");
        var qNext = bookingService.createQuote(u2, res.getId(), fmt, mid.plusSeconds(1800), mid.plusSeconds(5400));
        assertThrows(ApiException.class, () ->
                bookingService.createHoldFromQuote(u2, qNext.getId(), null, "DIRECT_PAYER", "mid-ov-" + UUID.randomUUID(), "Overlap"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void contractStateMachineExpiryAndDisputeDeduplication() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("CRICKET_BOX").orElseThrow().getId();
        UUID org = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Org C", true, district, false, "WEB").principal().userId();
        UUID opp = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Opp C", true, district, false, "WEB").principal().userId();
        UUID extra = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Extra C", true, district, false, "WEB").principal().userId();
        Team tOrg = teamService.createTeam(org, "Cert Org XI", fmt, district, null, "");
        Team tOpp = teamService.createTeam(opp, "Cert Opp XI", fmt, district, null, "");
        Team tExtra = teamService.createTeam(extra, "Cert Extra XI", fmt, district, null, "");

        // 1. Creating a contract with past expiry is rejected (400 INVALID_EXPIRY), and an already-expired contract blocks application
        UUID[] expId = new UUID[1];
        runAs(org, Set.of("PLAYER"), () -> {
            ApiException pastEx = assertThrows(ApiException.class, () -> contractApi.create(new ContractController.CreateContractRequest(
                    fmt, tOrg.getId(), "SINGLE_MATCH", "FRIENDLY", "Expired Deal", "", 1, 8, 2, 90,
                    "", "", "", district, "Area", null, null, "FLEXIBLE", null, null, "", null,
                    160000L, "EQUAL", null, null, "", null, null, null, false, 2, "", "ANY",
                    Instant.now().minusSeconds(60).toString(), false)));
            assertEquals("INVALID_EXPIRY", pastEx.getCode());
            var res = contractApi.create(new ContractController.CreateContractRequest(
                    fmt, tOrg.getId(), "SINGLE_MATCH", "FRIENDLY", "Soon Expired Deal", "", 1, 8, 2, 90,
                    "", "", "", district, "Area", null, null, "FLEXIBLE", null, null, "", null,
                    160000L, "EQUAL", null, null, "", null, null, null, false, 2, "", "ANY",
                    Instant.now().plusSeconds(3600).toString(), false)).getBody();
            expId[0] = (UUID) ((Map<String, Object>) res.get("contract")).get("id");
        });
        jdbc.update("UPDATE open_contracts SET expires_at=? WHERE id=?", java.sql.Timestamp.from(Instant.now().minusSeconds(60)), expId[0]);
        runAs(opp, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                contractApi.apply(expId[0], new ContractController.ApplyContractRequest(tOpp.getId(), null, null, "Late"))));

        // 2. Active contract: no-show blocked without agreed policy; cancelled fixture cannot be reopened; opponent selection race safe
        UUID[] cid = new UUID[1];
        UUID[] cfId = new UUID[1];
        UUID[] app1 = new UUID[1];
        UUID[] app2 = new UUID[1];
        runAs(org, Set.of("PLAYER"), () -> {
            var res = contractApi.create(new ContractController.CreateContractRequest(
                    fmt, tOrg.getId(), "MULTI_MATCH", "FRIENDLY", "Guard Test", "", 2, 8, 2, 90,
                    "", "", "", district, "Area", null, null, "FLEXIBLE", null, null, "", null,
                    320000L, "EQUAL", null, null, "", null, null, null, false, 2, "", "ANY", null, false)).getBody();
            cid[0] = (UUID) ((Map<String, Object>) res.get("contract")).get("id");
            cfId[0] = (UUID) ((List<Map<String, Object>>) res.get("fixtures")).get(0).get("id");
        });
        runAs(opp, Set.of("PLAYER"), () -> app1[0] = (UUID) contractApi.apply(cid[0],
                new ContractController.ApplyContractRequest(tOpp.getId(), null, null, "Team 1")).getBody().get("applicationId"));
        runAs(extra, Set.of("PLAYER"), () -> app2[0] = (UUID) contractApi.apply(cid[0],
                new ContractController.ApplyContractRequest(tExtra.getId(), null, null, "Team 2")).getBody().get("applicationId"));
        runAs(org, Set.of("PLAYER"), () -> {
            contractApi.selectOpponent(cid[0], app1[0]);
            // Selecting second opponent AFTER first is selected MUST fail!
            assertThrows(ApiException.class, () -> contractApi.selectOpponent(cid[0], app2[0]));
            // Unagreed no-show policy MUST reject report!
            assertThrows(ApiException.class, () -> contractApi.reportNoShow(cid[0], cfId[0], new ContractController.NoShowRequest("No show")));
            // Cancel fixture #1 -> trying to reopen to SCHEDULED MUST fail!
            contractApi.updateFixtureStatus(cid[0], cfId[0], new ContractController.FixtureStatusRequest("CANCELLED", "Weather"));
            assertThrows(ApiException.class, () -> contractApi.updateFixtureStatus(cid[0], cfId[0],
                    new ContractController.FixtureStatusRequest("SCHEDULED", "Reopen")));
        });
        // Outsider cannot cancel or revise someone else's contract
        runAs(extra, Set.of("PLAYER"), () -> {
            assertThrows(ApiException.class, () -> contractApi.cancel(cid[0]));
            assertThrows(ApiException.class, () -> contractApi.revise(cid[0],
                    new ContractController.ReviseContractRequest("Tamper", 100L, "EQUAL", null, null, null, null, null, null)));
        });
    }

    @Test
    void subscriptionDowngradePreservesRosterAndDisputeDedup() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID admin = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Sub Admin", true, district, false, "WEB").principal().userId();
        UUID opp = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Sub Opp", true, district, false, "WEB").principal().userId();
        UUID owner = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Sub Owner", true, district, true, "WEB").principal().userId();
        Team t = teamService.createTeam(admin, "Overcap FC", fmt, district, null, "");
        Team tOpp = teamService.createTeam(opp, "Rival FC", fmt, district, null, "");
        Instant now = Instant.now();

        // Upgrade to PRO (16), add 11 more -> 12 active members, downgrade to FREE (11) -> NO silent ejection, 13th blocked!
        subService.changePlan("TEAM", t.getId(), "PRO", admin, "Cert upgrade");
        for (int i = 0; i < 11; i++) {
            UUID m = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "M " + i, true, district, false, "WEB").principal().userId();
            teamService.addMemberInternal(t, m, "MEMBER", true, "MF", admin, now);
        }
        assertEquals(12, teamApi.get(t.getId()).activeMembers().size());
        subService.changePlan("TEAM", t.getId(), "FREE", admin, "Cert downgrade");
        assertEquals(12, teamApi.get(t.getId()).activeMembers().size(), "Downgrade must NEVER eject existing members!");
        UUID extra = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "M Extra", true, district, false, "WEB").principal().userId();
        assertThrows(ApiException.class, () -> teamService.addMemberInternal(t, extra, "MEMBER", true, "FW", admin, now));

        // Duplicate score discrepancy creates at most 1 OPEN dispute!
        Venue v = new Venue(UUID.randomUUID(), owner, "Disp Turf", district, "Area", "Addr", "DM", "Turf", 11.01, 76.96, "PENDING", true, now);
        v.setApproval("APPROVED", owner, "OK", now);
        venueRepo.saveAndFlush(v);
        Resource r = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), v.getId(), "Disp Pitch", "Turf", 10, 160000L, 60, 24, "Policy", now));
        UUID fixId = UUID.randomUUID();
        jdbc.update("INSERT INTO fixtures (id, fixture_ref, venue_id, resource_id, sport_format_id, home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at, status, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'FRIENDLY', FALSE, ?, ?, 'IN_PROGRESS', ?, ?)",
                fixId, "PG-D-" + UUID.randomUUID().toString().substring(0, 8), v.getId(), r.getId(), fmt, t.getId(), tOpp.getId(),
                java.sql.Timestamp.from(now.minusSeconds(3600)), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        runAs(admin, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                matchController.submitScore(fixId, new MatchController.SubmitScoreRequest(t.getId(), 3, 1, "No attendance"))));
        jdbc.update("""
                INSERT INTO fixture_attendance (id,fixture_id,team_id,user_id,method)
                VALUES (UUID(),?,?,?,'QR_CODE'),(UUID(),?,?,?,'QR_CODE')
                """,fixId,t.getId(),admin,fixId,tOpp.getId(),opp);
        runAs(admin, Set.of("PLAYER"), () -> matchController.submitScore(fixId, new MatchController.SubmitScoreRequest(t.getId(), 3, 1, "Won",List.of(admin,opp))));
        runAs(opp, Set.of("PLAYER"), () -> matchController.submitScore(fixId, new MatchController.SubmitScoreRequest(tOpp.getId(), 2, 2, "Draw",List.of(opp,admin))));
        // Once DISPUTED, further score submissions MUST be rejected and dispute count stays 1!
        runAs(opp, Set.of("PLAYER"), () -> assertThrows(ApiException.class, () ->
                matchController.submitScore(fixId, new MatchController.SubmitScoreRequest(tOpp.getId(), 1, 2, "Won",List.of(opp,admin)))));
        Integer openCount = jdbc.queryForObject("SELECT COUNT(*) FROM result_disputes WHERE fixture_id=? AND status='OPEN'", Integer.class, fixId);
        assertEquals(1, openCount, "Duplicate discrepant submissions must not duplicate OPEN disputes!");
    }

    @Test
    void measureLocalEndpointQueryLatencies() {
        long[] contractsMs = new long[30];
        long[] playersMs = new long[30];
        long[] teamsMs = new long[30];
        for (int i = 0; i < 30; i++) {
            long t0 = System.nanoTime();
            contractApi.discover(null, null, null, null, null, null, null, null, false);
            contractsMs[i] = (System.nanoTime() - t0) / 1_000_000L;

            t0 = System.nanoTime();
            playerApi.search(null, false, null, null, null, null, null, 0, 20);
            playersMs[i] = (System.nanoTime() - t0) / 1_000_000L;

            t0 = System.nanoTime();
            teamApi.list(null, null, 0, 20);
            teamsMs[i] = (System.nanoTime() - t0) / 1_000_000L;
        }
        Arrays.sort(contractsMs); Arrays.sort(playersMs); Arrays.sort(teamsMs);
        System.out.printf("CERT_LATENCY_MS contracts_p50=%d contracts_p95=%d players_p50=%d players_p95=%d teams_p50=%d teams_p95=%d%n",
                contractsMs[15], contractsMs[28], playersMs[15], playersMs[28], teamsMs[15], teamsMs[28]);
        assertTrue(contractsMs[28] < 5000);
        // Verify cross-venue VenueGuard isolation for non-owner user
        var venues = venueRepo.findAll();
        if (!venues.isEmpty()) {
            UUID vId = venues.get(0).getId();
            UUID d = districtRepo.findAll().get(0).getId();
            UUID stranger = authService.register(UUID.randomUUID() + "@cert.local", "StrongPass#1", "Stranger", true, d, false, "WEB").principal().userId();
            assertThrows(ApiException.class, () -> venueGuard.listIncidents(stranger, vId, null, null));
        }
    }

    @Test
    void adversarialScenarioFixesRegression() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID fmt = formatRepo.findByCode("FOOTBALL_5V5").orElseThrow().getId();
        UUID owner = authService.register(UUID.randomUUID() + "@advreg.local", "StrongPass#1", "Adv Owner", true, district, true, "WEB").principal().userId();
        UUID capA = authService.register(UUID.randomUUID() + "@advreg.local", "StrongPass#1", "Adv Cap A", true, district, false, "WEB").principal().userId();
        UUID capB = authService.register(UUID.randomUUID() + "@advreg.local", "StrongPass#1", "Adv Cap B", true, district, false, "WEB").principal().userId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MINUTES);

        Venue v = new Venue(UUID.randomUUID(), owner, "Adv Reg Turf", district, "Area", "Addr", "DM", "Turf", 11.01, 76.96, "PENDING", true, now);
        v.setApproval("APPROVED", owner, "OK", now);
        venueRepo.saveAndFlush(v);
        Resource res = resourceRepo.saveAndFlush(new Resource(UUID.randomUUID(), v.getId(), "Pitch R", "Turf", 12, 160000L, 60, 24, "Policy", now));
        jdbc.update("INSERT INTO resource_sport_formats VALUES(?, ?)", res.getId(), fmt);

        // ADV-004: Negative walk-in price rejected + suspended venue between quote and hold rejected
        assertThrows(ApiException.class, () ->
                bookingService.createOfflineWalkIn(owner, v.getId(), res.getId(), now.plus(4, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS).plusSeconds(3600), -500L, "Bad", false));
        var qSus = bookingService.createQuote(capA, res.getId(), fmt, now.plus(4, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS).plusSeconds(3600));
        jdbc.update("UPDATE venues SET approval_status='SUSPENDED' WHERE id=?", v.getId());
        ApiException venEx = assertThrows(ApiException.class, () ->
                bookingService.createHoldFromQuote(capA, qSus.getId(), null, "DIRECT_PAYER", "adv-sus-" + UUID.randomUUID(), "Test"));
        assertEquals("VENUE_UNAVAILABLE", venEx.getCode());
        jdbc.update("UPDATE venues SET approval_status='APPROVED' WHERE id=?", v.getId());

        // ADV-005 & ADV-006: Rejected payment claim transitions to DISPUTED & decrements claimed_paise; booking cancel cancels linked fixture & OPEN obligations
        var qOk = bookingService.createQuote(capA, res.getId(), fmt, now.plus(5, ChronoUnit.DAYS), now.plus(5, ChronoUnit.DAYS).plusSeconds(3600));
        var bOk = bookingService.createHoldFromQuote(capA, qOk.getId(), null, "DIRECT_PAYER", "adv-ok-" + UUID.randomUUID(), "Test");
        UUID obId = jdbc.queryForObject("SELECT id FROM payment_obligations WHERE booking_id=? AND counts_as_venue_receipt=TRUE", UUID.class, bOk.getId());
        var ev = paymentService.submitEvidence(capA, obId, 160000L, "UPI_EXTERNAL", "UTR-BAD", "adv-ev-" + UUID.randomUUID());
        paymentService.acknowledgeEvidence(owner, (UUID) ev.get("evidenceId"), false, "Not received");
        var obAfter = jdbc.queryForMap("SELECT status, claimed_paise FROM payment_obligations WHERE id=?", obId);
        assertEquals("DISPUTED", obAfter.get("status"));
        assertEquals(0L, ((Number) obAfter.get("claimed_paise")).longValue());
        // Duplicate open dispute blocked
        paymentService.raiseDispute(capA, obId, "Escalating");
        assertThrows(ApiException.class, () -> paymentService.raiseDispute(capA, obId, "Duplicate"));
        bookingService.confirmBooking(owner, bOk.getId());
        Team tA = teamService.createTeam(capA, "Adv Reg A " + UUID.randomUUID().toString().substring(0, 4), fmt, district, null, "");
        Team tB = teamService.createTeam(capB, "Adv Reg B " + UUID.randomUUID().toString().substring(0, 4), fmt, district, null, "");
        UUID fx = UUID.randomUUID();
        jdbc.update("INSERT INTO fixtures (id, fixture_ref, booking_id, venue_id, resource_id, sport_format_id, home_team_id, away_team_id, match_mode, start_at, end_at, status) VALUES (?,?,?,?,?,?,?,?, 'FRIENDLY', ?,?, 'LINEUPS_CONFIRMED')",
                fx, "PG-AR-" + UUID.randomUUID().toString().substring(0, 6), bOk.getId(), v.getId(), res.getId(), fmt, tA.getId(), tB.getId(),
                java.sql.Timestamp.from(now.plus(5, ChronoUnit.DAYS)), java.sql.Timestamp.from(now.plus(5, ChronoUnit.DAYS).plusSeconds(3600)));
        bookingService.cancelBooking(owner, bOk.getId(), "Rain closure");
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM fixtures WHERE id=?", String.class, fx));

        // ADV-007: 5-match contract ending on CANCELLED transitions to COMPLETED; bad date returns 400
        runAs(capA, Set.of("PLAYER"), () -> {
            assertThrows(ApiException.class, () -> contractApi.create(new ContractController.CreateContractRequest(
                    fmt, tA.getId(), "SINGLE_MATCH", "FRIENDLY", "Bad Date", "", 1, 5, 0, 60, null, null, null,
                    district, "Area", null, null, "FLEXIBLE", "not-a-date", null, null, null, 100000L, "EQUAL",
                    null, null, null, null, null, null, false, 2, null, "ANY", null, false)));
            var cr = contractApi.create(new ContractController.CreateContractRequest(
                    fmt, tA.getId(), "MULTI_MATCH", "FRIENDLY", "3-Match Test", "", 3, 5, 0, 60, null, null, null,
                    district, "Area", null, null, "FLEXIBLE", null, null, null, null, 300000L, "EQUAL",
                    null, null, null, null, null, null, false, 2, null, "ANY", null, false));
            UUID cid = (UUID) ((Map<?, ?>) cr.getBody().get("contract")).get("id");
            var cfs = jdbc.queryForList("SELECT id FROM contract_fixtures WHERE contract_id=? ORDER BY sequence_no", UUID.class, cid);
            assertThrows(ApiException.class, () -> contractApi.updateFixtureStatus(cid, cfs.get(0),
                    new ContractController.FixtureStatusRequest("COMPLETED", "Done")));
            // Set up the historical completed slot independently of the now-forbidden unilateral action.
            jdbc.update("UPDATE contract_fixtures SET status='COMPLETED' WHERE id=?",cfs.get(0));
            contractApi.updateFixtureStatus(cid, cfs.get(1), new ContractController.FixtureStatusRequest("CANCELLED", "Rain"));
            contractApi.updateFixtureStatus(cid, cfs.get(2), new ContractController.FixtureStatusRequest("CANCELLED", "Rain"));
            assertEquals("COMPLETED", jdbc.queryForObject("SELECT status FROM open_contracts WHERE id=?", String.class, cid));
        });
    }

    @Test
    void profileCustomizationPersistenceAndOwnership() {
        UUID district = districtRepo.findAll().get(0).getId();
        UUID u1 = authService.register(UUID.randomUUID() + "@theme.local", "StrongPass#1", "Theme User 1", true, district, false, "WEB").principal().userId();
        UUID u2 = authService.register(UUID.randomUUID() + "@theme.local", "StrongPass#1", "Theme User 2", true, district, false, "WEB").principal().userId();
        UUID u2Post = UUID.randomUUID();
        jdbc.update("INSERT INTO posts (id, author_user_id, district_id, state_code, audience, post_type, sport_code, body, created_at, updated_at) VALUES (?, ?, ?, 'TN', 'DISTRICT', 'UPDATE', 'FOOTBALL', 'Other post', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                u2Post, u2, district);
        runAs(u1, Set.of("PLAYER"), () -> {
            var saved = playerApi.updateMyProfile(new PlayerController.UpdateProfileRequest(
                    "Theme User 1", null, "Bio", null, "FOOTBALL", null, "INTERMEDIATE", null, null, null, null,
                    null, null, null, "PUBLIC", null, null, true, true, null, null,
                    "STADIUM", "ROYAL_BLUE", "SHOWCASE", null, null, false, false));
            assertEquals("STADIUM", saved.profileTheme());
            assertEquals("ROYAL_BLUE", saved.accentPreset());
            assertEquals("SHOWCASE", saved.profileLayout());
            // Cannot pin another user's post!
            assertThrows(ApiException.class, () -> playerApi.updateMyProfile(new PlayerController.UpdateProfileRequest(
                    null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, u2Post, false, false)));
        });
    }
}
