package com.playgrid.matchmaking.domain;

import com.playgrid.shared.util.GeoUtils;
import com.playgrid.shared.util.MoneyUtils;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure deterministic matchmaking & explainable recommendation engine.
 * Formula: score = 0.50*ratingSimilarity + 0.20*distanceScore + 0.20*timeCompatibility + 0.10*newOpponentScore
 */
public final class MatchmakingEngine {
    private MatchmakingEngine() {}

    public record CandidateTeam(
            UUID teamId, String name, UUID sportFormatId, int eloRating,
            double lat, double lon, Instant availableStart, Instant availableEnd,
            boolean suspended, boolean hasRecentMatch, int memberCount, int minRequired
    ) {}

    public record MatchQuery(
            UUID hostTeamId, UUID sportFormatId, int hostElo,
            double originLat, double originLon, double maxRadiusKm,
            Instant windowStart, Instant windowEnd, int ratingGapZeroScore
    ) {}

    public record ScoredCandidate(
            UUID teamId, String name, double totalScore,
            double ratingSimilarity, double distanceScore, double timeCompatibility, double newOpponentScore,
            double distanceKm, int ratingDiff, String explanation
    ) {}

    public static List<ScoredCandidate> scoreCandidates(MatchQuery q, List<CandidateTeam> candidates) {
        int gap = q.ratingGapZeroScore() > 0 ? q.ratingGapZeroScore() : 400;
        List<ScoredCandidate> out = new ArrayList<>();
        for (CandidateTeam c : candidates) {
            if (c.teamId().equals(q.hostTeamId())) continue;
            if (!c.sportFormatId().equals(q.sportFormatId())) continue;
            if (c.suspended()) continue;
            if (c.memberCount() < c.minRequired()) continue;
            double distKm = GeoUtils.haversineKm(q.originLat(), q.originLon(), c.lat(), c.lon());
            if (distKm > q.maxRadiusKm()) continue;
            if (!overlapsWindow(q.windowStart(), q.windowEnd(), c.availableStart(), c.availableEnd())) continue;

            int ratingDiff = Math.abs(q.hostElo() - c.eloRating());
            double ratingSim = Math.max(0.0, 100.0 * (1.0 - (ratingDiff / (double) gap)));
            double distScore = q.maxRadiusKm() <= 0 ? 100.0 : Math.max(0.0, 100.0 * (1.0 - (distKm / q.maxRadiusKm())));
            double timeCompat = computeTimeCompatibility(q.windowStart(), q.windowEnd(), c.availableStart(), c.availableEnd());
            double newOppScore = c.hasRecentMatch() ? 25.0 : 100.0;
            double total = round2(0.50 * ratingSim + 0.20 * distScore + 0.20 * timeCompat + 0.10 * newOppScore);

            String expl = String.format(
                    "Rating diff %d (sim %.1f/100), distance %.1f km (%.1f/100), time compat %.1f/100, %s",
                    ratingDiff, ratingSim, distKm, distScore, timeCompat,
                    c.hasRecentMatch() ? "recent opponent (25/100)" : "new opponent (100/100)"
            );
            out.add(new ScoredCandidate(c.teamId(), c.name(), total,
                    round2(ratingSim), round2(distScore), round2(timeCompat), newOppScore,
                    distKm, ratingDiff, expl));
        }
        // Deterministic stable sort: score desc, ratingDiff asc, distanceKm asc, teamId asc
        out.sort(Comparator.comparingDouble(ScoredCandidate::totalScore).reversed()
                .thenComparingInt(ScoredCandidate::ratingDiff)
                .thenComparingDouble(ScoredCandidate::distanceKm)
                .thenComparing(sc -> sc.teamId().toString()));
        return out;
    }

    public record PlayerGroup(String partyKey, List<PlayerSlot> players) {
        public int totalSkill() { return players.stream().mapToInt(PlayerSlot::skillBand).sum(); }
        public int size() { return players.size(); }
    }

    public record PlayerSlot(UUID userId, String displayName, int skillBand, boolean goalkeeperOptIn) {}

    public record BalancedSides(
            List<PlayerSlot> sideA, List<PlayerSlot> sideB,
            int skillSumA, int skillSumB, int skillDiff,
            List<Long> sideASharesPaise, List<Long> sideBSharesPaise,
            String note
    ) {}

