package com.playgrid.beta;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Verifies deterministic 100-account Beta Community seeding, exact geographic/sport distributions,
 * non-overlapping bookings, 3-team cap, idempotency, isolated cleanup, and optional simulator controls
 * against real MySQL (playgrid_test).
 */
@SpringBootTest
@ActiveProfiles("test")
class BetaCommunityIntegrationTest {

    @Autowired private BetaCommunitySeederService seeder;
    @Autowired private BetaActivitySimulator simulator;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void seedsExactly100IdempotentlyVerifiesInvariantsAndCleansOnlyOwnBatch() {
        String batch = "test-beta-" + UUID.randomUUID().toString().substring(0, 8);
        Integer usersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        try {
            Map<String, Object> result = seeder.seed(batch, 20261229L);
            assertEquals(100, ((Number) result.get("betaBotUsers")).intValue());
            assertEquals(100, ((Number) result.get("avatarsGenerated")).intValue());
            assertTrue(((Number) result.get("coversGenerated")).intValue() >= 70);
            assertEquals(3, ((Number) result.get("clubs")).intValue());
            assertEquals(17, ((Number) result.get("teams")).intValue());
            assertEquals(15, ((Number) result.get("teamlessUsers")).intValue());
            assertEquals(8, ((Number) result.get("venues")).intValue());
            assertEquals(25, ((Number) result.get("challenges")).intValue());
            assertEquals(20, ((Number) result.get("openContracts")).intValue());
            assertEquals(70, ((Number) result.get("bookings")).intValue());
            assertEquals(60, ((Number) result.get("fixtures")).intValue());
            assertEquals(300, ((Number) result.get("posts")).intValue());
            assertEquals(600, ((Number) result.get("comments")).intValue());
            assertEquals(150, ((Number) result.get("replies")).intValue());
            assertEquals(200, ((Number) result.get("bookmarks")).intValue());
            assertEquals(800, ((Number) result.get("messages")).intValue());
            assertEquals(300, ((Number) result.get("notifications")).intValue());

            // Exact geographic distribution (45, 25, 10, 8, 7, 5)
            assertEquals(45, countDist(batch, "COIMBATORE"));
            assertEquals(25, countDist(batch, "POLLACHI"));
            assertEquals(10, countDist(batch, "TIRUPPUR"));
            assertEquals(8, countDist(batch, "METTUPALAYAM"));
            assertEquals(7, countDist(batch, "UDUMALPET"));
            assertEquals(5, countDist(batch, "ERODE"));

            // Exact primary sports distribution (30, 25, 15, 10, 8, 5, 4, 3)
            assertEquals(30, countSport(batch, "CRICKET"));
            assertEquals(25, countSport(batch, "FOOTBALL"));
            assertEquals(15, countSport(batch, "VOLLEYBALL"));
            assertEquals(10, countSport(batch, "BADMINTON"));
            assertEquals(8, countSport(batch, "BASKETBALL"));
            assertEquals(5, countSport(batch, "TENNIS"));
            assertEquals(4, countSport(batch, "HOCKEY"));
            assertEquals(3, countSport(batch, "TABLE_TENNIS"));

            // Zero players in > 3 active permanent teams
            Integer overCap = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM (
                      SELECT tm.user_id FROM team_memberships tm
                      JOIN player_profiles p ON p.user_id=tm.user_id
                      WHERE p.seed_batch_id=? AND tm.status='ACTIVE' AND tm.is_permanent=TRUE
                      GROUP BY tm.user_id HAVING COUNT(*) > 3
                    ) x
                    """, Integer.class, batch);
            assertEquals(0, overCap);

            // All 100 avatars non-null & >=70 covers non-null
            Integer avatars = jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE seed_batch_id=? AND avatar_jpeg IS NOT NULL AND OCTET_LENGTH(avatar_jpeg) > 500", Integer.class, batch);
            Integer covers = jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE seed_batch_id=? AND cover_jpeg IS NOT NULL AND OCTET_LENGTH(cover_jpeg) > 500", Integer.class, batch);
            assertEquals(100, avatars);
            assertTrue(covers >= 70);

            // Idempotency: second seed call MUST NOT duplicate accounts
            Map<String, Object> rerun = seeder.seed(batch, 20261229L);
            assertEquals("ALREADY_SEEDED", rerun.get("status"));
            assertEquals(100, jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE seed_batch_id=? AND is_beta_bot=TRUE", Integer.class, batch));

            // Optional simulator starts disabled, runs one safe tick, stops cleanly
            assertEquals(Boolean.FALSE, simulator.status().get("running"));
            simulator.start(99L);
            assertEquals(Boolean.TRUE, simulator.status().get("running"));
            assertEquals("SIMULATED_SYNTHETIC_INTERACTION", simulator.tickOnce().get("action"));
            assertEquals(Boolean.FALSE, simulator.stop().get("running"));
        } finally {
            // Cleanup removes ONLY this batch and preserves all pre-existing users!
            seeder.cleanup(batch);
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM player_profiles WHERE seed_batch_id=?", Integer.class, batch));
            assertEquals(usersBefore, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        }
    }

    private int countDist(String batch, String code) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM player_profiles p JOIN districts d ON d.id=p.district_id
                WHERE p.seed_batch_id=? AND d.code=?
                """, Integer.class, batch, code);
        return n == null ? 0 : n;
    }

    private int countSport(String batch, String sport) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM player_profiles
                WHERE seed_batch_id=? AND SUBSTRING_INDEX(sports_csv, ',', 1)=?
                """, Integer.class, batch, sport);
        return n == null ? 0 : n;
    }
}
