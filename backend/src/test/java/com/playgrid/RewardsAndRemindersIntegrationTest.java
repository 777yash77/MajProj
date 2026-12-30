package com.playgrid;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.identity.application.AuthService;
import com.playgrid.rewards.application.RewardService;
import com.playgrid.shared.error.ApiException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * End-to-end verification of Scenarios A–J for Profile Completion Engine, PlayGrid Coins,
 * XP Levels, Cosmetic Redemption, Non-Negative Ledger Locks, Elo Isolation, Synthetic Separation,
 * and Controlled-Clock Reminder Scheduler against real MySQL (playgrid_test).
 */
@SpringBootTest
@ActiveProfiles("test")
class RewardsAndRemindersIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private RewardService rewards;
    @Autowired private JdbcTemplate jdbc;

    private UUID createUser(String tag, boolean synthetic) {
        String email = tag + "-" + UUID.randomUUID().toString().substring(0, 8) + "@rewards.test";
        authService.register(email, "SecurePass!2026", "Player " + tag, true, null, false, "WEB");
        UUID uid = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email);
        if (synthetic) {
            jdbc.update("INSERT INTO player_profiles (user_id, is_synthetic, updated_at) VALUES (?, TRUE, UTC_TIMESTAMP(6)) " +
                    "ON DUPLICATE KEY UPDATE is_synthetic = TRUE", uid);
        }
        return uid;
    }

    private void fillCompleteProfile(UUID uid) {
        String uname = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        UUID dist = jdbc.queryForObject("SELECT id FROM districts LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO player_profiles (user_id, username, avatar_url, cover_url, bio, district_id,
                    sports_csv, positions_csv, experience_band, availability_note, privacy_reviewed_at, updated_at)
                VALUES (?, ?, '/api/v1/media/demo-a', '/api/v1/media/demo-c',
                    'Playing midfield every weekend across Coimbatore turfs.', ?, 'FOOTBALL', 'Midfielder',
                    'INTERMEDIATE', 'Weekday evenings', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE username=VALUES(username), avatar_url=VALUES(avatar_url),
                    cover_url=VALUES(cover_url), bio=VALUES(bio), district_id=VALUES(district_id),
                    sports_csv=VALUES(sports_csv), positions_csv=VALUES(positions_csv),
                    experience_band=VALUES(experience_band), availability_note=VALUES(availability_note),
                    privacy_reviewed_at=VALUES(privacy_reviewed_at)
                """, uid, uname, dist);
        // Media metadata alone must never qualify as an upload.
        jdbc.update("UPDATE player_profiles SET avatar_jpeg=?, cover_jpeg=? WHERE user_id=?",
                new byte[]{1},new byte[]{2},uid);
    }

    @Test
    void demoVoucherRetriesAreScopedToOwnerAndProduct() {
        UUID a=createUser("va",false), b=createUser("vb",false);
        for(UUID user:java.util.List.of(a,b)){
            fillCompleteProfile(user);
            rewards.evaluateProfileCompletion(user,true);
            String key="same-client-key";
            var first=rewards.redeemVoucher(user,"TURF_10",key);
            assertEquals(true,rewards.redeemVoucher(user,"TURF_10",key).get("duplicate"));
            assertEquals(100L,((Number)first.get("coinBalance")).longValue());
            assertThrows(ApiException.class,()->rewards.redeemVoucher(user,"TURF_25",key));
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM user_reward_vouchers WHERE user_id=?",Integer.class,user));
        }
    }

    @Test
    void concurrentProfileEvaluationsRequireStoredPhotosAndGrantBioOnce() throws Exception {
        UUID user = createUser("race",false);
        jdbc.update("UPDATE player_profiles SET avatar_url='/unverified', cover_url='/unverified', bio='too short' WHERE user_id=?",user);
        rewards.evaluateProfileCompletion(user,true);
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM user_reward_claims WHERE user_id=? AND reward_code IN ('PROFILE_BIO','PROFILE_COVER','PROFILE_AVATAR')",Integer.class,user));
        jdbc.update("UPDATE player_profiles SET bio='Available for evening cricket' WHERE user_id=?",user);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(4);
        try {
            var tasks = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i=0;i<4;i++) tasks.add(pool.submit(() -> {
                start.await();
                return rewards.evaluateProfileCompletion(user,true);
            }));
            start.countDown();
            for (var task : tasks) task.get(20,java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM reward_transactions WHERE idempotency_key=?",Integer.class,"profile:"+user+":PROFILE_BIO"));
    }

    @Test
    void scenariosAtoI_completionRewardsConcurrencySpendingAndEloIsolation() {
        // Scenario A: fresh user has only registration defaults (district + default sport/skill = 40 coins, <100%);
        // completing full profile grants exact max 200 profile coins + 100 XP (Level 2)
        long teamEloSumBefore = jdbc.queryForObject("SELECT COALESCE(SUM(elo_rating), 0) FROM teams", Long.class);
        UUID uid = createUser("scA", false);
        var initial = rewards.evaluateProfileCompletion(uid, true);
        assertTrue(initial.percentage() < 100, "Fresh user should be below 100%");
        assertTrue(initial.coinsEarnedProfile() < 200L, "Fresh user must not get 200 coins before completing profile");
        assertEquals(initial.coinsEarnedProfile(),
                jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        fillCompleteProfile(uid);
        var full = rewards.evaluateProfileCompletion(uid, true);
        assertEquals(100, full.percentage());
        assertEquals(200L, full.coinsEarnedProfile());
        assertEquals(0L, full.coinsRemainingProfile());
        assertEquals(200L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));
        assertEquals(100L, jdbc.queryForObject("SELECT xp_total FROM user_reward_wallets WHERE user_id=?", Long.class, uid));
        assertEquals(2, jdbc.queryForObject("SELECT level FROM user_reward_wallets WHERE user_id=?", Integer.class, uid));

        // Scenario B: repeated profile updates NEVER duplicate coins
        jdbc.update("UPDATE player_profiles SET bio='Completely rewritten bio over ten chars.', avatar_url='/api/v1/media/new-a' WHERE user_id=?", uid);
        rewards.evaluateProfileCompletion(uid, true);
        assertEquals(200L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        // Scenario C: remove bio then re-add -> ZERO extra coins
        jdbc.update("UPDATE player_profiles SET bio='' WHERE user_id=?", uid);
        var dropped = rewards.evaluateProfileCompletion(uid, true);
        assertEquals(90, dropped.percentage());
        jdbc.update("UPDATE player_profiles SET bio='Re-added bio longer than ten characters.' WHERE user_id=?", uid);
        rewards.evaluateProfileCompletion(uid, true);
        assertEquals(200L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        // Scenario D: concurrent FIRST_POST milestone grants -> strictly ONCE (+10 coins, +20 XP)
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger granted = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int i = 0; i < threads; i++) {
            final int n = i;
            pool.submit(() -> {
                try {
                    start.await();
                    if (rewards.tryGrantMilestone(uid, "FIRST_POST", "POST:TEST:" + n, "Concurrent test post")) {
                        granted.incrementAndGet();
                    }
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        try { done.await(); } catch (InterruptedException ignored) {}
        assertEquals(1, granted.get(), "FIRST_POST must be granted strictly once under concurrency");
        assertEquals(210L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));
        assertEquals(120L, jdbc.queryForObject("SELECT xp_total FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        // Scenario E: concurrent double-spend on 150-coin cosmetic (wallet=210) -> only 1 succeeds, balance=60
        CountDownLatch spendStart = new CountDownLatch(1);
        CountDownLatch spendDone = new CountDownLatch(5);
        AtomicInteger redeemedOk = new AtomicInteger();
        AtomicInteger redeemedFail = new AtomicInteger();
        for (int i = 0; i < 5; i++) {
            final String key = "race-spend-" + UUID.randomUUID();
            pool.submit(() -> {
                try {
                    spendStart.await();
                    rewards.redeemCosmetic(uid, "FRAME_ACHIEVEMENT", key);
                    redeemedOk.incrementAndGet();
                } catch (ApiException ex) {
                    redeemedFail.incrementAndGet();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    spendDone.countDown();
                }
            });
        }
        spendStart.countDown();
        try { spendDone.await(); } catch (InterruptedException ignored) {}
        pool.shutdown();
        assertEquals(1, redeemedOk.get());
        assertEquals(4, redeemedFail.get());
        assertEquals(60L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        // Scenario F: insufficient balance (cost 200 vs balance 60) -> INSUFFICIENT_COINS, unchanged
        ApiException insuf = assertThrows(ApiException.class,
                () -> rewards.redeemCosmetic(uid, "HEADER_SPECIAL", "insuf-" + UUID.randomUUID()));
        assertEquals("INSUFFICIENT_COINS", insuf.getCode());
        assertEquals(60L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));

        // Scenario G: duplicate owned cosmetic -> ALREADY_OWNED
        ApiException dup = assertThrows(ApiException.class,
                () -> rewards.redeemCosmetic(uid, "FRAME_ACHIEVEMENT", "dup-" + UUID.randomUUID()));
        assertEquals("ALREADY_OWNED", dup.getCode());

        // Scenario H: admin reversal/adjustment + negative balance guard + idempotency
        String adjKey = "admin-adj-" + UUID.randomUUID();
        var adj1 = rewards.adminAdjust(uid, uid, -20L, 0L, "QA reversal test", adjKey);
        assertEquals(40L, ((Number) adj1.get("coinBalance")).longValue());
        var adjReplay = rewards.adminAdjust(uid, uid, -20L, 0L, "QA reversal test", adjKey);
        assertEquals(Boolean.TRUE, adjReplay.get("duplicate"));
        assertEquals(40L, jdbc.queryForObject("SELECT coin_balance FROM user_reward_wallets WHERE user_id=?", Long.class, uid));
        ApiException neg = assertThrows(ApiException.class,
                () -> rewards.adminAdjust(uid, uid, -999L, 0L, "Should fail", "neg-" + UUID.randomUUID()));
        assertEquals("NEGATIVE_BALANCE", neg.getCode());

        // Scenario I: Elo isolation — reward operations never modify team ratings
        long teamEloSumAfter = jdbc.queryForObject("SELECT COALESCE(SUM(elo_rating), 0) FROM teams", Long.class);
        assertEquals(teamEloSumBefore, teamEloSumAfter, "Coins/XP/cosmetics must never modify team Elo ratings");
    }

    @Test
    void scenarioJ_syntheticUsersAreIsolatedFromGenuineAnalytics() {
        UUID realUid = createUser("real", false);
        UUID synUid = createUser("syn", true);
        var before = rewards.analytics();
        long genuineBefore = ((Number) before.get("genuineCoinsIssued")).longValue();
        long synBefore = ((Number) before.get("syntheticCoinsIssued")).longValue();

        rewards.tryGrantMilestone(realUid, "FIRST_POST", "POST:REAL", "Real user post");
        rewards.tryGrantMilestone(synUid, "FIRST_POST", "POST:SYN", "Synthetic user post");

        var after = rewards.analytics();
        assertEquals(genuineBefore + 10L, ((Number) after.get("genuineCoinsIssued")).longValue());
        assertEquals(synBefore + 10L, ((Number) after.get("syntheticCoinsIssued")).longValue());
    }

    @Test
    void reminderSchedule_respectsStagesDuplicateRunsCompletionQuietHoursAndOptOut() {
        // Anchor registration at 2026-10-01T04:30:00Z (= 10:00 IST, daytime outside 22:00-07:00 quiet hours)
        Instant reg = Instant.parse("2026-10-01T04:30:00Z");

        UUID normal = createUser("rem-norm", false);
        UUID completedEarly = createUser("rem-done", false);
        UUID dismissed = createUser("rem-dis", false);
        UUID disabled = createUser("rem-off", false);
        UUID snoozed = createUser("rem-snz", false);
        UUID deactivated = createUser("rem-dead", false);
        UUID synthetic = createUser("rem-syn", true);

        for (UUID u : List.of(normal, completedEarly, dismissed, disabled, snoozed, deactivated, synthetic)) {
            jdbc.update("UPDATE users SET created_at = ? WHERE id = ?", Timestamp.from(reg), u);
            rewards.evaluateProfileCompletion(u, false); // initializes wallet & reminder state
        }
        // Completed before 24h, then later clears bio (must NOT restart sequence!)
        fillCompleteProfile(completedEarly);
        rewards.evaluateProfileCompletion(completedEarly, true);
        jdbc.update("UPDATE player_profiles SET bio='' WHERE user_id=?", completedEarly);

        rewards.updateReminderPrefs(dismissed, null, true, null, "Asia/Kolkata", 22, 7);
        rewards.updateReminderPrefs(disabled, null, null, true, "Asia/Kolkata", 22, 7);
        jdbc.update("UPDATE profile_reminder_state SET snoozed_until=? WHERE user_id=?",
                Timestamp.from(reg.plus(48, ChronoUnit.HOURS)), snoozed);
        jdbc.update("UPDATE users SET enabled=FALSE WHERE id=?", deactivated);

        // Invalid timezone must throw INVALID_TIMEZONE (400)
        ApiException badTz = assertThrows(ApiException.class,
                () -> rewards.updateReminderPrefs(normal, null, null, null, "Mars/Olympus", null, null));
        assertEquals("INVALID_TIMEZONE", badTz.getCode());

        // 0h: zero sent
        rewards.processDueReminders(reg);
        assertEquals(0, logCount(normal));

        // 24h during quiet hours (23:30 IST = 18:00 UTC) -> zero sent
        rewards.processDueReminders(reg.plus(24, ChronoUnit.HOURS).plus(13, ChronoUnit.HOURS).plus(30, ChronoUnit.MINUTES));
        assertEquals(0, logCount(normal), "Quiet hours (22:00-07:00 IST) must block reminders");

        // 24h daytime (10:00 IST) -> stage 1 sent; repeat run at 25h -> still 1; snoozed still 0!
        rewards.processDueReminders(reg.plus(24, ChronoUnit.HOURS));
        assertEquals(1, logCount(normal));
        assertEquals(0, logCount(snoozed), "Active snooze must block stage 1");
        rewards.processDueReminders(reg.plus(25, ChronoUnit.HOURS));
        assertEquals(1, logCount(normal));

        // 72h (3d) -> stage 2 (snoozed user's 48h snooze has now elapsed, gets stage 1)
        rewards.processDueReminders(reg.plus(72, ChronoUnit.HOURS));
        assertEquals(2, logCount(normal));
        assertEquals(1, logCount(snoozed));

        // 168h (7d) -> stage 3
        rewards.processDueReminders(reg.plus(168, ChronoUnit.HOURS));
        assertEquals(3, logCount(normal));

        // 336h (14d) -> stage 4 (final)
        rewards.processDueReminders(reg.plus(336, ChronoUnit.HOURS));
        assertEquals(4, logCount(normal));

        // 600h -> MUST stop permanently after stage 4!
        rewards.processDueReminders(reg.plus(600, ChronoUnit.HOURS));
        assertEquals(4, logCount(normal));

        // Everyone excluded received ZERO reminders (except snoozed only after snooze elapsed!)
        assertEquals(0, logCount(completedEarly), "Removing bio post-100% must never restart reminders");
        assertEquals(0, logCount(dismissed));
        assertEquals(0, logCount(disabled));
        assertEquals(0, logCount(deactivated));
        assertEquals(0, logCount(synthetic));
    }

    private int logCount(UUID userId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM profile_reminder_log WHERE user_id = ?", Integer.class, userId);
        return n == null ? 0 : n;
    }
}
