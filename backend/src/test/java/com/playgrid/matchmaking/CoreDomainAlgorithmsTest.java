package com.playgrid.matchmaking;

import static org.junit.jupiter.api.Assertions.*;

import com.playgrid.matchmaking.domain.MatchmakingEngine;
import com.playgrid.ranking.domain.EloCalculator;
import com.playgrid.shared.util.MoneyUtils;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CoreDomainAlgorithmsTest {

    @Test
    void equalRatingWinProducesPlus12Minus12() {
        var res = EloCalculator.compute(1200, 1200, 1.0, 24);
        assertEquals(12, res.homeDelta());
        assertEquals(-12, res.awayDelta());
        assertEquals(1212, res.homePost());
        assertEquals(1188, res.awayPost());

        var draw = EloCalculator.compute(1200, 1200, 0.5, 24);
        assertEquals(0, draw.homeDelta());
        assertEquals(0, draw.awayDelta());
    }

    @Test
    void tierBoundariesEvaluateUnroundedScores() {
        assertEquals("BRONZE", EloCalculator.tierForScore(0.0));
        assertEquals("BRONZE", EloCalculator.tierForScore(39.999));
        assertEquals("SILVER", EloCalculator.tierForScore(40.0));
        assertEquals("SILVER", EloCalculator.tierForScore(54.99));
        assertEquals("GOLD", EloCalculator.tierForScore(55.0));
        assertEquals("PLATINUM", EloCalculator.tierForScore(70.0));
        assertEquals("DIAMOND", EloCalculator.tierForScore(85.0));
        assertEquals("DIAMOND", EloCalculator.tierForScore(100.0));
    }

    @Test
    void deterministicPaiseSplitDistributesRemainder() {
        var exact = MoneyUtils.splitEqualPaise(160000L, 10);
        assertEquals(10, exact.size());
        assertTrue(exact.stream().allMatch(v -> v == 16000L));

        var odd = MoneyUtils.splitEqualPaise(1000L, 3);
        assertEquals(List.of(334L, 333L, 333L), odd);
        assertEquals(1000L, odd.stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void matchmakingPrefersCloserRatingAndExplainsScoreDeterministically() {
        UUID hostId = UUID.randomUUID();
        UUID fmtId = UUID.randomUUID();
        Instant start = Instant.parse("2026-12-30T13:00:00Z");
        Instant end = Instant.parse("2026-12-30T14:00:00Z");

        var close = new MatchmakingEngine.CandidateTeam(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "Even Rivals", fmtId, 1210, 11.02, 76.96, start, end, false, false, 8, 5);
        var far = new MatchmakingEngine.CandidateTeam(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "Gap Rivals", fmtId, 1600, 11.02, 76.96, start, end, false, false, 8, 5);
        var suspended = new MatchmakingEngine.CandidateTeam(UUID.fromString("00000000-0000-0000-0000-000000000003"),
                "Suspended", fmtId, 1200, 11.02, 76.96, start, end, true, false, 8, 5);

        var query = new MatchmakingEngine.MatchQuery(hostId, fmtId, 1200, 11.0168, 76.9558, 30.0, start, end, 400);
        var first = MatchmakingEngine.scoreCandidates(query, List.of(far, suspended, close));
        var second = MatchmakingEngine.scoreCandidates(query, List.of(close, far, suspended));

        assertEquals(2, first.size()); // suspended excluded
        assertEquals("Even Rivals", first.get(0).name());
        assertEquals(first.get(0).totalScore(), second.get(0).totalScore());
        assertTrue(first.get(0).ratingSimilarity() > 95.0);
        assertEquals(0.0, first.get(1).ratingSimilarity());
    }

    @Test
    void balancedSidesPreservesProtectedPartiesAndComputes5v5Shares() {
        var parties = List.of(
                new MatchmakingEngine.PlayerGroup("P1", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "A1", 1400, true),
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "A2", 1200, false))),
                new MatchmakingEngine.PlayerGroup("P2", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "B1", 1380, true))),
                new MatchmakingEngine.PlayerGroup("P3", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "C1", 1180, false))),
                new MatchmakingEngine.PlayerGroup("P4", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "D1", 1250, false))),
                new MatchmakingEngine.PlayerGroup("P5", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "E1", 1150, false))),
                new MatchmakingEngine.PlayerGroup("P6", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "F1", 1320, false))),
                new MatchmakingEngine.PlayerGroup("P7", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "G1", 1100, false))),
                new MatchmakingEngine.PlayerGroup("P8", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "H1", 1260, false))),
                new MatchmakingEngine.PlayerGroup("P9", List.of(
                        new MatchmakingEngine.PlayerSlot(UUID.randomUUID(), "I1", 1210, false)))
        );
        var sides = MatchmakingEngine.balanceTwoSides(parties, 5, 160000L);
        assertEquals(5, sides.sideA().size());
        assertEquals(5, sides.sideB().size());
        // Protected pair A1 & A2 must end up on the same side
        boolean a1InA = sides.sideA().stream().anyMatch(p -> p.displayName().equals("A1"));
        boolean a2InA = sides.sideA().stream().anyMatch(p -> p.displayName().equals("A2"));
        assertEquals(a1InA, a2InA);
        assertEquals(16000L, sides.sideASharesPaise().get(0));
        assertTrue(sides.skillDiff() <= 100);
    }

    @Test
    void budgetCheckSeparatesPricePayersFrom5v5RosterSize() {
        var check = MatchmakingEngine.budgetCheck(160000L, 20000L, 10);
        assertEquals(8L, check.get("minPayersForBudget"));
        assertEquals(16000L, check.get("perPersonMaxPaise"));
        assertEquals(true, check.get("budgetFeasibleAtFormatSize"));
    }
}
