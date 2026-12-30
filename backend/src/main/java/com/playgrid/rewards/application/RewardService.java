package com.playgrid.rewards.application;

import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Backend-authoritative Profile Completion Engine, Respectful Reminder Scheduler,
 * PlayGrid Coins (non-monetary, non-transferable), Experience Points (XP), Levels & Cosmetics.
 *
 * Strictly isolated from Competitive Elo Rating (NEVER modifies teams.elo_rating or district_standings).
 */
@Service
public class RewardService {
    private static final Logger log = LoggerFactory.getLogger(RewardService.class);
    private static final long[] STAGE_DELAY_HOURS = {24L, 72L, 168L, 336L}; // 24h, 3d, 7d, 14d
    private static final char[] VOUCHER_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final java.security.SecureRandom RNG = new java.security.SecureRandom();

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    private final boolean demoVouchers;

    public RewardService(JdbcTemplate jdbc, AuditService audit, Clock clock, org.springframework.core.env.Environment environment) {
        this.demoVouchers = environment.acceptsProfiles(org.springframework.core.env.Profiles.of("(dev | test) & !prod"));
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    public record CompletionStep(String code, String label, int weight, long coins, boolean completed,
                                 boolean claimed, String fieldAnchor) {}

    public record CompletionStatus(int percentage, int completedSteps, int totalSteps,
                                   long coinsEarnedProfile, long coinsRemainingProfile,
                                   String nextActionCode, String nextActionMessage,
                                   List<CompletionStep> steps) {}

    private boolean isSyntheticUser(UUID userId) {
        Boolean syn = jdbc.queryForObject(
                "SELECT COALESCE((SELECT is_synthetic FROM player_profiles WHERE user_id=?), FALSE)",
                Boolean.class, userId);
        return Boolean.TRUE.equals(syn);
    }

    private void ensureWallet(UUID userId, boolean synthetic) {
        Instant now = clock.instant();
        jdbc.update("""
                INSERT IGNORE INTO user_reward_wallets (user_id, coin_balance, xp_total, level, is_synthetic, updated_at)
                VALUES (?, 0, 0, 1, ?, ?)
                """, userId, synthetic, Timestamp.from(now));
        jdbc.update("""
                INSERT IGNORE INTO profile_reminder_state (user_id, is_synthetic, updated_at)
                VALUES (?, ?, ?)
                """, userId, synthetic, Timestamp.from(now));
    }

    public int levelForXp(long xp) {
        Integer lvl = jdbc.queryForObject(
                "SELECT COALESCE(MAX(level), 1) FROM xp_level_thresholds WHERE min_xp <= ?",
                Integer.class, Math.max(0L, xp));
        return lvl == null ? 1 : lvl;
    }

    public long nextLevelXp(int level) {
        var rows = jdbc.queryForList(
                "SELECT min_xp FROM xp_level_thresholds WHERE level = ?",
                Long.class, level + 1);
        return rows.isEmpty() ? 4600L : rows.get(0);
    }

    /** Computes authoritative 0–100% completion and optionally grants newly eligible one-time rewards. */
    @Transactional
    public CompletionStatus evaluateProfileCompletion(UUID userId, boolean awardEligible) {
        // Serialise first-time completion and wallet creation for concurrent profile edits.
        if (awardEligible) jdbc.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE", userId);
        var rows = jdbc.queryForList("""
                SELECT u.display_name, u.enabled,
                       p.username, IF(p.avatar_jpeg IS NOT NULL, p.avatar_url, NULL) avatar_url,
                       IF(p.cover_jpeg IS NOT NULL, p.cover_url, NULL) cover_url, p.bio, p.district_id,
                       p.search_opt_in_area, p.sports_csv, p.positions_csv, p.experience_band,
                       p.availability_note, p.temp_availability, p.privacy_reviewed_at,
                       p.preferred_hand_foot, p.is_synthetic
                FROM users u LEFT JOIN player_profiles p ON p.user_id = u.id
                WHERE u.id = ?
                """, userId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("USER_NOT_FOUND", "User not found.");
        }
        Map<String, Object> r = rows.get(0);
        boolean synthetic = Boolean.TRUE.equals(r.get("is_synthetic"));
        ensureWallet(userId, synthetic);

        String displayName = str(r.get("display_name"));
        String username = str(r.get("username"));
        String avatar = str(r.get("avatar_url"));
        String cover = str(r.get("cover_url"));
        String bio = str(r.get("bio"));
        Object districtId = r.get("district_id");
        String area = str(r.get("search_opt_in_area"));
        String sports = str(r.get("sports_csv"));
        String positions = str(r.get("positions_csv"));
        String handFoot = str(r.get("preferred_hand_foot"));
        String expBand = str(r.get("experience_band"));
        String avail = str(r.get("availability_note"));
        String tempAvail = str(r.get("temp_availability"));
        boolean privacyReviewed = r.get("privacy_reviewed_at") != null;

        // Fetch configured coin values from reward_catalog (never hardcoded across services)
        Map<String, Long> coinMap = new LinkedHashMap<>();
        jdbc.query("SELECT code, coins FROM reward_catalog WHERE category='PROFILE'",
                rs -> { coinMap.put(rs.getString("code"), rs.getLong("coins")); });
        Set<String> claimed = Set.copyOf(jdbc.queryForList(
                "SELECT reward_code FROM user_reward_claims WHERE user_id = ?", String.class, userId));

        // Individual sports (Badminton, Tennis, Table Tennis) accept preferred_hand_foot as position equivalent.
        boolean posDone = !positions.isBlank() || !handFoot.isBlank();
        List<Object[]> defs = List.of(
                new Object[]{"PROFILE_DISPLAY_USERNAME", "Display name & username", 10, !displayName.isBlank() && username.matches("^[a-z0-9_]{3,32}$"), "username"},
                new Object[]{"PROFILE_AVATAR", "Profile photograph", 15, !avatar.isBlank(), "avatar"},
                new Object[]{"PROFILE_BIO", "Player biography (10+ chars)", 10, bio.length() >= 10, "bio"},
                new Object[]{"PROFILE_SPORTS", "Preferred sports", 15, !sports.isBlank(), "sports"},
                new Object[]{"PROFILE_LOCALITY", "District or locality", 10, districtId != null || !area.isBlank(), "locality"},
                new Object[]{"PROFILE_POSITION", "Position or playing style", 10, posDone, "position"},
                new Object[]{"PROFILE_SKILL", "Skill level", 10, !expBand.isBlank(), "skill"},
                new Object[]{"PROFILE_AVAILABILITY", "Playing availability", 10, !avail.isBlank() || !tempAvail.isBlank(), "availability"},
                new Object[]{"PROFILE_COVER", "Cover photograph", 5, !cover.isBlank(), "cover"},
                new Object[]{"PROFILE_PRIVACY_REVIEW", "Privacy preferences review", 5, privacyReviewed, "privacy"}
        );

        int pct = 0;
        int doneCount = 0;
        long earnedProfile = 0;
        long remainingProfile = 0;
        String nextCode = null;
        String nextMsg = null;
        List<CompletionStep> steps = new ArrayList<>();

        for (Object[] d : defs) {
            String code = (String) d[0];
            String label = (String) d[1];
            int weight = (Integer) d[2];
            boolean done = (Boolean) d[3];
            String anchor = (String) d[4];
            long coins = coinMap.getOrDefault(code, 0L);
            boolean isClaimed = claimed.contains(code);

            if (done) {
                pct += weight;
                doneCount++;
                if (awardEligible && !isClaimed) {
                    boolean granted = grantOneTimeLocked(userId, code, "PROFILE:" + code,
                            "profile:" + userId + ":" + code, label + " completed", synthetic);
                    if (granted) isClaimed = true;
                }
            } else if (nextCode == null) {
                nextCode = anchor;
                nextMsg = "Add your " + label.toLowerCase() + " to earn " + coins + " PlayGrid Coins.";
            }
            if (isClaimed) earnedProfile += coins;
            else remainingProfile += coins;

            steps.add(new CompletionStep(code, label, weight, coins, done, isClaimed, anchor));
        }

        long bonusCoins = coinMap.getOrDefault("PROFILE_COMPLETE_BONUS", 50L);
        boolean bonusClaimed = claimed.contains("PROFILE_COMPLETE_BONUS");
        if (pct == 100) {
            if (awardEligible && !bonusClaimed) {
                boolean granted = grantOneTimeLocked(userId, "PROFILE_COMPLETE_BONUS",
                        "PROFILE:COMPLETE", "profile:" + userId + ":COMPLETE",
                        "100% profile completion bonus", synthetic);
                if (granted) bonusClaimed = true;
            }
            // Mark completed_once=TRUE so future reminders stop permanently even if a field is later removed.
            jdbc.update("UPDATE profile_reminder_state SET completed_once = TRUE, updated_at = ? WHERE user_id = ?",
                    Timestamp.from(clock.instant()), userId);
            jdbc.update("INSERT IGNORE INTO user_achievements (user_id, badge_code, title, unlocked_at) VALUES (?, 'PROFILE_COMPLETE', 'Complete Sports Profile', ?)",
                    userId, Timestamp.from(clock.instant()));
            nextCode = null;
            nextMsg = "Your sports profile is 100% complete!";
        }
        if (bonusClaimed) earnedProfile += bonusCoins;
        else remainingProfile += bonusCoins;

        return new CompletionStatus(pct, doneCount, defs.size(), earnedProfile, remainingProfile, nextCode, nextMsg, steps);
    }

    /** Safe non-throwing best-effort milestone hook used by posts/teams/matches. */
    @Transactional
    public boolean tryGrantMilestone(UUID userId, String rewardCode, String sourceEvent, String note) {
        try {
            boolean synthetic = isSyntheticUser(userId);
            return grantOneTimeLocked(userId, rewardCode, sourceEvent,
                    "milestone:" + userId + ":" + rewardCode, note, synthetic);
        } catch (Exception ex) {
            log.debug("Milestone {} skipped for {}: {}", rewardCode, userId, ex.getMessage());
            return false;
        }
    }

    private Map<String, Object> lockWallet(UUID userId, boolean synthetic) {
        var existing = jdbc.queryForList(
                "SELECT coin_balance, xp_total, level FROM user_reward_wallets WHERE user_id = ? FOR UPDATE", userId);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        ensureWallet(userId, synthetic);
        return jdbc.queryForMap(
                "SELECT coin_balance, xp_total, level FROM user_reward_wallets WHERE user_id = ? FOR UPDATE", userId);
    }

    @Transactional
    public boolean grantOneTimeLocked(UUID userId, String rewardCode, String sourceEvent,
                                      String idempotencyKey, String note, boolean synthetic) {
        // Lock wallet row directly (avoids MySQL S->X upgrade deadlocks from INSERT IGNORE + FOR UPDATE).
        var wallet = lockWallet(userId, synthetic);
        // Check idempotency key AND unique one-time claim table.
        Integer existingTx = jdbc.queryForObject(
                "SELECT COUNT(*) FROM reward_transactions WHERE idempotency_key = ?", Integer.class, idempotencyKey);
        if (existingTx != null && existingTx > 0) return false;
        var catRows = jdbc.queryForList(
                "SELECT coins, xp, one_time, active FROM reward_catalog WHERE code = ?", rewardCode);
        if (catRows.isEmpty() || !Boolean.TRUE.equals(catRows.get(0).get("active"))) return false;
        long coins = ((Number) catRows.get(0).get("coins")).longValue();
        long xp = ((Number) catRows.get(0).get("xp")).longValue();
        boolean oneTime = Boolean.TRUE.equals(catRows.get(0).get("one_time"));

        if (oneTime) {
            int inserted = jdbc.update(
                    "INSERT IGNORE INTO user_reward_claims (user_id, reward_code, claimed_at) VALUES (?, ?, ?)",
                    userId, rewardCode, Timestamp.from(clock.instant()));
            if (inserted == 0) return false; // Already claimed — zero duplicate grants!
        }

        long newBal = ((Number) wallet.get("coin_balance")).longValue() + coins;
        long newXp = ((Number) wallet.get("xp_total")).longValue() + xp;
        int newLevel = levelForXp(newXp);
        Instant now = clock.instant();

        jdbc.update("UPDATE user_reward_wallets SET coin_balance=?, xp_total=?, level=?, updated_at=? WHERE user_id=?",
                newBal, newXp, newLevel, Timestamp.from(now), userId);
        jdbc.update("""
                INSERT INTO reward_transactions (id, user_id, tx_type, reward_code, source_event, coins_delta, xp_delta, balance_after, idempotency_key, is_synthetic, note, created_at)
                VALUES (?, ?, 'EARN', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), userId, rewardCode, sourceEvent, coins, xp, newBal,
                idempotencyKey, synthetic, note, Timestamp.from(now));
        return true;
    }

    @Transactional
    public Map<String, Object> redeemCosmetic(UUID userId, String itemCode, String idempotencyKey) {
        String normCode = itemCode.trim().toUpperCase();
        String idem = (idempotencyKey == null || idempotencyKey.isBlank())
                ? "redeem:" + userId + ":" + normCode : idempotencyKey.trim();
        boolean synthetic = isSyntheticUser(userId);

        // Direct exclusive lock on wallet row serializes concurrent spends with zero S->X deadlock.
        var wallet = lockWallet(userId, synthetic);
        var items = jdbc.queryForList("SELECT code, name, coin_cost, active FROM cosmetic_items WHERE code = ?", normCode);
        if (items.isEmpty() || !Boolean.TRUE.equals(items.get(0).get("active"))) {
            throw ApiException.notFound("COSMETIC_NOT_FOUND", "This cosmetic item is not available.");
        }
        Integer owned = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_cosmetics WHERE user_id=? AND item_code=?", Integer.class, userId, normCode);
        if (owned != null && owned > 0) {
            throw ApiException.conflict("ALREADY_OWNED", "You already own this cosmetic item.");
        }
        long cost = ((Number) items.get(0).get("coin_cost")).longValue();
        long bal = ((Number) wallet.get("coin_balance")).longValue();
        if (bal < cost) {
            throw ApiException.conflict("INSUFFICIENT_COINS",
                    "You need " + (cost - bal) + " more PlayGrid Coins to unlock this item.");
        }

        long newBal = bal - cost;
        Instant now = clock.instant();
        jdbc.update("UPDATE user_reward_wallets SET coin_balance=?, updated_at=? WHERE user_id=?",
                newBal, Timestamp.from(now), userId);
        jdbc.update("INSERT INTO user_cosmetics (user_id, item_code, equipped, purchased_at) VALUES (?, ?, TRUE, ?)",
                userId, normCode, Timestamp.from(now));
        jdbc.update("""
                INSERT INTO reward_transactions (id, user_id, tx_type, reward_code, source_event, coins_delta, xp_delta, balance_after, idempotency_key, is_synthetic, note, created_at)
                VALUES (?, ?, 'REDEEM', ?, ?, ?, 0, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), userId, normCode, "COSMETIC:" + normCode, -cost, newBal,
                idem, synthetic, "Redeemed " + items.get(0).get("name"), Timestamp.from(now));
        audit.record(userId, "COSMETIC_REDEEMED", "COSMETIC", userId, Map.of("item", normCode, "cost", cost, "balanceAfter", newBal));
        return Map.of("itemCode", normCode, "coinBalance", newBal, "equipped", true);
    }

    @Transactional
    public Map<String, Object> redeemVoucher(UUID userId, String catalogCode, String idempotencyKey) {
        if (!demoVouchers) throw ApiException.notFound("NOT_AVAILABLE", "Test vouchers are unavailable.");
        String normCode = catalogCode == null ? "" : catalogCode.trim().toUpperCase();
        if (normCode.isEmpty()) {
            throw ApiException.badRequest("INVALID_VOUCHER", "Choose a valid voucher reward.");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length()>120)
            throw ApiException.badRequest("VOUCHER_KEY","Supply a retry key of up to 120 characters.");
        String idem = "test-voucher:" + userId + ":" + UUID.nameUUIDFromBytes(
                idempotencyKey.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        boolean synthetic = isSyntheticUser(userId);

        // Lock wallet row first to serialize concurrent redemptions cleanly.
        var wallet = lockWallet(userId, synthetic);

        // Check idempotency key so retried network requests never double-charge coins.
        var existing = jdbc.queryForList("""
                SELECT id, voucher_code, catalog_code, title, category, coins_spent, value_paise,
                       status, created_at, expires_at, used_at
                FROM user_reward_vouchers WHERE user_id=? AND idempotency_key IN (?,?)
                """, userId, idem, idempotencyKey.trim());
        if (!existing.isEmpty()) {
            if (!normCode.equals(existing.get(0).get("catalog_code")))
                throw ApiException.conflict("VOUCHER_KEY_REUSED","Start a new redemption for another item.");
            return Map.of(
                    "voucher", mapVoucherRow(existing.get(0), clock.instant()),
                    "coinBalance", ((Number) wallet.get("coin_balance")).longValue(),
                    "duplicate", true,
                    "testMode", true);
        }

        var catRows = jdbc.queryForList("""
                SELECT code, category, title, description, coin_cost, value_paise, valid_days, active
                FROM reward_voucher_catalog WHERE code = ?
                """, normCode);
        if (catRows.isEmpty() || !Boolean.TRUE.equals(catRows.get(0).get("active"))) {
            throw ApiException.notFound("VOUCHER_NOT_FOUND", "This voucher reward is currently unavailable.");
        }
        var cat = catRows.get(0);
        long cost = ((Number) cat.get("coin_cost")).longValue();
        long valuePaise = ((Number) cat.get("value_paise")).longValue();
        int validDays = ((Number) cat.get("valid_days")).intValue();
        String title = str(cat.get("title"));
        String category = str(cat.get("category"));
        long bal = ((Number) wallet.get("coin_balance")).longValue();
        if (bal < cost) {
            throw ApiException.conflict("INSUFFICIENT_COINS",
                    "You need " + (cost - bal) + " more PlayGrid Coins to redeem " + title + ".");
        }

        long newBal = bal - cost;
        Instant now = clock.instant();
        Instant expiresAt = now.plus(Duration.ofDays(validDays));
        UUID voucherId = UUID.randomUUID();
        String voucherCode = generateVoucherCode();

        jdbc.update("UPDATE user_reward_wallets SET coin_balance=?, updated_at=? WHERE user_id=?",
                newBal, Timestamp.from(now), userId);
        jdbc.update("""
                INSERT INTO user_reward_vouchers
                  (id, voucher_code, user_id, catalog_code, title, category, coins_spent, value_paise, status, idempotency_key, is_synthetic, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?)
                """, voucherId, voucherCode, userId, normCode, title, category, cost, valuePaise,
                idem, synthetic, Timestamp.from(now), Timestamp.from(expiresAt));
        jdbc.update("""
                INSERT INTO reward_transactions
                  (id, user_id, tx_type, reward_code, source_event, coins_delta, xp_delta, balance_after, idempotency_key, is_synthetic, note, created_at)
                VALUES (?, ?, 'REDEEM', NULL, ?, ?, 0, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), userId, "VOUCHER:" + voucherId, -cost, newBal,
                "tx:" + idem, synthetic,
                "Redeemed " + title + " (" + voucherCode + ", test-mode voucher)",
                Timestamp.from(now));
        audit.record(userId, "VOUCHER_REDEEMED", "VOUCHER", voucherId,
                Map.of("catalog", normCode, "code", voucherCode, "cost", cost, "valuePaise", valuePaise, "balanceAfter", newBal));

        Map<String, Object> voucher = new LinkedHashMap<>();
        voucher.put("id", voucherId);
        voucher.put("voucherCode", voucherCode);
        voucher.put("catalogCode", normCode);
        voucher.put("title", title);
        voucher.put("category", category);
        voucher.put("coinsSpent", cost);
        voucher.put("valuePaise", valuePaise);
        voucher.put("status", "ACTIVE");
        voucher.put("createdAt", now.toString());
        voucher.put("expiresAt", expiresAt.toString());
        voucher.put("usedAt", null);
        voucher.put("testMode", true);
        return Map.of("voucher", voucher, "coinBalance", newBal, "duplicate", false, "testMode", true);
    }

    @Transactional
    public Map<String, Object> markVoucherUsed(UUID userId, UUID voucherId) {
        if (!demoVouchers) throw ApiException.notFound("NOT_AVAILABLE", "Test vouchers are unavailable.");
        var rows = jdbc.queryForList("""
                SELECT id, user_id, voucher_code, catalog_code, title, category, coins_spent, value_paise,
                       status, created_at, expires_at, used_at
                FROM user_reward_vouchers WHERE id = ? FOR UPDATE
                """, voucherId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("VOUCHER_NOT_FOUND", "Voucher not found.");
        }
        var row = rows.get(0);
        if (!userId.equals(SqlUuid.from(row.get("user_id")))) {
            throw ApiException.forbidden("VOUCHER_FORBIDDEN", "You can only manage your own vouchers.");
        }
        Instant now = clock.instant();
        String status = str(row.get("status"));
        Instant expiresAt = toInstant(row.get("expires_at"));
        if (!"ACTIVE".equals(status)) {
            throw ApiException.conflict("VOUCHER_NOT_ACTIVE", "This voucher has already been " + status.toLowerCase() + ".");
        }
        if (expiresAt.isBefore(now)) {
            jdbc.update("UPDATE user_reward_vouchers SET status='EXPIRED' WHERE id=?", voucherId);
            throw ApiException.conflict("VOUCHER_EXPIRED", "This voucher has expired.");
        }
        jdbc.update("UPDATE user_reward_vouchers SET status='USED', used_at=? WHERE id=?",
                Timestamp.from(now), voucherId);
        row.put("status", "USED");
        row.put("used_at", Timestamp.from(now));
        audit.record(userId, "VOUCHER_MARKED_USED", "VOUCHER", voucherId,
                Map.of("code", str(row.get("voucher_code"))));
        return mapVoucherRow(row, now);
    }

    private String generateVoucherCode() {
        StringBuilder sb = new StringBuilder("PG-VCH-");
        for (int i = 0; i < 8; i++) {
            sb.append(VOUCHER_CHARS[RNG.nextInt(VOUCHER_CHARS.length)]);
        }
        return sb.toString();
    }

    private Map<String, Object> mapVoucherRow(Map<String, Object> r, Instant now) {
        Instant expiresAt = toInstant(r.get("expires_at"));
        String status = str(r.get("status"));
        if ("ACTIVE".equals(status) && expiresAt.isBefore(now)) {
            status = "EXPIRED";
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", SqlUuid.from(r.get("id")));
        m.put("voucherCode", str(r.get("voucher_code")));
        m.put("catalogCode", str(r.get("catalog_code")));
        m.put("title", str(r.get("title")));
        m.put("category", str(r.get("category")));
        m.put("coinsSpent", ((Number) r.get("coins_spent")).longValue());
        m.put("valuePaise", ((Number) r.get("value_paise")).longValue());
        m.put("status", status);
        m.put("createdAt", toInstant(r.get("created_at")).toString());
        m.put("expiresAt", expiresAt.toString());
        m.put("usedAt", r.get("used_at") == null ? null : toInstant(r.get("used_at")).toString());
        m.put("testMode", true);
        return m;
    }

    @Transactional
    public Map<String, Object> setCosmeticEquipped(UUID userId, String itemCode, boolean equip) {
        String normCode = itemCode.trim().toUpperCase();
        int updated = jdbc.update("UPDATE user_cosmetics SET equipped=? WHERE user_id=? AND item_code=?",
                equip, userId, normCode);
        if (updated == 0) {
            throw ApiException.notFound("COSMETIC_NOT_OWNED", "Unlock this cosmetic before equipping it.");
        }
        return Map.of("itemCode", normCode, "equipped", equip);
    }

    @Transactional
    public Map<String, Object> adminAdjust(UUID actorId, UUID targetUserId, long coinsDelta, long xpDelta,
                                           String reason, String idempotencyKey) {
        if (coinsDelta == 0 && xpDelta == 0) {
            throw ApiException.badRequest("EMPTY_ADJUSTMENT", "Provide a non-zero coin or XP adjustment.");
        }
        boolean synthetic = isSyntheticUser(targetUserId);
        var dup = jdbc.queryForList("SELECT id, balance_after FROM reward_transactions WHERE idempotency_key=?", idempotencyKey);
        if (!dup.isEmpty()) {
            return Map.of("transactionId", dup.get(0).get("id"), "duplicate", true, "balanceAfter", dup.get(0).get("balance_after"));
        }
        var wallet = lockWallet(targetUserId, synthetic);
        long newBal = ((Number) wallet.get("coin_balance")).longValue() + coinsDelta;
        long newXp = Math.max(0L, ((Number) wallet.get("xp_total")).longValue() + xpDelta);
        if (newBal < 0) {
            throw ApiException.conflict("NEGATIVE_BALANCE", "Adjustment would make coin balance negative.");
        }
        int newLevel = levelForXp(newXp);
        UUID txId = UUID.randomUUID();
        Instant now = clock.instant();
        String type = coinsDelta < 0 || xpDelta < 0 ? "REVERSAL" : "ADJUST";
        jdbc.update("UPDATE user_reward_wallets SET coin_balance=?, xp_total=?, level=?, updated_at=? WHERE user_id=?",
                newBal, newXp, newLevel, Timestamp.from(now), targetUserId);
        jdbc.update("""
                INSERT INTO reward_transactions (id, user_id, tx_type, reward_code, source_event, coins_delta, xp_delta, balance_after, idempotency_key, is_synthetic, note, actor_user_id, created_at)
                VALUES (?, ?, ?, NULL, 'ADMIN_ADJUSTMENT', ?, ?, ?, ?, ?, ?, ?, ?)
                """, txId, targetUserId, type, coinsDelta, xpDelta, newBal,
                idempotencyKey, synthetic, reason, actorId, Timestamp.from(now));
        audit.record(actorId, "REWARD_" + type, "USER", targetUserId, Map.of("coinsDelta", coinsDelta, "xpDelta", xpDelta, "reason", reason));
        return Map.of("transactionId", txId, "coinBalance", newBal, "xpTotal", newXp, "level", newLevel);
    }

    @Transactional
    public void reviewPrivacy(UUID userId) {
        jdbc.update("UPDATE player_profiles SET privacy_reviewed_at = COALESCE(privacy_reviewed_at, ?), updated_at=? WHERE user_id=?",
                Timestamp.from(clock.instant()), Timestamp.from(clock.instant()), userId);
        evaluateProfileCompletion(userId, true);
    }

    @Transactional
    public void updateReminderPrefs(UUID userId, Integer snoozeHours, Boolean dismissed, Boolean disabled,
                                    String timezone, Integer quietStart, Integer quietEnd) {
        ensureWallet(userId, isSyntheticUser(userId));
        Instant now = clock.instant();
        if (snoozeHours != null && snoozeHours > 0) {
            jdbc.update("UPDATE profile_reminder_state SET snoozed_until=?, updated_at=? WHERE user_id=?",
                    Timestamp.from(now.plus(Duration.ofHours(Math.min(snoozeHours, 336)))), Timestamp.from(now), userId);
        }
        if (dismissed != null) {
            jdbc.update("UPDATE profile_reminder_state SET dismissed=?, updated_at=? WHERE user_id=?", dismissed, Timestamp.from(now), userId);
        }
        if (disabled != null) {
            jdbc.update("UPDATE profile_reminder_state SET disabled=?, updated_at=? WHERE user_id=?", disabled, Timestamp.from(now), userId);
        }
        if (timezone != null && !timezone.isBlank()) {
            try {
                ZoneId.of(timezone.trim());
            } catch (java.time.DateTimeException ex) {
                throw ApiException.badRequest("INVALID_TIMEZONE", "Provide a valid IANA timezone such as Asia/Kolkata.");
            }
            jdbc.update("UPDATE profile_reminder_state SET timezone=?, updated_at=? WHERE user_id=?", timezone.trim(), Timestamp.from(now), userId);
        }
        if (quietStart != null && quietEnd != null && quietStart >= 0 && quietStart <= 23 && quietEnd >= 0 && quietEnd <= 23) {
            jdbc.update("UPDATE profile_reminder_state SET quiet_start_hour=?, quiet_end_hour=?, updated_at=? WHERE user_id=?",
                    quietStart, quietEnd, Timestamp.from(now), userId);
        }
    }

    /** Controlled-clock testable reminder scheduler (24h, 3d, 7d, 14d max; stops permanently after final or 100%). */
    @Transactional
    public int processDueReminders(Instant now) {
        // Ensure enabled non-synthetic users who registered without visiting /rewards or /profile still have state rows.
        jdbc.update("""
                INSERT IGNORE INTO profile_reminder_state (user_id, is_synthetic, updated_at)
                SELECT u.id, COALESCE(p.is_synthetic, FALSE), ?
                FROM users u LEFT JOIN player_profiles p ON p.user_id = u.id
                WHERE u.enabled = TRUE AND NOT EXISTS (SELECT 1 FROM profile_reminder_state s WHERE s.user_id=u.id)
                """, Timestamp.from(now));
        var candidates = jdbc.queryForList("""
                SELECT u.id, u.created_at, s.completed_once, s.reminders_sent, s.last_sent_at,
                       s.snoozed_until, s.dismissed, s.disabled, s.timezone, s.quiet_start_hour, s.quiet_end_hour
                FROM users u
                JOIN profile_reminder_state s ON s.user_id = u.id
                WHERE u.enabled = TRUE AND s.is_synthetic = FALSE
                  AND s.completed_once = FALSE AND s.dismissed = FALSE AND s.disabled = FALSE
                  AND s.reminders_sent < 4 AND (s.snoozed_until IS NULL OR s.snoozed_until<=?)
                  AND TIMESTAMPDIFF(HOUR,u.created_at,?) >= CASE s.reminders_sent
                      WHEN 0 THEN 24 WHEN 1 THEN 72 WHEN 2 THEN 168 ELSE 336 END
                """,Timestamp.from(now),Timestamp.from(now));
        int sent = 0;
        for (Map<String, Object> c : candidates) {
            UUID userId = SqlUuid.from(c.get("id").toString());
            if (c.get("snoozed_until") != null && toInstant(c.get("snoozed_until")).isAfter(now)) {
                continue;
            }
            String tz = (String) c.get("timezone");
            int qStart = ((Number) c.get("quiet_start_hour")).intValue();
            int qEnd = ((Number) c.get("quiet_end_hour")).intValue();
            int localHour = ZonedDateTime.ofInstant(now, safeZone(tz)).getHour();
            boolean inQuiet = qStart > qEnd ? (localHour >= qStart || localHour < qEnd) : (localHour >= qStart && localHour < qEnd);
            if (inQuiet) continue;

            CompletionStatus comp = evaluateProfileCompletion(userId, false);
            if (comp.percentage() >= 100) {
                jdbc.update("UPDATE profile_reminder_state SET completed_once=TRUE, updated_at=? WHERE user_id=?", Timestamp.from(now), userId);
                continue;
            }
            int nextStage = ((Number) c.get("reminders_sent")).intValue() + 1;
            Instant registeredAt = toInstant(c.get("created_at"));
            long requiredHours = STAGE_DELAY_HOURS[nextStage - 1];
            if (Duration.between(registeredAt, now).toHours() < requiredHours) {
                continue;
            }
            String msg = switch (nextStage) {
                case 1 -> "You're almost ready to play. " + (comp.nextActionMessage() != null ? comp.nextActionMessage() : "Complete your sports profile.");
                case 2 -> "Your profile is " + comp.percentage() + "% complete. Finish setup so local teams can discover you.";
                case 3 -> "Your profile is " + comp.percentage() + "% complete — " + comp.coinsRemainingProfile() + " PlayGrid Coins remain waiting.";
                default -> "Final reminder: finish your sports profile whenever you're ready. We won't send further automatic reminders.";
            };
            UUID notifId = UUID.randomUUID();
            String deepLink = "/profile?tab=EDIT" + (comp.nextActionCode() != null ? "&focus=" + comp.nextActionCode() : "");
            int logged = jdbc.update("""
                    INSERT IGNORE INTO profile_reminder_log (id, user_id, stage, notification_id, message, sent_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), userId, nextStage, notifId, msg, Timestamp.from(now));
            if (logged == 0) continue; // Duplicate scheduler execution guard!

            jdbc.update("""
                    INSERT INTO notifications (id, recipient_user_id, category, severity, title, body, action_link, reference_type, reference_id, simulated, produced_at, created_at)
                    VALUES (?, ?, 'PROFILE', 'INFO', ?, ?, ?, 'PROFILE_REMINDER', ?, FALSE, ?, ?)
                    """, notifId, userId, "Complete your PlayGrid profile (" + comp.percentage() + "%)", msg, deepLink,
                    userId, Timestamp.from(now), Timestamp.from(now));
            jdbc.update("UPDATE profile_reminder_state SET reminders_sent=?, last_sent_at=?, updated_at=? WHERE user_id=?",
                    nextStage, Timestamp.from(now), Timestamp.from(now), userId);
            sent++;
        }
        return sent;
    }

    @Scheduled(fixedDelay = 3_600_000L)
    public void scheduledReminders() {
        try {
            processDueReminders(clock.instant());
        } catch (Exception ex) {
            log.debug("Reminder sweep skipped: {}", ex.getMessage());
        }
    }

    @Transactional
    public Map<String, Object> summary(UUID userId) {
        CompletionStatus comp = evaluateProfileCompletion(userId, false);
        boolean synthetic = isSyntheticUser(userId);
        ensureWallet(userId, synthetic);
        var wallet = jdbc.queryForMap("SELECT coin_balance, xp_total, level FROM user_reward_wallets WHERE user_id=?", userId);
        int level = ((Number) wallet.get("level")).intValue();
        long xp = ((Number) wallet.get("xp_total")).longValue();
        long bal = ((Number) wallet.get("coin_balance")).longValue();

        var claimed = Set.copyOf(jdbc.queryForList("SELECT reward_code FROM user_reward_claims WHERE user_id=?", String.class, userId));
        var catalog = jdbc.query("SELECT code, category, title, description, coins, xp FROM reward_catalog WHERE active=TRUE ORDER BY category, coins",
                (r, i) -> Map.<String, Object>of(
                        "code", r.getString("code"),
                        "category", r.getString("category"),
                        "title", r.getString("title"),
                        "description", r.getString("description"),
                        "coins", r.getLong("coins"),
                        "xp", r.getLong("xp"),
                        "claimed", claimed.contains(r.getString("code"))));

        var owned = new LinkedHashMap<String, Boolean>();
        jdbc.query("SELECT item_code, equipped FROM user_cosmetics WHERE user_id=?",
                rs -> { owned.put(rs.getString("item_code"), rs.getBoolean("equipped")); }, userId);
        var cosmetics = jdbc.query("SELECT code, item_type, name, description, coin_cost FROM cosmetic_items WHERE active=TRUE ORDER BY coin_cost",
                (r, i) -> Map.<String, Object>of(
                        "code", r.getString("code"),
                        "itemType", r.getString("item_type"),
                        "name", r.getString("name"),
                        "description", r.getString("description"),
                        "coinCost", r.getLong("coin_cost"),
                        "owned", owned.containsKey(r.getString("code")),
                        "equipped", Boolean.TRUE.equals(owned.get(r.getString("code")))));

        var history = jdbc.query("""
                SELECT id, tx_type, reward_code, coins_delta, xp_delta, balance_after, note, created_at
                FROM reward_transactions WHERE user_id=? ORDER BY created_at DESC LIMIT 40
                """, (r, i) -> Map.<String, Object>of(
                        "id", SqlUuid.get(r, "id"),
                        "txType", r.getString("tx_type"),
                        "rewardCode", r.getString("reward_code") == null ? "" : r.getString("reward_code"),
                        "coinsDelta", r.getLong("coins_delta"),
                        "xpDelta", r.getLong("xp_delta"),
                        "balanceAfter", r.getLong("balance_after"),
                        "note", r.getString("note") == null ? "" : r.getString("note"),
                        "createdAt", r.getTimestamp("created_at").toInstant().toString()), userId);

        var achievements = jdbc.query("SELECT badge_code, title, unlocked_at FROM user_achievements WHERE user_id=? ORDER BY unlocked_at DESC",
                (r, i) -> Map.<String, Object>of(
                        "badgeCode", r.getString("badge_code"),
                        "title", r.getString("title"),
                        "unlockedAt", r.getTimestamp("unlocked_at").toInstant().toString()), userId);

        var reminder = jdbc.queryForMap("SELECT completed_once, reminders_sent, dismissed, disabled, timezone, quiet_start_hour, quiet_end_hour FROM profile_reminder_state WHERE user_id=?", userId);
        Instant now = clock.instant();
        var voucherCatalog = !demoVouchers ? List.of() : jdbc.query("""
                SELECT code, category, title, description, coin_cost, value_paise, valid_days
                FROM reward_voucher_catalog WHERE active=TRUE ORDER BY coin_cost, code
                """, (r, i) -> Map.<String, Object>of(
                        "code", r.getString("code"),
                        "category", r.getString("category"),
                        "title", r.getString("title"),
                        "description", r.getString("description"),
                        "coinCost", r.getLong("coin_cost"),
                        "valuePaise", r.getLong("value_paise"),
                        "validDays", r.getInt("valid_days"),
                        "testMode", true));
        var vouchers = !demoVouchers ? List.of() : jdbc.queryForList("""
                SELECT id, voucher_code, catalog_code, title, category, coins_spent, value_paise,
                       status, created_at, expires_at, used_at
                FROM user_reward_vouchers WHERE user_id=? ORDER BY FIELD(status,'ACTIVE','USED','EXPIRED'), created_at DESC LIMIT 40
                """, userId).stream().map(row -> mapVoucherRow(row, now)).toList();

        return Map.<String, Object>ofEntries(
                Map.entry("coinBalance", bal),
                Map.entry("xpTotal", xp),
                Map.entry("level", level),
                Map.entry("nextLevelXp", nextLevelXp(level)),
                Map.entry("isSynthetic", synthetic),
                Map.entry("notice", "Coins have no monetary value. Test vouchers do not change booking prices or standings."),
                Map.entry("completion", comp),
                Map.entry("catalog", catalog),
                Map.entry("cosmetics", cosmetics),
                Map.entry("voucherCatalog", voucherCatalog),
                Map.entry("vouchers", vouchers),
                Map.entry("history", history),
                Map.entry("achievements", achievements),
                Map.entry("reminders", reminder));
    }

    public Map<String, Object> analytics() {
        long genuineCoins = jdbc.queryForObject("SELECT COALESCE(SUM(coins_delta), 0) FROM reward_transactions WHERE is_synthetic = FALSE AND tx_type='EARN'", Long.class);
        long syntheticCoins = jdbc.queryForObject("SELECT COALESCE(SUM(coins_delta), 0) FROM reward_transactions WHERE is_synthetic = TRUE AND tx_type='EARN'", Long.class);
        long genuineTx = jdbc.queryForObject("SELECT COUNT(*) FROM reward_transactions WHERE is_synthetic = FALSE", Long.class);
        long syntheticTx = jdbc.queryForObject("SELECT COUNT(*) FROM reward_transactions WHERE is_synthetic = TRUE", Long.class);
        return Map.of("genuineCoinsIssued", genuineCoins, "syntheticCoinsIssued", syntheticCoins,
                "genuineTransactionCount", genuineTx, "syntheticTransactionCount", syntheticTx);
    }

    private Instant toInstant(Object v) {
        if (v instanceof Instant i) return i;
        if (v instanceof Timestamp ts) return ts.toInstant();
        if (v instanceof java.time.LocalDateTime ldt) return ldt.toInstant(java.time.ZoneOffset.UTC);
        if (v instanceof java.time.OffsetDateTime odt) return odt.toInstant();
        return Instant.parse(v.toString());
    }

    private ZoneId safeZone(String tz) {
        try {
            return tz == null || tz.isBlank() ? ZoneId.of("Asia/Kolkata") : ZoneId.of(tz.trim());
        } catch (java.time.DateTimeException ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    private String str(Object v) {
        return v == null ? "" : v.toString().trim();
    }
}
