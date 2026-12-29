package com.playgrid.matchmaking;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.matchmaking.domain.MatchmakingEngine;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Reproducible synthetic comparative benchmark: naive FIFO feasible matching vs
 * PlayGrid's 50/20/20/10 explainable scoring engine across 40 synthetic Coimbatore/Pollachi teams.
 */
class MatchmakingBenchmarkTest {

    @Test
    void benchmarkNaiveVsScoredMatching() {
        Random rng = new Random(20261229L); // fixed deterministic seed
        UUID fmtId = UUID.randomUUID();
        Instant start = Instant.parse("2026-12-30T13:00:00Z");
        Instant end = Instant.parse("2026-12-30T14:00:00Z");

        List<MatchmakingEngine.CandidateTeam> pool = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            int elo = 950 + rng.nextInt(550); // [950, 1500)
            double lat = 10.65 + rng.nextDouble() * 0.45; // Pollachi..Coimbatore band
            double lon = 76.92 + rng.nextDouble() * 0.18;
            boolean recent = rng.nextDouble() < 0.25;
            pool.add(new MatchmakingEngine.CandidateTeam(
                    UUID.nameUUIDFromBytes(("team-" + i).getBytes()),
                    "SyntheticTeam-" + i, fmtId, elo, lat, lon,
                    start, end, false, recent, 8, 5));
        }

        double naiveDiffSum = 0.0, scoredDiffSum = 0.0;
        double naiveDistSum = 0.0, scoredDistSum = 0.0;
        int matched = 0;

        for (var host : pool) {
            var q = new MatchmakingEngine.MatchQuery(host.teamId(), fmtId, host.eloRating(),
                    host.lat(), host.lon(), 60.0, start, end, 400);
            var feasible = pool.stream()
                    .filter(c -> !c.teamId().equals(host.teamId()))
                    .toList();
            if (feasible.isEmpty()) continue;

            // Naive FIFO first feasible opponent
            var naivePick = feasible.get(0);
            var scoredList = MatchmakingEngine.scoreCandidates(q, pool);
            if (scoredList.isEmpty()) continue;
            var best = scoredList.get(0);

            naiveDiffSum += Math.abs(host.eloRating() - naivePick.eloRating());
            scoredDiffSum += best.ratingDiff();
            naiveDistSum += com.playgrid.shared.util.GeoUtils.haversineKm(host.lat(), host.lon(), naivePick.lat(), naivePick.lon());
            scoredDistSum += best.distanceKm();
            matched++;
        }

        double avgNaiveDiff = naiveDiffSum / matched;
        double avgScoredDiff = scoredDiffSum / matched;
        double avgNaiveDist = naiveDistSum / matched;
        double avgScoredDist = scoredDistSum / matched;

        System.out.printf("BENCHMARK_RESULT seed=20261229 teams=%d matched=%d naiveAvgEloDiff=%.2f scoredAvgEloDiff=%.2f naiveAvgDistKm=%.2f scoredAvgDistKm=%.2f%n",
                pool.size(), matched, avgNaiveDiff, avgScoredDiff, avgNaiveDist, avgScoredDist);

        assertTrue(matched == 40);
        assertTrue(avgScoredDiff < avgNaiveDiff, "Scored matching must drastically reduce Elo differential vs naive FIFO");
    }
}
