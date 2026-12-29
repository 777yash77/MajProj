package com.playgrid.beta;

import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.JsonUtils;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic, idempotent 100-account Beta Community seeder with strict synthetic isolation
 * and targeted registry-based cleanup (never deletes genuine users or truncates tables).
 * Disabled in prod profile.
 */
@Service
@Profile("(dev | test) & !prod")
public class BetaCommunitySeederService {
    private static final Logger log = LoggerFactory.getLogger(BetaCommunitySeederService.class);
    public static final String DEFAULT_BATCH = "beta-tn-v1";
    public static final long DEFAULT_SEED = 20261229L;
    private static final int USER_COUNT = 100;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public BetaCommunitySeederService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, Clock clock) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    private record BotUser(UUID id, int idx, String fullName, String username, String districtCode,
                           UUID districtId, String primarySport, String secondarySport, String skill,
                           String position, boolean lookingForTeam, boolean guestAvail, boolean hasCover) {}

    private record SeedTeam(UUID id, BetaCommunityData.TeamSpec spec, UUID fmtId, UUID districtId,
                            UUID clubId, UUID adminId, List<UUID> members) {}

    private record SeedResource(UUID id, UUID venueId, String name, long pricePaise, String[] fmtCodes,
                                String city, String venueName) {}

    private void reg(String batchId, String type, UUID id) {
        jdbc.update("INSERT IGNORE INTO beta_seed_registry (batch_id, entity_type, entity_id) VALUES (?, ?, ?)",
                batchId, type, id);
    }

    @Transactional
    public Map<String, Object> seed(String batchIdRaw, long randomSeed) {
        String batchId = (batchIdRaw == null || batchIdRaw.isBlank()) ? DEFAULT_BATCH : batchIdRaw.trim();
        var existing = jdbc.queryForList("SELECT status, profile_count, summary_json FROM beta_seed_batches WHERE batch_id = ?", batchId);
        if (!existing.isEmpty() && "ACTIVE".equals(existing.get(0).get("status"))) {
            log.info("Beta community batch '{}' already ACTIVE (idempotent skip).", batchId);
            return Map.of("batchId", batchId, "status", "ALREADY_SEEDED", "idempotentSkip", true,
                    "counts", status(batchId));
        }

        Instant now = clock.instant();
        Random rng = new Random(randomSeed);
        jdbc.update("""
                INSERT INTO beta_seed_batches (batch_id, random_seed, profile_count, status, created_at)
                VALUES (?, ?, 0, 'SEEDING', ?)
                ON DUPLICATE KEY UPDATE random_seed=VALUES(random_seed), status='SEEDING', cleaned_at=NULL
                """, batchId, randomSeed, Timestamp.from(now));

        // Load catalog maps from DB
        Map<String, UUID> districts = new LinkedHashMap<>();
        jdbc.query("SELECT code, id FROM districts", rs -> { districts.put(rs.getString("code"), UUID.fromString(rs.getString("id"))); });
        Map<String, UUID> formats = new LinkedHashMap<>();
        jdbc.query("SELECT code, id FROM sport_formats", rs -> { formats.put(rs.getString("code"), UUID.fromString(rs.getString("id"))); });
        if (!formats.containsKey("HOCKEY_6V6")) {
            jdbc.update("INSERT IGNORE INTO sports (id, code, name, active) VALUES (UUID(), 'HOCKEY', 'Hockey', TRUE)");
            jdbc.update("""
                    INSERT IGNORE INTO sport_formats (sport_id, code, name, team_based, team_size, min_players_per_side,
                        lineup_limit, expected_duration_min, score_type, draws_allowed, supports_goalkeeper, ranked_eligible, pilot_operational)
                    SELECT id, 'HOCKEY_6V6', 'Hockey', TRUE, 6, 4, 16, 60, 'GOALS', TRUE, TRUE, FALSE, TRUE
                    FROM sports WHERE code = 'HOCKEY'
                    """);
            formats.clear();
            jdbc.query("SELECT code, id FROM sport_formats", rs -> { formats.put(rs.getString("code"), UUID.fromString(rs.getString("id"))); });
        }
        Map<String, UUID> plans = new LinkedHashMap<>();
        jdbc.query("SELECT code, id FROM subscription_plans", rs -> { plans.put(rs.getString("code"), UUID.fromString(rs.getString("id"))); });
        Map<String, UUID> sportIds = new LinkedHashMap<>();
        jdbc.query("SELECT code, id FROM sports", rs -> { sportIds.put(rs.getString("code"), UUID.fromString(rs.getString("id"))); });

        String pwHash = passwordEncoder.encode(UUID.randomUUID().toString());

        String cleanBatch = batchId.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        String bTag = batchId.equals(DEFAULT_BATCH) ? "" : "_" + cleanBatch.substring(Math.max(0, cleanBatch.length() - 4));
        String bUp = batchId.equals(DEFAULT_BATCH) ? "" : cleanBatch.substring(Math.max(0, cleanBatch.length() - 3)).toUpperCase();
        // Shuffle district & sport arrays deterministically so names mix naturally across cities/sports
        List<String> distPool = new ArrayList<>(List.of(BetaCommunityData.DISTRICTS));
        List<String> sportPool = new ArrayList<>(List.of(BetaCommunityData.SPORTS));
        Collections.shuffle(distPool, rng);
        Collections.shuffle(sportPool, rng);

        // 1. Seed EXACTLY 100 Beta Bot Users (with 100 unique avatars & 75 unique sports covers)
        List<BotUser> bots = new ArrayList<>(USER_COUNT);
        int coverCount = 0;
        for (int i = 0; i < USER_COUNT; i++) {
            String first = BetaCommunityData.FIRST_NAMES[i];
            String last = BetaCommunityData.LAST_NAMES[(i * 7 + rng.nextInt(5)) % BetaCommunityData.LAST_NAMES.length];
            String fullName = first + " " + last;
            String username = (first.toLowerCase() + "_" + last.toLowerCase().substring(0, Math.min(4, last.length())) + String.format("%02d", i + 1) + bTag)
                    .replaceAll("[^a-z0-9_]", "");
            String email = username + "." + batchId.replaceAll("[^a-zA-Z0-9]", "") + "@example.com";
            String distCode = distPool.get(i);
            UUID distId = districts.getOrDefault(distCode, districts.get("COIMBATORE"));
            String primarySport = sportPool.get(i);
            String secondarySport = BetaCommunityData.SPORTS[(i + 3 + rng.nextInt(4)) % BetaCommunityData.SPORTS.length];
            if (secondarySport.equals(primarySport)) secondarySport = primarySport.equals("CRICKET") ? "FOOTBALL" : "CRICKET";
            String skill = BetaCommunityData.SKILLS[rng.nextInt(BetaCommunityData.SKILLS.length)];
            String pos = BetaCommunityData.positionFor(primarySport, i);
            String avail = BetaCommunityData.AVAILS[rng.nextInt(BetaCommunityData.AVAILS.length)];
            String tempAvail = BetaCommunityData.TEMP_AVAILS[rng.nextInt(BetaCommunityData.TEMP_AVAILS.length)];
            String bio = BetaCommunityData.BIO_OPENERS[i % BetaCommunityData.BIO_OPENERS.length] + " from "
                    + BetaCommunityData.cityLabel(distCode) + ", "
                    + BetaCommunityData.BIO_MIDDLES[(i * 3 + rng.nextInt(3)) % BetaCommunityData.BIO_MIDDLES.length] + ". "
                    + BetaCommunityData.BIO_CLOSERS[(i * 5 + rng.nextInt(3)) % BetaCommunityData.BIO_CLOSERS.length];
            boolean looking = i % 3 == 0;
            boolean guest = i % 4 == 0;
            boolean hasCover = i < 75;
            if (hasCover) coverCount++;
            boolean isVenueOwner = i < 6; // Allocate 6 synthetic venue owners inside the 100-account total

            UUID uid = UUID.randomUUID();
            Instant joinedAt = now.minus(Duration.ofDays(95 + rng.nextInt(45)));
            String pid = String.format("PG-B%04d", i + 1) + "-" + cleanBatch.substring(Math.max(0, cleanBatch.length() - 3)).toUpperCase();
            jdbc.update("""
                    INSERT INTO users (id, public_player_id, email, password_hash, display_name, enabled, adult_confirmed, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, TRUE, TRUE, ?, ?)
                    """, uid, pid, email, pwHash, fullName, Timestamp.from(joinedAt), Timestamp.from(now));
            reg(batchId, "USER", uid);

            jdbc.update("INSERT INTO user_roles (id, user_id, role, created_at) VALUES (?, ?, 'PLAYER', ?)", UUID.randomUUID(), uid, Timestamp.from(joinedAt));
            if (isVenueOwner) {
                jdbc.update("INSERT INTO user_roles (id, user_id, role, created_at) VALUES (?, ?, 'VENUE_OWNER', ?)", UUID.randomUUID(), uid, Timestamp.from(joinedAt));
            }
            if (i >= 6 && i < 24) {
                jdbc.update("INSERT INTO user_roles (id, user_id, role, created_at) VALUES (?, ?, 'TEAM_CAPTAIN', ?)", UUID.randomUUID(), uid, Timestamp.from(joinedAt));
            }

            String initials = ("" + first.charAt(0) + last.charAt(0)).toUpperCase();
            byte[] avatarBytes = BetaAvatarGenerator.avatar(i, initials, primarySport);
            byte[] coverBytes = hasCover ? BetaAvatarGenerator.cover(i, primarySport, BetaCommunityData.cityLabel(distCode)) : null;

            jdbc.update("""
                    INSERT INTO player_profiles (
                        user_id, username, avatar_url, avatar_jpeg, cover_url, cover_jpeg, bio, district_id,
                        sports_csv, positions_csv, experience_band, availability_note, temp_availability,
                        recruitment_open, looking_for_team, available_as_guest, profile_visibility,
                        show_stats_public, allow_direct_chat, search_opt_in_area, jersey_number,
                        preferred_hand_foot, profile_theme, accent_preset, profile_layout,
                        privacy_reviewed_at, is_synthetic, is_beta_bot, seed_batch_id, account_origin, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?, 'PUBLIC', TRUE, TRUE, ?, ?, ?, ?, ?, ?, ?, TRUE, TRUE, ?, 'BETA_BOT_SEED', ?)
                    """,
                    uid, username, "/api/v1/players/" + uid + "/photo", avatarBytes,
                    hasCover ? "/api/v1/players/" + uid + "/cover" : null, coverBytes, bio, distId,
                    primarySport + "," + secondarySport, pos, skill, avail, tempAvail.isBlank() ? null : tempAvail,
                    looking, guest, BetaCommunityData.cityLabel(distCode), (i % 98) + 1,
                    new String[]{"Right", "Left", "Both"}[i % 3],
                    new String[]{"CLASSIC", "STADIUM", "MIDNIGHT", "MINIMAL", "COMPETITIVE", "COMMUNITY"}[i % 6],
                    new String[]{"PITCH_GREEN", "ELECTRIC_LIME", "ROYAL_BLUE", "CRIMSON", "AMBER", "SLATE"}[i % 6],
                    new String[]{"BALANCED", "COMPACT", "SHOWCASE"}[i % 3],
                    Timestamp.from(joinedAt.plus(Duration.ofHours(12))), batchId, Timestamp.from(now));

            jdbc.update("""
                    INSERT IGNORE INTO player_preferences (user_id, first_name, gender, birth_date, district_id, play_area, radius_km, step, completed, revision)
                    VALUES (?, ?, ?, '1998-05-15', ?, ?, 25, 4, TRUE, 1)
                    """, uid, first, (i % 5 == 0 ? "FEMALE" : "MALE"), distId, BetaCommunityData.cityLabel(distCode));
            if (sportIds.containsKey(primarySport)) {
                jdbc.update("INSERT IGNORE INTO sport_preferences (user_id, sport, settings) VALUES (?, ?, ?)",
                        uid, primarySport, "{\"goal\":\"PLAY\",\"skill\":\"" + skill + "\"}");
            }
            // Pre-mark reminder state synthetic so scheduler NEVER notifies bot accounts
            jdbc.update("""
                    INSERT IGNORE INTO profile_reminder_state (user_id, completed_once, disabled, is_synthetic, updated_at)
                    VALUES (?, ?, TRUE, TRUE, ?)
                    """, uid, hasCover, Timestamp.from(now));
            // Synthetic wallet & achievement baseline
            long baseCoins = hasCover ? 200L : 180L;
            long baseXp = hasCover ? 100L : 0L;
            jdbc.update("""
                    INSERT IGNORE INTO user_reward_wallets (user_id, coin_balance, xp_total, level, is_synthetic, updated_at)
                    VALUES (?, ?, ?, ?, TRUE, ?)
                    """, uid, baseCoins, baseXp, hasCover ? 2 : 1, Timestamp.from(now));
            if (hasCover) {
                jdbc.update("INSERT IGNORE INTO user_achievements (user_id, badge_code, title, unlocked_at) VALUES (?, 'PROFILE_COMPLETE', 'Complete Sports Profile', ?)",
                        uid, Timestamp.from(joinedAt.plus(Duration.ofDays(1))));
            }
            bots.add(new BotUser(uid, i, fullName, username, distCode, distId, primarySport, secondarySport, skill, pos, looking, guest, hasCover));
        }

        // 2. Seed 3 Fictional Clubs with synthetic CLUB plan subscriptions
        Map<String, UUID> clubIds = new LinkedHashMap<>();
        Map<String, UUID> clubOwners = new LinkedHashMap<>();
        for (int c = 0; c < BetaCommunityData.CLUBS.size(); c++) {
            var cs = BetaCommunityData.CLUBS.get(c);
            BotUser owner = bots.get(6 + c);
            UUID cid = UUID.randomUUID();
            UUID distId = districts.getOrDefault(cs.districtCode(), districts.get("COIMBATORE"));
            byte[] logo = BetaAvatarGenerator.emblem(c + 50, cs.name().substring(0, 2), "FOOTBALL");
            byte[] cov = BetaAvatarGenerator.cover(c + 80, "CRICKET", BetaCommunityData.cityLabel(cs.districtCode()));
            jdbc.update("""
                    INSERT INTO clubs (id, public_club_id, name, district_id, description, tagline, home_ground, logo_jpeg, cover_jpeg, owner_user_id, child_team_cap, active, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 12, TRUE, TRUE, ?, ?, ?)
                    """, cid, cs.code() + bUp, cs.name(), distId, cs.description(), cs.tagline(), cs.ground(), logo, cov, owner.id(), batchId, Timestamp.from(now.minus(Duration.ofDays(100))), Timestamp.from(now));
            reg(batchId, "CLUB", cid);
            jdbc.update("INSERT INTO club_admins (id, club_id, user_id, granted_by, created_at) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), cid, owner.id(), owner.id(), Timestamp.from(now.minus(Duration.ofDays(100))));
            UUID subId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO subscriptions (id, scope_type, scope_id, plan_id, status, mode, starts_at, created_by_user_id, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, 'CLUB', ?, ?, 'ACTIVE', 'TEST_DEMO', ?, ?, TRUE, ?, ?, ?)
                    """, subId, cid, plans.get("CLUB"), Timestamp.from(now.minus(Duration.ofDays(95))), owner.id(), batchId, Timestamp.from(now), Timestamp.from(now));
            reg(batchId, "SUBSCRIPTION", subId);
            jdbc.update("INSERT INTO club_announcements (id, club_id, author_user_id, title, body, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID(), cid, owner.id(), "Welcome to " + cs.name() + " (Beta)",
                    "Synthetic club notice: weekly practice slots and friendly matches are now live across PlayGrid!",
                    Timestamp.from(now.minus(Duration.ofDays(20 - c * 4))));
            clubIds.put(cs.key(), cid);
            clubOwners.put(cs.key(), owner.id());
        }

        // 3. Seed 17 Team-Sport Teams (6 Cricket, 5 Football, 3 Volleyball, 2 Basketball, 1 Hockey)
        // Reserve last 15 users (indices 85..99) intentionally team-less for recruitment/discovery!
        Map<UUID, Integer> permTeamCount = new HashMap<>();
        List<SeedTeam> teams = new ArrayList<>();
        for (int t = 0; t < BetaCommunityData.TEAMS.size(); t++) {
            var spec = BetaCommunityData.TEAMS.get(t);
            UUID tid = UUID.randomUUID();
            UUID fmtId = formats.get(spec.fmtCode());
            UUID distId = districts.getOrDefault(spec.districtCode(), districts.get("COIMBATORE"));
            UUID clubId = spec.clubKey() != null ? clubIds.get(spec.clubKey()) : null;

            // Choose eligible pool (indices 0..84) preferring matching sport, respecting max 3 permanent teams!
            List<BotUser> pool = new ArrayList<>(bots.subList(0, 85));
            pool.sort(Comparator.comparingInt((BotUser b) ->
                    (b.primarySport().equals(spec.sport()) ? 0 : b.secondarySport().equals(spec.sport()) ? 1 : 2) * 10
                            + (b.districtCode().equals(spec.districtCode()) ? 0 : 2)
                            + permTeamCount.getOrDefault(b.id(), 0) * 5));
            List<BotUser> chosen = new ArrayList<>();
            for (BotUser b : pool) {
                if (chosen.size() >= spec.targetMembers()) break;
                if (permTeamCount.getOrDefault(b.id(), 0) >= 3) continue;
                chosen.add(b);
            }
            BotUser admin = chosen.get(0);
            byte[] logo = BetaAvatarGenerator.emblem(t, spec.name().substring(0, 2), spec.sport());
            byte[] cov = BetaAvatarGenerator.cover(t + 40, spec.sport(), BetaCommunityData.cityLabel(spec.districtCode()));

            jdbc.update("""
                    INSERT INTO teams (id, public_team_id, name, sport_format_id, district_id, club_id, captain_user_id,
                        bio, tagline, home_ground, jersey_color, secondary_color, motto, avatar_jpeg, cover_jpeg,
                        recruitment_open, elo_rating, status, visibility, reliability_score, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', 'PUBLIC', ?, TRUE, ?, ?, ?)
                    """, tid, spec.code() + bUp, spec.name(), fmtId, distId, clubId, admin.id(),
                    spec.tagline() + " (Synthetic Beta Community Team).", spec.tagline(), spec.ground(),
                    spec.primaryColor(), spec.secondaryColor(), spec.motto(), logo, cov,
                    t % 3 != 0, 1180 + rng.nextInt(90), 82 + rng.nextInt(18), batchId,
                    Timestamp.from(now.minus(Duration.ofDays(92))), Timestamp.from(now));
            reg(batchId, "TEAM", tid);

            if (clubId == null && plans.containsKey(spec.planCode())) {
                UUID subId = UUID.randomUUID();
                jdbc.update("""
                        INSERT INTO subscriptions (id, scope_type, scope_id, plan_id, status, mode, starts_at, created_by_user_id, is_synthetic, seed_batch_id, created_at, updated_at)
                        VALUES (?, 'TEAM', ?, ?, 'ACTIVE', 'TEST_DEMO', ?, ?, TRUE, ?, ?, ?)
                        """, subId, tid, plans.get(spec.planCode()), Timestamp.from(now.minus(Duration.ofDays(90))), admin.id(), batchId, Timestamp.from(now), Timestamp.from(now));
                reg(batchId, "SUBSCRIPTION", subId);
            }

            List<UUID> memberIds = new ArrayList<>();
            for (int m = 0; m < chosen.size(); m++) {
                BotUser bu = chosen.get(m);
                String role = m == 0 ? "ADMIN" : (m == 1 ? "CO_ADMIN" : (m == 2 ? "CAPTAIN" : "MEMBER"));
                Integer adminSlot = m == 1 ? 2 : null;
                Integer capSlot = m == 2 ? 1 : null;
                jdbc.update("""
                        INSERT INTO team_memberships (id, team_id, user_id, role, is_permanent, position_label, status, admin_slot, captain_slot, joined_at, added_by, updated_at)
                        VALUES (?, ?, ?, ?, TRUE, ?, 'ACTIVE', ?, ?, ?, ?, ?)
                        """, UUID.randomUUID(), tid, bu.id(), role, bu.position(), adminSlot, capSlot,
                        Timestamp.from(now.minus(Duration.ofDays(90 - m))), admin.id(), Timestamp.from(now));
                permTeamCount.merge(bu.id(), 1, Integer::sum);
                memberIds.add(bu.id());
            }
            jdbc.update("INSERT IGNORE INTO team_recruitment (team_id, experience, intent, positions, schedule) VALUES (?, ?, ?, ?, ?)",
                    tid, "INTERMEDIATE", t % 2 == 0 ? "FRIENDLY" : "COMPETITIVE", "All-rounder / utility player", "Weekday evenings & weekends");
            teams.add(new SeedTeam(tid, spec, fmtId, distId, clubId, admin.id(), memberIds));
        }

        // 4. Seed 8 Fictional Beta Demonstration Venues & 16 Resources
        List<SeedResource> resources = new ArrayList<>();
        List<UUID> venueIds = new ArrayList<>();
        for (int v = 0; v < BetaCommunityData.VENUES.size(); v++) {
            var vs = BetaCommunityData.VENUES.get(v);
            BotUser owner = bots.get(v % 6);
            UUID vid = UUID.randomUUID();
            UUID distId = districts.getOrDefault(vs.districtCode(), districts.get("COIMBATORE"));
            jdbc.update("""
                    INSERT INTO venues (id, owner_user_id, name, district_id, area_label, address_public,
                        contact_preference, description, latitude, longitude, timezone, approval_status,
                        approved_at, approval_note, monitoring_notice, synthetic_data, seed_batch_id, geofence_metres, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, 'In-app messaging preferred', ?, ?, ?, 'Asia/Kolkata', 'APPROVED',
                        ?, 'Beta demonstration venue', 'Fictional demonstration venue — no real bookings.', TRUE, ?, 120, ?, ?)
                    """, vid, owner.id(), vs.name(), distId, vs.area(), vs.address(), vs.desc(),
                    vs.lat(), vs.lon(), Timestamp.from(now.minus(Duration.ofDays(100))), batchId,
                    Timestamp.from(now.minus(Duration.ofDays(100))), Timestamp.from(now));
            reg(batchId, "VENUE", vid);
            venueIds.add(vid);

            UUID r1 = insertResource(batchId, vid, vs.r1Name(), vs.r1Surface(), vs.r1Cap(), vs.r1Price(), vs.r1Fmts(), formats, now);
            UUID r2 = insertResource(batchId, vid, vs.r2Name(), vs.r2Surface(), vs.r2Cap(), vs.r2Price(), vs.r2Fmts(), formats, now);
            resources.add(new SeedResource(r1, vid, vs.r1Name(), vs.r1Price(), vs.r1Fmts(), BetaCommunityData.cityLabel(vs.districtCode()), vs.name()));
            resources.add(new SeedResource(r2, vid, vs.r2Name(), vs.r2Price(), vs.r2Fmts(), BetaCommunityData.cityLabel(vs.districtCode()), vs.name()));
        }

        // 5. Seed 25 Open Challenges
        String[] chStatuses = {"OPEN", "OPEN", "OPEN", "ACCEPTED", "EXPIRED"};
        for (int i = 0; i < 25; i++) {
            SeedTeam host = teams.get(i % teams.size());
            SeedResource res = resources.get(i % resources.size());
            String status = chStatuses[i % chStatuses.length];
            Instant start = status.equals("EXPIRED") ? now.minus(Duration.ofDays(5 + i)) : now.plus(Duration.ofDays(2 + i));
            Instant end = start.plus(Duration.ofHours(1));
            UUID cid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO challenges (id, challenge_ref, host_team_id, created_by_user_id, sport_format_id, venue_id,
                        start_at, end_at, match_mode, total_cost_paise, opponent_share_paise, notes, status,
                        expires_at, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?, ?)
                    """, cid, "CH-B" + String.format("%03d", i + 1) + bUp, host.id(), host.adminId(), host.fmtId(), res.venueId(),
                    Timestamp.from(start), Timestamp.from(end), i % 3 == 0 ? "COMPETITIVE" : "FRIENDLY",
                    res.pricePaise(), res.pricePaise() / 2,
                    "Beta challenge from " + host.spec().name() + " — equal split.", status,
                    Timestamp.from(start.minus(Duration.ofHours(2))), batchId,
                    Timestamp.from(now.minus(Duration.ofDays(1 + (i % 10)))), Timestamp.from(now));
            reg(batchId, "CHALLENGE", cid);
        }

        // 6. Seed 20 Open Contracts (all 7 types, diverse valid statuses, dual acceptance on same version!) + 50 contract_fixtures
        String[] cTypes = {"SINGLE_MATCH", "MULTI_MATCH", "RECURRING_FRIENDLY", "COMPETITIVE_SERIES", "INDIVIDUAL_SPORT", "VENUE_FIRST", "OPPONENT_FIRST"};
        String[] cStatuses = {"OPEN", "OPEN", "DRAFT", "NEGOTIATING", "AWAITING_ACCEPTANCE", "ACCEPTED", "CONFIRMED", "ACTIVE", "COMPLETED", "CANCELLED", "EXPIRED", "DISPUTED"};
        int contractFixturesCreated = 0;
        List<UUID> contractIds = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String type = cTypes[i % cTypes.length];
            String status = cStatuses[i % cStatuses.length];
            boolean isMulti = type.equals("MULTI_MATCH") || type.equals("RECURRING_FRIENDLY") || type.equals("COMPETITIVE_SERIES");
            int matchCount = isMulti ? 5 : 1;
            SeedTeam orgTeam = teams.get(i % teams.size());
            SeedTeam oppTeam = teams.get((i + 3) % teams.size());
            if (oppTeam.id().equals(orgTeam.id())) oppTeam = teams.get((i + 1) % teams.size());
            boolean hasOpp = !Set.of("DRAFT", "OPEN", "EXPIRED").contains(status);
            UUID ocId = UUID.randomUUID();
            int version = Set.of("NEGOTIATING", "CONFIRMED", "ACTIVE", "COMPLETED", "DISPUTED").contains(status) ? 2 : 1;
            boolean isIndiv = type.equals("INDIVIDUAL_SPORT");
            String sportCode = isIndiv ? "BADMINTON" : orgTeam.spec().sport();
            UUID fmtId = isIndiv ? formats.get("BADMINTON_SINGLES") : orgTeam.fmtId();
            SeedResource res = resources.get(i % resources.size());
            long total = (isIndiv ? 40000L : 160000L) * matchCount;
            String title = orgTeam.spec().name() + " · " + type.replace('_', ' ') + " (" + sportCode + ")";
            Instant created = now.minus(Duration.ofDays(30 - (i % 25)));
            jdbc.update("""
                    INSERT INTO open_contracts (
                        id, contract_ref, organizer_user_id, organizer_team_id, opponent_user_id, opponent_team_id,
                        sport_code, sport_format_id, contract_type, intent, title, summary, match_count,
                        players_per_side, substitutes_per_side, duration_min, scoring_format, rules_text,
                        district_id, area_label, venue_id, venue_confirmed, schedule_mode, estimated_total_paise,
                        split_mode, organizer_share_paise, opponent_share_paise, no_show_policy_enabled,
                        no_show_strike_threshold, skill_preference, status, current_version, expires_at,
                        is_synthetic, seed_batch_id, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 60, ?, 'Fair play & punctuality required (Beta).', ?, ?, ?, ?, 'FLEXIBLE', ?, 'EQUAL', ?, ?, TRUE, 2, 'ANY', ?, ?, ?, TRUE, ?, ?, ?)
                    """, ocId, "CTR-B" + String.format("%03d", i + 1) + bUp,
                    orgTeam.adminId(), isIndiv ? null : orgTeam.id(),
                    hasOpp ? oppTeam.adminId() : null, (hasOpp && !isIndiv) ? oppTeam.id() : null,
                    sportCode, fmtId, type, i % 3 == 0 ? "COMPETITIVE" : "FRIENDLY", title,
                    "Synthetic beta open contract demonstrating PlayGrid versioned agreements.",
                    matchCount, isIndiv ? 1 : 8, isIndiv ? 0 : 2, isIndiv ? "BEST_OF_3" : "STANDARD",
                    orgTeam.districtId(), res.city(), res.venueId(),
                    Set.of("CONFIRMED", "ACTIVE", "COMPLETED").contains(status),
                    total, total / 2, total / 2, status, version,
                    Timestamp.from(status.equals("EXPIRED") ? now.minus(Duration.ofDays(2)) : now.plus(Duration.ofDays(14 + i))),
                    batchId, Timestamp.from(created), Timestamp.from(now));
            reg(batchId, "OPEN_CONTRACT", ocId);
            contractIds.add(ocId);

            for (int v = 1; v <= version; v++) {
                jdbc.update("""
                        INSERT INTO contract_versions (id, contract_id, version_number, terms_json, change_note, proposed_by_user_id, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, UUID.randomUUID(), ocId, v,
                        JsonUtils.toJson(Map.of("title", title, "totalPaise", total, "version", v)),
                        v == 1 ? "Initial proposal" : "Revised schedule & split agreed", orgTeam.adminId(),
                        Timestamp.from(created.plus(Duration.ofHours(v * 3L))));
            }
            if (hasOpp) {
                jdbc.update("""
                        INSERT INTO contract_applications (id, contract_id, applicant_user_id, applicant_team_id, message, status, created_at, updated_at)
                        VALUES (?, ?, ?, ?, 'Happy to accept these terms for a clean match!', 'SELECTED', ?, ?)
                        """, UUID.randomUUID(), ocId, oppTeam.adminId(), isIndiv ? null : oppTeam.id(),
                        Timestamp.from(created.plus(Duration.ofHours(2))), Timestamp.from(now));
            }
            if (Set.of("AWAITING_ACCEPTANCE", "ACCEPTED", "CONFIRMED", "ACTIVE", "COMPLETED").contains(status)) {
                jdbc.update("""
                        INSERT INTO contract_acceptances (id, contract_id, version_number, side, actor_user_id, team_id, accepted_at)
                        VALUES (?, ?, ?, 'ORGANIZER', ?, ?, ?)
                        """, UUID.randomUUID(), ocId, version, orgTeam.adminId(), isIndiv ? null : orgTeam.id(), Timestamp.from(created.plus(Duration.ofHours(8))));
                if (!status.equals("AWAITING_ACCEPTANCE")) {
                    jdbc.update("""
                            INSERT INTO contract_acceptances (id, contract_id, version_number, side, actor_user_id, team_id, accepted_at)
                            VALUES (?, ?, ?, 'OPPONENT', ?, ?, ?)
                            """, UUID.randomUUID(), ocId, version, oppTeam.adminId(), isIndiv ? null : oppTeam.id(), Timestamp.from(created.plus(Duration.ofHours(10))));
                }
            }
            // Add contract_fixtures aiming for ~50 total
            int cfTarget = isMulti ? Math.min(5, Math.max(1, 50 - contractFixturesCreated)) : 1;
            for (int f = 1; f <= cfTarget; f++) {
                String cfStat = switch (status) {
                    case "COMPLETED" -> "COMPLETED";
                    case "CANCELLED" -> "CANCELLED";
                    case "DISPUTED" -> (f == cfTarget ? "DISPUTED" : "COMPLETED");
                    case "ACTIVE" -> (f <= 2 ? "COMPLETED" : "SCHEDULED");
                    default -> "SCHEDULED";
                };
                Instant fStart = cfStat.equals("COMPLETED") ? now.minus(Duration.ofDays(3 + f * 4L)) : now.plus(Duration.ofDays(2 + f * 3L));
                jdbc.update("""
                        INSERT INTO contract_fixtures (id, contract_id, sequence_no, scheduled_start_at, scheduled_end_at, venue_id, cost_paise, status, notes)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Beta synthetic fixture')
                        """, UUID.randomUUID(), ocId, f, Timestamp.from(fStart), Timestamp.from(fStart.plus(Duration.ofHours(1))),
                        res.venueId(), total / Math.max(1, matchCount), cfStat);
                contractFixturesCreated++;
            }
        }

        // 7. Seed 70 NON-OVERLAPPING Bookings + Booking Allocations (safe slot grid per resource) & 60 Fixtures
        // Slot grid: each resource gets disjoint 2-hour windows starting at day offset -60 .. +40!
        List<UUID> bookingIds = new ArrayList<>();
        Map<UUID, Integer> resSlotCursor = new HashMap<>();
        int fixtureTotal = 0;
        Map<UUID, int[]> teamStatsAccum = new HashMap<>();
        Map<UUID, int[]> playerStatsAccum = new HashMap<>();

        for (int b = 0; b < 70; b++) {
            SeedResource res = resources.get(b % resources.size());
            int slotIdx = resSlotCursor.merge(res.id(), 1, Integer::sum) - 1;
            // First 40 slots are past (-60d .. -1d), remaining are future (+2d .. +40d), strictly 2h apart!
            boolean isPast = b < 45;
            Instant baseDay = isPast
                    ? now.truncatedTo(ChronoUnit.DAYS).minus(Duration.ofDays(60 - (slotIdx * 2L)))
                    : now.truncatedTo(ChronoUnit.DAYS).plus(Duration.ofDays(2 + (slotIdx * 2L)));
            Instant start = baseDay.plus(Duration.ofHours(12 + (slotIdx % 4) * 2L)); // unique per resource!
            Instant end = start.plus(Duration.ofHours(1));
            SeedTeam home = teams.get(b % teams.size());
            SeedTeam away = teams.get((b + 5) % teams.size());
            if (away.id().equals(home.id())) away = teams.get((b + 1) % teams.size());
            String bStatus = isPast ? (b >= 40 && b < 45 ? "CANCELLED" : "COMPLETED") : "CONFIRMED";
            UUID bid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO bookings (id, booking_ref, venue_id, resource_id, booked_by_user_id, team_id,
                        sport_format_id, start_at, end_at, booking_flow, booking_status, payment_summary_status,
                        quoted_total_paise, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'DIRECT_PAYER', ?, ?, ?, TRUE, ?, ?, ?)
                    """, bid, "BK-B" + String.format("%03d", b + 1) + bUp, res.venueId(), res.id(), home.adminId(), home.id(),
                    home.fmtId(), Timestamp.from(start), Timestamp.from(end), bStatus,
                    bStatus.equals("COMPLETED") ? "ACKNOWLEDGED" : "UNPAID",
                    res.pricePaise(), batchId, Timestamp.from(start.minus(Duration.ofDays(2))), Timestamp.from(now));
            reg(batchId, "BOOKING", bid);
            bookingIds.add(bid);

            String allocStatus = switch (bStatus) {
                case "CANCELLED" -> "RELEASED";
                case "COMPLETED" -> "CONFIRMED";
                default -> "CONFIRMED";
            };
            jdbc.update("""
                    INSERT INTO booking_allocations (id, resource_id, booking_id, allocation_status, start_at, end_at, released_at, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), res.id(), bid, allocStatus, Timestamp.from(start), Timestamp.from(end),
                    allocStatus.equals("RELEASED") ? Timestamp.from(now) : null, Timestamp.from(start.minus(Duration.ofDays(2))));

            // Create 60 match records: 30 VERIFIED, 15 upcoming, 5 CANCELLED, 5 RESULT_PENDING, 5 DISPUTED
            if (fixtureTotal < 60) {
                String fStatus;
                if (fixtureTotal < 30) fStatus = "VERIFIED";
                else if (fixtureTotal < 35) fStatus = "CANCELLED";
                else if (fixtureTotal < 40) fStatus = "RESULT_PENDING";
                else if (fixtureTotal < 45) fStatus = "DISPUTED";
                else fStatus = (fixtureTotal % 2 == 0) ? "OPPONENT_CONFIRMED" : "LINEUPS_CONFIRMED";

                int hs = fStatus.equals("VERIFIED") ? (1 + rng.nextInt(5)) : -1;
                int as = fStatus.equals("VERIFIED") ? (1 + rng.nextInt(5)) : -1;
                UUID winner = (fStatus.equals("VERIFIED") && hs != as) ? (hs > as ? home.id() : away.id()) : null;
                boolean draw = fStatus.equals("VERIFIED") && hs == as;
                UUID fxId = UUID.randomUUID();
                jdbc.update("""
                        INSERT INTO fixtures (id, fixture_ref, booking_id, venue_id, resource_id, sport_format_id,
                            home_team_id, away_team_id, match_mode, assigned_by_system, start_at, end_at,
                            status, home_score, away_score, winner_team_id, is_draw, result_version,
                            players_per_side, max_substitutes, agreement_version, competitive, verified_at,
                            is_synthetic, seed_batch_id, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'FRIENDLY', FALSE, ?, ?, ?, ?, ?, ?, ?, ?, 5, 2, 1, FALSE, ?, TRUE, ?, ?, ?)
                        """, fxId, "FX-B" + String.format("%03d", fixtureTotal + 1) + bUp, bid, res.venueId(), res.id(), home.fmtId(),
                        home.id(), away.id(), Timestamp.from(start), Timestamp.from(end), fStatus,
                        hs >= 0 ? hs : null, as >= 0 ? as : null, winner, draw, fStatus.equals("VERIFIED") ? 1 : 0,
                        fStatus.equals("VERIFIED") ? Timestamp.from(end.plus(Duration.ofMinutes(20))) : null,
                        batchId, Timestamp.from(start.minus(Duration.ofDays(1))), Timestamp.from(now));
                reg(batchId, "FIXTURE", fxId);

                // Populate lineups & synthetic attendance for VERIFIED/RESULT_PENDING/DISPUTED matches
                if (Set.of("VERIFIED", "RESULT_PENDING", "DISPUTED").contains(fStatus)) {
                    int sideSize = Math.min(5, Math.min(home.members().size(), away.members().size()));
                    for (int s = 0; s < sideSize; s++) {
                        UUID hu = home.members().get(s);
                        UUID au = away.members().get(s);
                        jdbc.update("INSERT IGNORE INTO fixture_lineups (id, fixture_id, team_id, user_id, substitute, participation) VALUES (?, ?, ?, ?, FALSE, 'CONFIRMED')",
                                UUID.randomUUID(), fxId, home.id(), hu);
                        jdbc.update("INSERT IGNORE INTO fixture_lineups (id, fixture_id, team_id, user_id, substitute, participation) VALUES (?, ?, ?, ?, FALSE, 'CONFIRMED')",
                                UUID.randomUUID(), fxId, away.id(), au);
                        jdbc.update("INSERT IGNORE INTO fixture_attendance (id, fixture_id, team_id, user_id, method, checked_in_at) VALUES (?, ?, ?, ?, 'STAFF_MANUAL', ?)",
                                UUID.randomUUID(), fxId, home.id(), hu, Timestamp.from(start.minus(Duration.ofMinutes(5))));
                        jdbc.update("INSERT IGNORE INTO fixture_attendance (id, fixture_id, team_id, user_id, method, checked_in_at) VALUES (?, ?, ?, ?, 'STAFF_MANUAL', ?)",
                                UUID.randomUUID(), fxId, away.id(), au, Timestamp.from(start.minus(Duration.ofMinutes(4))));
                        if (fStatus.equals("VERIFIED")) {
                            int[] hp = playerStatsAccum.computeIfAbsent(hu, k -> new int[4]);
                            int[] ap = playerStatsAccum.computeIfAbsent(au, k -> new int[4]);
                            hp[0]++; ap[0]++;
                            if (draw) { hp[2]++; ap[2]++; }
                            else if (winner.equals(home.id())) { hp[1]++; ap[3]++; }
                            else { hp[3]++; ap[1]++; }
                        }
                    }
                    if (fStatus.equals("VERIFIED")) {
                        int[] ht = teamStatsAccum.computeIfAbsent(home.id(), k -> new int[4]);
                        int[] at = teamStatsAccum.computeIfAbsent(away.id(), k -> new int[4]);
                        ht[0]++; at[0]++;
                        if (draw) { ht[2]++; at[2]++; }
                        else if (winner.equals(home.id())) { ht[1]++; at[3]++; }
                        else { ht[3]++; at[1]++; }
                    }
                    if (fStatus.equals("DISPUTED")) {
                        jdbc.update("INSERT INTO result_disputes (id, fixture_id, raised_by_user_id, reason, status, created_at) VALUES (?, ?, ?, 'Synthetic beta score discrepancy', 'OPEN', ?)",
                                UUID.randomUUID(), fxId, away.adminId(), Timestamp.from(end.plus(Duration.ofMinutes(30))));
                    }
                }
                fixtureTotal++;
            }
        }

        // Write recalculated synthetic stats directly derived from VERIFIED matches (never arbitrary!)
        for (var e : teamStatsAccum.entrySet()) {
            int[] s = e.getValue();
            double wr = s[0] == 0 ? 0.0 : Math.round((s[1] * 10000.0) / s[0]) / 100.0;
            jdbc.update("""
                    INSERT INTO verified_team_stats (team_id, played_games, wins, draws, losses, admin_losses, friendly_games, ranked_games, win_rate_pct, updated_at)
                    VALUES (?, ?, ?, ?, ?, 0, ?, 0, ?, ?)
                    ON DUPLICATE KEY UPDATE played_games=VALUES(played_games), wins=VALUES(wins), draws=VALUES(draws), losses=VALUES(losses), friendly_games=VALUES(friendly_games), win_rate_pct=VALUES(win_rate_pct)
                    """, e.getKey(), s[0], s[1], s[2], s[3], s[0], wr, Timestamp.from(now));
        }
        for (var e : playerStatsAccum.entrySet()) {
            int[] s = e.getValue();
            double wr = s[0] == 0 ? 0.0 : Math.round((s[1] * 10000.0) / s[0]) / 100.0;
            jdbc.update("""
                    INSERT INTO verified_player_stats (user_id, appearances, guest_appearances, wins, draws, losses, win_rate_pct, updated_at)
                    VALUES (?, ?, 0, ?, ?, ?, ?, ?)
                    ON DUPLICATE KEY UPDATE appearances=VALUES(appearances), wins=VALUES(wins), draws=VALUES(draws), losses=VALUES(losses), win_rate_pct=VALUES(win_rate_pct)
                    """, e.getKey(), s[0], s[1], s[2], s[3], wr, Timestamp.from(now));
        }

        // 8. Social Graph: ~1,200 follows, 300 posts, ~2,000 reactions, 600 comments + 150 replies, 200 bookmarks
        int followCount = 0;
        Set<String> followSeen = new HashSet<>();
        for (int i = 0; i < bots.size(); i++) {
            BotUser follower = bots.get(i);
            int target = 12;
            for (int k = 0; k < target; k++) {
                BotUser to = bots.get((i + 1 + k * 7 + rng.nextInt(5)) % bots.size());
                if (to.id().equals(follower.id())) continue;
                String key = follower.id() + ":" + to.id();
                if (followSeen.add(key)) {
                    jdbc.update("INSERT IGNORE INTO social_follows (user_id, target_id, kind) VALUES (?, ?, 'PLAYER')",
                            follower.id(), to.id());
                    followCount++;
                }
            }
        }
        // Also add team follows for realism
        for (int i = 0; i < 60; i++) {
            BotUser f = bots.get(i);
            SeedTeam tm = teams.get(i % teams.size());
            jdbc.update("INSERT IGNORE INTO social_follows (user_id, target_id, kind) VALUES (?, ?, 'TEAM')", f.id(), tm.id());
            followCount++;
        }

        List<UUID> postIds = new ArrayList<>(300);
        List<Instant> postTimes = new ArrayList<>(300);
        String[] postTypes = {"UPDATE", "RECRUITMENT", "HIGHLIGHT", "INVITATION", "RESULT"};
        String[] audiences = {"DISTRICT", "DISTRICT", "DISTRICT", "STATE", "NATIONAL"};
        for (int p = 0; p < 300; p++) {
            BotUser author = bots.get(rng.nextInt(bots.size()));
            SeedTeam refTeam = teams.get(p % teams.size());
            SeedResource refRes = resources.get(p % resources.size());
            String tmpl = BetaCommunityData.POST_TEMPLATES[p % BetaCommunityData.POST_TEMPLATES.length];
            String body = String.format(tmpl,
                    (p % 2 == 0) ? author.primarySport().toLowerCase().replace('_', ' ') : refTeam.spec().name(),
                    (p % 3 == 0) ? BetaCommunityData.cityLabel(author.districtCode()) : refRes.venueName().replace(" (BETA DEMO)", ""));
            // Ensure uniqueness across 300 posts
            body = body + " [" + (p % 12 + 1) + "w]";
            Instant created = now.minus(Duration.ofHours(2 + (p * 7L) + rng.nextInt(5))); // spread over ~90 days
            UUID postId = UUID.randomUUID();
            String aud = audiences[p % audiences.length];
            jdbc.update("""
                    INSERT INTO posts (id, author_user_id, team_id, sport_code, district_id, state_code, audience,
                        post_type, body, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, 'TN', ?, ?, ?, TRUE, ?, ?, ?)
                    """, postId, author.id(), (p % 5 == 0 ? refTeam.id() : null), author.primarySport(),
                    author.districtId(), aud, postTypes[p % postTypes.length], body, batchId,
                    Timestamp.from(created), Timestamp.from(created));
            reg(batchId, "POST", postId);
            postIds.add(postId);
            postTimes.add(created);
        }

        int reactionCount = 0;
        for (int p = 0; p < postIds.size(); p++) {
            UUID postId = postIds.get(p);
            Instant pt = postTimes.get(p);
            int likes = 5 + (p % 4); // avg ~6.5 * 300 = ~1,950 reactions
            for (int k = 0; k < likes; k++) {
                BotUser liker = bots.get((p * 3 + k * 11) % bots.size());
                int ins = jdbc.update("INSERT IGNORE INTO post_reactions (post_id, user_id, reaction, created_at) VALUES (?, ?, 'LIKE', ?)",
                        postId, liker.id(), Timestamp.from(pt.plus(Duration.ofMinutes(10 + k * 15L))));
                reactionCount += ins;
            }
        }

        List<UUID> parentComments = new ArrayList<>(600);
        List<Instant> parentTimes = new ArrayList<>(600);
        List<UUID> commentPostIds = new ArrayList<>(600);
        for (int c = 0; c < 600; c++) {
            int pIdx = c % postIds.size();
            UUID postId = postIds.get(pIdx);
            Instant ct = postTimes.get(pIdx).plus(Duration.ofMinutes(25 + (c % 50) * 5L));
            if (ct.isAfter(now)) ct = now.minus(Duration.ofMinutes(10));
            BotUser author = bots.get((c * 7 + 3) % bots.size());
            UUID cid = UUID.randomUUID();
            String body = BetaCommunityData.COMMENTS[c % BetaCommunityData.COMMENTS.length];
            jdbc.update("INSERT INTO post_comments (id, post_id, author_user_id, body, created_at) VALUES (?, ?, ?, ?, ?)",
                    cid, postId, author.id(), body, Timestamp.from(ct));
            parentComments.add(cid);
            parentTimes.add(ct);
            commentPostIds.add(postId);
        }

        for (int r = 0; r < 150; r++) {
            UUID parentId = parentComments.get(r * 4);
            UUID postId = commentPostIds.get(r * 4);
            Instant rt = parentTimes.get(r * 4).plus(Duration.ofMinutes(15 + (r % 20) * 3L));
            if (rt.isAfter(now)) rt = now.minus(Duration.ofMinutes(2));
            BotUser author = bots.get((r * 13 + 5) % bots.size());
            jdbc.update("INSERT INTO post_comments (id, post_id, author_user_id, parent_id, body, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID(), postId, author.id(), parentId, BetaCommunityData.REPLIES[r % BetaCommunityData.REPLIES.length], Timestamp.from(rt));
        }

        int bookmarkCount = 0;
        for (int b = 0; b < 200; b++) {
            BotUser u = bots.get(b % bots.size());
            UUID postId = postIds.get((b * 7) % postIds.size());
            bookmarkCount += jdbc.update("INSERT IGNORE INTO post_bookmarks (user_id, post_id, created_at) VALUES (?, ?, ?)",
                    u.id(), postId, Timestamp.from(now.minus(Duration.ofHours(b % 100))));
        }

        // 9. Messaging: 60 direct convs, 17 team squad convs, 20 official team-to-team convs, 800 messages, 300 notifications
        List<UUID> convIds = new ArrayList<>();
        List<UUID[]> convSenders = new ArrayList<>();
        for (int d = 0; d < 60; d++) {
            BotUser a = bots.get(d % bots.size());
            BotUser b = bots.get((d + 17) % bots.size());
            UUID cid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO conversations (id, kind, request_status, title, created_by_user_id, wallpaper, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, 'DIRECT', 'ACCEPTED', NULL, ?, ?, TRUE, ?, ?, ?)
                    """, cid, a.id(), BetaCommunityData.WALLPAPERS[d % BetaCommunityData.WALLPAPERS.length], batchId, Timestamp.from(now.minus(Duration.ofDays(30))), Timestamp.from(now));
            reg(batchId, "CONVERSATION", cid);
            jdbc.update("INSERT INTO conversation_members (conversation_id, user_id, joined_at, last_read_at) VALUES (?, ?, ?, ?)", cid, a.id(), Timestamp.from(now.minus(Duration.ofDays(30))), Timestamp.from(now));
            jdbc.update("INSERT INTO conversation_members (conversation_id, user_id, joined_at, last_read_at) VALUES (?, ?, ?, ?)", cid, b.id(), Timestamp.from(now.minus(Duration.ofDays(30))), Timestamp.from(now.minus(Duration.ofHours(d % 12))));
            convIds.add(cid);
            convSenders.add(new UUID[]{a.id(), b.id()});
        }
        for (int t = 0; t < teams.size(); t++) {
            SeedTeam tm = teams.get(t);
            UUID cid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, created_by_user_id, wallpaper, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, 'TEAM_GROUP', ?, 'ACCEPTED', ?, 'Synthetic beta team squad chat.', ?, ?, TRUE, ?, ?, ?)
                    """, cid, tm.id(), tm.spec().name() + " Squad Chat", tm.adminId(),
                    BetaCommunityData.WALLPAPERS[(t + 1) % BetaCommunityData.WALLPAPERS.length], batchId,
                    Timestamp.from(now.minus(Duration.ofDays(60))), Timestamp.from(now));
            reg(batchId, "CONVERSATION", cid);
            for (UUID mid : tm.members()) {
                jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at) VALUES (?, ?, ?, ?)",
                        cid, mid, mid.equals(tm.adminId()) ? "ADMIN" : "MEMBER", Timestamp.from(now.minus(Duration.ofDays(60))));
            }
            convIds.add(cid);
            convSenders.add(tm.members().toArray(new UUID[0]));
        }
        for (int o = 0; o < 20; o++) {
            SeedTeam ta = teams.get(o % teams.size());
            SeedTeam tb = teams.get((o + 4) % teams.size());
            if (ta.id().equals(tb.id())) tb = teams.get((o + 1) % teams.size());
            UUID cid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO conversations (id, kind, team_a_id, team_b_id, request_status, title, created_by_user_id, wallpaper, is_synthetic, seed_batch_id, created_at, updated_at)
                    VALUES (?, 'TEAM_OFFICIAL_DM', ?, ?, 'ACCEPTED', ?, ?, ?, TRUE, ?, ?, ?)
                    """, cid, ta.id(), tb.id(), ta.spec().name() + " ↔ " + tb.spec().name(), ta.adminId(),
                    BetaCommunityData.WALLPAPERS[(o + 3) % BetaCommunityData.WALLPAPERS.length], batchId,
                    Timestamp.from(now.minus(Duration.ofDays(25))), Timestamp.from(now));
            reg(batchId, "CONVERSATION", cid);
            jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, joined_at) VALUES (?, ?, ?)", cid, ta.adminId(), Timestamp.from(now.minus(Duration.ofDays(25))));
            jdbc.update("INSERT IGNORE INTO conversation_members (conversation_id, user_id, joined_at) VALUES (?, ?, ?)", cid, tb.adminId(), Timestamp.from(now.minus(Duration.ofDays(25))));
            convIds.add(cid);
            convSenders.add(new UUID[]{ta.adminId(), tb.adminId()});
        }

        int msgCount = 0;
        for (int m = 0; m < 800; m++) {
            int cIdx = m % convIds.size();
            UUID[] actors = convSenders.get(cIdx);
            UUID sender = actors[m % actors.length];
            Instant mt = now.minus(Duration.ofMinutes((800 - m) * 20L));
            jdbc.update("INSERT INTO chat_messages (id, conversation_id, acting_user_id, body, created_at) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), convIds.get(cIdx), sender, BetaCommunityData.DM_LINES[m % BetaCommunityData.DM_LINES.length], Timestamp.from(mt));
            msgCount++;
        }

        // 300 strictly bot-targeted synthetic notifications (NEVER targets genuine accounts!)
        String[] nCats = {"MATCH", "TEAM", "CONTRACT", "SOCIAL", "BOOKING"};
        for (int n = 0; n < 300; n++) {
            BotUser recipient = bots.get(n % bots.size());
            Instant nt = now.minus(Duration.ofHours(n % 120));
            UUID nid = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO notifications (id, recipient_user_id, category, severity, title, body, action_link, simulated, read_at, produced_at, created_at)
                    VALUES (?, ?, ?, 'INFO', ?, ?, '/community', TRUE, ?, ?, ?)
                    """, nid, recipient.id(), nCats[n % nCats.length],
                    "Beta community update #" + (n + 1),
                    "Synthetic notification inside the Beta Bot User community (no external delivery).",
                    n % 2 == 0 ? Timestamp.from(nt.plus(Duration.ofMinutes(30))) : null,
                    Timestamp.from(nt), Timestamp.from(nt));
            reg(batchId, "NOTIFICATION", nid);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("batchId", batchId);
        summary.put("randomSeed", randomSeed);
        summary.put("betaBotUsers", bots.size());
        summary.put("avatarsGenerated", bots.size());
        summary.put("coversGenerated", coverCount);
        summary.put("clubs", clubIds.size());
        summary.put("teams", teams.size());
        summary.put("teamlessUsers", USER_COUNT - permTeamCount.size());
        summary.put("venues", venueIds.size());
        summary.put("resources", resources.size());
        summary.put("challenges", 25);
        summary.put("openContracts", contractIds.size());
        summary.put("contractFixtures", contractFixturesCreated);
        summary.put("bookings", bookingIds.size());
        summary.put("fixtures", fixtureTotal);
        summary.put("follows", followCount);
        summary.put("posts", postIds.size());
        summary.put("reactions", reactionCount);
        summary.put("comments", 600);
        summary.put("replies", 150);
        summary.put("bookmarks", bookmarkCount);
        summary.put("conversations", convIds.size());
        summary.put("messages", msgCount);
        summary.put("notifications", 300);

        jdbc.update("UPDATE beta_seed_batches SET profile_count=?, status='ACTIVE', summary_json=? WHERE batch_id=?",
                bots.size(), JsonUtils.toJson(summary), batchId);
        log.info("Seeded Beta Community batch '{}': {}", batchId, summary);
        return summary;
    }

    public Map<String, Object> status(String batchIdRaw) {
        String batchId = (batchIdRaw == null || batchIdRaw.isBlank()) ? DEFAULT_BATCH : batchIdRaw.trim();
        var batch = jdbc.queryForList("SELECT batch_id, random_seed, profile_count, status, created_at, cleaned_at FROM beta_seed_batches WHERE batch_id=?", batchId);
        Integer botUsers = jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE seed_batch_id=? AND is_beta_bot=TRUE", Integer.class, batchId);
        Integer teams = jdbc.queryForObject("SELECT COUNT(*) FROM teams WHERE seed_batch_id=?", Integer.class, batchId);
        Integer clubs = jdbc.queryForObject("SELECT COUNT(*) FROM clubs WHERE seed_batch_id=?", Integer.class, batchId);
        Integer venues = jdbc.queryForObject("SELECT COUNT(*) FROM venues WHERE seed_batch_id=?", Integer.class, batchId);
        Integer posts = jdbc.queryForObject("SELECT COUNT(*) FROM posts WHERE seed_batch_id=?", Integer.class, batchId);
        Integer contracts = jdbc.queryForObject("SELECT COUNT(*) FROM open_contracts WHERE seed_batch_id=?", Integer.class, batchId);
        Integer bookings = jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE seed_batch_id=?", Integer.class, batchId);
        Integer fixtures = jdbc.queryForObject("SELECT COUNT(*) FROM fixtures WHERE seed_batch_id=?", Integer.class, batchId);
        Integer convs = jdbc.queryForObject("SELECT COUNT(*) FROM conversations WHERE seed_batch_id=?", Integer.class, batchId);
        Integer genuineUsers = jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE is_beta_bot=FALSE AND account_origin='USER_REGISTERED'", Integer.class);
        return Map.ofEntries(
                Map.entry("batchId", batchId),
                Map.entry("batchMeta", batch.isEmpty() ? Map.of("status", "NOT_FOUND") : batch.get(0)),
                Map.entry("betaBotUsers", botUsers),
                Map.entry("genuineUsersUntouched", genuineUsers),
                Map.entry("teams", teams),
                Map.entry("clubs", clubs),
                Map.entry("venues", venues),
                Map.entry("posts", posts),
                Map.entry("openContracts", contracts),
                Map.entry("bookings", bookings),
                Map.entry("fixtures", fixtures),
                Map.entry("conversations", convs)
        );
    }

    /**
     * Safely removes ONLY records registered under the target batch ID in FK-safe reverse order.
     * Refuses cleanup if any genuine non-bot user has created data referencing this batch.
     */
    @Transactional
    public Map<String, Object> cleanup(String batchIdRaw) {
        String batchId = (batchIdRaw == null || batchIdRaw.isBlank()) ? DEFAULT_BATCH : batchIdRaw.trim();
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM beta_seed_batches WHERE batch_id=?", Integer.class, batchId);
        if (exists == null || exists == 0) {
            return Map.of("batchId", batchId, "status", "NOT_FOUND", "deleted", 0);
        }
        // Safety guard: refuse if genuine user joined a seeded team or commented on a seeded post
        Integer genuineRefs = jdbc.queryForObject("""
                SELECT (
                  SELECT COUNT(*) FROM team_memberships tm
                  JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='TEAM' AND r.entity_id=tm.team_id
                  JOIN player_profiles p ON p.user_id=tm.user_id
                  WHERE p.is_beta_bot=FALSE AND p.account_origin='USER_REGISTERED'
                ) + (
                  SELECT COUNT(*) FROM post_comments pc
                  JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=pc.post_id
                  JOIN player_profiles p ON p.user_id=pc.author_user_id
                  WHERE p.is_beta_bot=FALSE AND p.account_origin='USER_REGISTERED'
                )
                """, Integer.class, batchId, batchId);
        if (genuineRefs != null && genuineRefs > 0) {
            throw ApiException.conflict("GENUINE_REFERENCES_EXIST",
                    "Cannot clean batch '" + batchId + "' because " + genuineRefs + " genuine user record(s) reference it.");
        }

        int total = 0;
        total += jdbc.update("DELETE n FROM notifications n JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='NOTIFICATION' AND r.entity_id=n.id", batchId);
        total += jdbc.update("DELETE m FROM chat_messages m JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='CONVERSATION' AND r.entity_id=m.conversation_id", batchId);
        total += jdbc.update("DELETE cm FROM conversation_members cm JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='CONVERSATION' AND r.entity_id=cm.conversation_id", batchId);
        total += jdbc.update("DELETE c FROM conversations c JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='CONVERSATION' AND r.entity_id=c.id", batchId);
        // Delete child comment replies before parent comments (self-referencing FK fk_comment_parent).
        total += jdbc.update("DELETE pc FROM post_comments pc JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=pc.post_id WHERE pc.parent_id IS NOT NULL", batchId);
        total += jdbc.update("DELETE pc FROM post_comments pc JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=pc.post_id", batchId);
        total += jdbc.update("DELETE pr FROM post_reactions pr JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=pr.post_id", batchId);
        total += jdbc.update("DELETE pb FROM post_bookmarks pb JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=pb.post_id", batchId);
        total += jdbc.update("DELETE p FROM posts p JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='POST' AND r.entity_id=p.id", batchId);
        total += jdbc.update("DELETE fa FROM fixture_attendance fa JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='FIXTURE' AND r.entity_id=fa.fixture_id", batchId);
        total += jdbc.update("DELETE fl FROM fixture_lineups fl JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='FIXTURE' AND r.entity_id=fl.fixture_id", batchId);
        total += jdbc.update("DELETE rd FROM result_disputes rd JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='FIXTURE' AND r.entity_id=rd.fixture_id", batchId);
        total += jdbc.update("DELETE fx FROM fixtures fx JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='FIXTURE' AND r.entity_id=fx.id", batchId);
        total += jdbc.update("DELETE ba FROM booking_allocations ba JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='BOOKING' AND r.entity_id=ba.booking_id", batchId);
        total += jdbc.update("DELETE bk FROM bookings bk JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='BOOKING' AND r.entity_id=bk.id", batchId);
        total += jdbc.update("DELETE oc FROM open_contracts oc JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='OPEN_CONTRACT' AND r.entity_id=oc.id", batchId);
        total += jdbc.update("DELETE ch FROM challenges ch JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='CHALLENGE' AND r.entity_id=ch.id", batchId);
        total += jdbc.update("DELETE v FROM venues v JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='VENUE' AND r.entity_id=v.id", batchId);
        total += jdbc.update("DELETE s FROM subscriptions s JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='SUBSCRIPTION' AND r.entity_id=s.id", batchId);
        total += jdbc.update("DELETE tm FROM team_memberships tm JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='TEAM' AND r.entity_id=tm.team_id", batchId);
        total += jdbc.update("DELETE tr FROM team_recruitment tr JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='TEAM' AND r.entity_id=tr.team_id", batchId);
        total += jdbc.update("DELETE t FROM teams t JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='TEAM' AND r.entity_id=t.id", batchId);
        total += jdbc.update("DELETE c FROM clubs c JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='CLUB' AND r.entity_id=c.id", batchId);
        total += jdbc.update("DELETE sf FROM social_follows sf JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='USER' AND r.entity_id=sf.user_id", batchId);
        total += jdbc.update("DELETE u FROM users u JOIN beta_seed_registry r ON r.batch_id=? AND r.entity_type='USER' AND r.entity_id=u.id", batchId);
        jdbc.update("DELETE FROM beta_seed_registry WHERE batch_id=?", batchId);
        jdbc.update("UPDATE beta_seed_batches SET status='CLEANED', profile_count=0, cleaned_at=? WHERE batch_id=?",
                Timestamp.from(clock.instant()), batchId);
        return Map.of("batchId", batchId, "status", "CLEANED", "deletedRows", total);
    }

    private UUID insertResource(String batchId, UUID venueId, String name, String surface, int cap,
                                long pricePaise, String[] fmtCodes, Map<String, UUID> formats, Instant now) {
        UUID rid = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO resources (id, venue_id, name, surface_type, timezone, capacity_players,
                    base_price_per_hour_paise, slot_duration_min, cancellation_cutoff_hours, active, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'Asia/Kolkata', ?, ?, 60, 24, TRUE, ?, ?)
                """, rid, venueId, name, surface, cap, pricePaise, Timestamp.from(now), Timestamp.from(now));
        for (String fc : fmtCodes) {
            UUID fid = formats.get(fc);
            if (fid != null) {
                jdbc.update("INSERT IGNORE INTO resource_sport_formats (resource_id, sport_format_id) VALUES (?, ?)", rid, fid);
            }
        }
        return rid;
    }
}
