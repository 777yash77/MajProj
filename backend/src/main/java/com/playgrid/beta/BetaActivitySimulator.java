package com.playgrid.beta;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Optional, development-only, disabled-by-default activity simulator for Beta Bot Users.
 * Strictly bot-only: zero external notifications, zero payments, zero genuine user targeting,
 * zero Elo mutations, hard per-tick cap, and immediate stop control.
 */
@Service
@Profile("(dev | test) & !prod")
public class BetaActivitySimulator {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final AtomicBoolean running;
    private final AtomicLong generated = new AtomicLong();
    private volatile long seed;
    private volatile Random rng;

    public BetaActivitySimulator(JdbcTemplate jdbc, Clock clock,
                                 @Value("${playgrid.beta-seed.simulator-enabled:false}") boolean enabledByDefault,
                                 @Value("${playgrid.beta-seed.simulator-seed:20261229}") long seed) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.running = new AtomicBoolean(enabledByDefault);
        this.seed = seed;
        this.rng = new Random(seed);
    }

    public Map<String, Object> start(Long customSeed) {
        if (customSeed != null) {
            this.seed = customSeed;
            this.rng = new Random(customSeed);
        }
        running.set(true);
        return status();
    }

    public Map<String, Object> stop() {
        running.set(false);
        return status();
    }

    public Map<String, Object> status() {
        return Map.of("running", running.get(), "seed", seed, "generatedCount", generated.get(),
                "note", "Development-only, bot-only simulator (disabled by default; never targets genuine users or Elo).");
    }

    public Map<String, Object> tickOnce() {
        var bots = jdbc.queryForList("""
                SELECT user_id, district_id, seed_batch_id FROM player_profiles
                WHERE is_beta_bot = TRUE AND seed_batch_id IS NOT NULL
                LIMIT 100
                """);
        var posts = jdbc.queryForList("SELECT id FROM posts WHERE is_synthetic = TRUE AND deleted_at IS NULL LIMIT 100", UUID.class);
        if (bots.isEmpty() || posts.isEmpty()) {
            return Map.of("action", "NOOP", "reason", "No active beta community batch found.");
        }
        var actor = bots.get(rng.nextInt(bots.size()));
        UUID uid = UUID.fromString(actor.get("user_id").toString());
        UUID targetPost = posts.get(rng.nextInt(posts.size()));
        String batchId = actor.get("seed_batch_id").toString();

        if (rng.nextBoolean()) {
            jdbc.update("INSERT IGNORE INTO post_reactions (post_id, user_id, reaction, created_at) VALUES (?, ?, 'LIKE', ?)",
                    targetPost, uid, Timestamp.from(clock.instant()));
        } else {
            String comment = BetaCommunityData.COMMENTS[rng.nextInt(BetaCommunityData.COMMENTS.length)];
            jdbc.update("INSERT INTO post_comments (id, post_id, author_user_id, body, created_at) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), targetPost, uid, comment, Timestamp.from(clock.instant()));
        }
        long n = generated.incrementAndGet();
        return Map.of("action", "SIMULATED_SYNTHETIC_INTERACTION", "batchId", batchId, "generatedTotal", n);
    }

    @Scheduled(fixedDelayString = "${playgrid.beta-seed.simulator-interval-ms:300000}")
    public void scheduledTick() {
        if (!running.get()) return;
        tickOnce();
    }
}