    /**
     * Partitions player parties into two balanced sides while preserving protected parties.
     * Uses exact bounded backtracking for <= 14 groups and deterministic greedy fallback otherwise.
     */
    public static BalancedSides balanceTwoSides(List<PlayerGroup> groups, int targetPerSide, long totalQuotePaise) {
        List<PlayerGroup> sorted = new ArrayList<>(groups);
        sorted.sort(Comparator.comparingInt(PlayerGroup::size).reversed()
                .thenComparingInt(PlayerGroup::totalSkill).reversed()
                .thenComparing(PlayerGroup::partyKey));

        int totalPlayers = sorted.stream().mapToInt(PlayerGroup::size).sum();
        if (totalPlayers != targetPerSide * 2) {
            throw new IllegalArgumentException("Expected " + (targetPerSide * 2) + " players, got " + totalPlayers);
        }

        boolean[] bestAssign = new boolean[sorted.size()];
        int[] bestDiff = {Integer.MAX_VALUE};

        if (sorted.size() <= 14) {
            boolean[] current = new boolean[sorted.size()];
            backtrack(sorted, 0, 0, 0, 0, targetPerSide, current, bestAssign, bestDiff);
        }

        if (bestDiff[0] == Integer.MAX_VALUE) {
            // Deterministic greedy fallback if backtracking exceeded bounds or exact party sizes were infeasible
            int countA = 0, sumA = 0, sumB = 0;
            for (int i = 0; i < sorted.size(); i++) {
                PlayerGroup g = sorted.get(i);
                if (countA + g.size() <= targetPerSide && (sumA <= sumB || (totalPlayers - (countA + g.size())) < targetPerSide)) {
                    bestAssign[i] = true;
                    countA += g.size();
                    sumA += g.totalSkill();
                } else {
                    bestAssign[i] = false;
                    sumB += g.totalSkill();
                }
            }
            bestDiff[0] = Math.abs(sumA - sumB);
        }

        List<PlayerSlot> sideA = new ArrayList<>();
        List<PlayerSlot> sideB = new ArrayList<>();
        int sumA = 0, sumB = 0;
        for (int i = 0; i < sorted.size(); i++) {
            PlayerGroup g = sorted.get(i);
            if (bestAssign[i]) {
                sideA.addAll(g.players());
                sumA += g.totalSkill();
            } else {
                sideB.addAll(g.players());
                sumB += g.totalSkill();
            }
        }
        if (sideA.size() != targetPerSide || sideB.size() != targetPerSide) {
            throw new IllegalStateException("Cannot split protected parties evenly into " + targetPerSide + "v" + targetPerSide);
        }

        List<Long> allShares = MoneyUtils.splitEqualPaise(totalQuotePaise, totalPlayers);
        List<Long> sharesA = allShares.subList(0, sideA.size());
        List<Long> sharesB = allShares.subList(sideA.size(), totalPlayers);
        boolean gkA = sideA.stream().anyMatch(PlayerSlot::goalkeeperOptIn);
        boolean gkB = sideB.stream().anyMatch(PlayerSlot::goalkeeperOptIn);
        String note = String.format("Balanced %dv%d (skill diff %d). Protected parties preserved. GK opted-in: A=%s, B=%s.",
                targetPerSide, targetPerSide, Math.abs(sumA - sumB), gkA, gkB);
        return new BalancedSides(sideA, sideB, sumA, sumB, Math.abs(sumA - sumB),
                List.copyOf(sharesA), List.copyOf(sharesB), note);
    }

    private static void backtrack(List<PlayerGroup> groups, int idx, int countA, int sumA, int sumB,
                                  int targetPerSide, boolean[] current, boolean[] bestAssign, int[] bestDiff) {
        if (countA > targetPerSide) return;
        int remaining = 0;
        for (int j = idx; j < groups.size(); j++) remaining += groups.get(j).size();
        if (countA + remaining < targetPerSide) return;
        if (idx == groups.size()) {
            if (countA == targetPerSide) {
                int diff = Math.abs(sumA - sumB);
                if (diff < bestDiff[0]) {
                    bestDiff[0] = diff;
                    System.arraycopy(current, 0, bestAssign, 0, current.length);
                }
            }
            return;
        }
        PlayerGroup g = groups.get(idx);
        current[idx] = true;
        backtrack(groups, idx + 1, countA + g.size(), sumA + g.totalSkill(), sumB, targetPerSide, current, bestAssign, bestDiff);
        current[idx] = false;
        backtrack(groups, idx + 1, countA, sumA, sumB + g.totalSkill(), targetPerSide, current, bestAssign, bestDiff);
    }

    /** Calculates minimum payers required for a given per-person budget ceiling (distinct from sport team size). */
    public static Map<String, Object> budgetCheck(long totalQuotePaise, long maxPerPersonPaise, int requiredPlayers) {
        long minPayersForPrice = maxPerPersonPaise <= 0 ? Long.MAX_VALUE : (totalQuotePaise + maxPerPersonPaise - 1) / maxPerPersonPaise;
        List<Long> fullSplit = MoneyUtils.splitEqualPaise(totalQuotePaise, requiredPlayers);
        long maxShare = fullSplit.stream().mapToLong(Long::longValue).max().orElse(0L);
        boolean feasible = maxShare <= maxPerPersonPaise;
        return Map.of(
                "totalQuotePaise", totalQuotePaise,
                "requiredPlayers", requiredPlayers,
                "perPersonMinPaise", fullSplit.stream().mapToLong(Long::longValue).min().orElse(0L),
                "perPersonMaxPaise", maxShare,
                "minPayersForBudget", minPayersForPrice,
                "budgetFeasibleAtFormatSize", feasible
        );
    }

    private static boolean overlapsWindow(Instant aStart, Instant aEnd, Instant bStart, Instant bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    private static double computeTimeCompatibility(Instant aStart, Instant aEnd, Instant bStart, Instant bEnd) {
        Instant ovStart = aStart.isAfter(bStart) ? aStart : bStart;
        Instant ovEnd = aEnd.isBefore(bEnd) ? aEnd : bEnd;
        long ovMin = Math.max(0, Duration.between(ovStart, ovEnd).toMinutes());
        long reqMin = Math.max(1, Duration.between(aStart, aEnd).toMinutes());
        return Math.min(100.0, (ovMin * 100.0) / reqMin);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
