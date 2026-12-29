package com.playgrid.ranking.domain;

/** Exact competitive rating & district leaderboard calculator. */
public final class EloCalculator {
    private EloCalculator() {}

    public record EloOutcome(int homePre, int awayPre, int homeDelta, int awayDelta, int homePost, int awayPost,
                             double homeExpected, double awayExpected) {}

    public static EloOutcome compute(int homeRating, int awayRating, double homeActual, int kFactor) {
        double homeExp = expectedScore(homeRating, awayRating);
        double awayExp = expectedScore(awayRating, homeRating);
        double awayActual = 1.0 - homeActual;
        int homeDelta = (int) Math.round(kFactor * (homeActual - homeExp));
        int awayDelta = (int) Math.round(kFactor * (awayActual - awayExp));
        return new EloOutcome(homeRating, awayRating, homeDelta, awayDelta,
                homeRating + homeDelta, awayRating + awayDelta, homeExp, awayExp);
    }

    public static double expectedScore(int playerRating, int opponentRating) {
        return 1.0 / (1.0 + Math.pow(10.0, (opponentRating - playerRating) / 400.0));
    }

    public static double leaderboardScore(double adjustedRecord, double opponentStrengthPct,
                                          double recentFiveScore, double activityCoveragePct) {
        double cappedActivity = Math.max(0.0, Math.min(100.0, activityCoveragePct));
        double raw = 0.60 * adjustedRecord + 0.20 * opponentStrengthPct + 0.10 * recentFiveScore + 0.10 * cappedActivity;
        return Math.max(0.0, Math.min(100.0, raw));
    }

    public static double adjustedRecord(int wins, int draws, int losses) {
        int decided = wins + draws + losses;
        if (decided <= 0) return 50.0; // documented neutral default
        return 100.0 * (wins + 0.5 * draws) / decided;
    }

    /** Evaluates tier on UNROUNDED score: Bronze [0,40), Silver [40,55), Gold [55,70), Platinum [70,85), Diamond [85,100]. */
    public static String tierForScore(double unroundedScore) {
        if (unroundedScore < 40.0) return "BRONZE";
        if (unroundedScore < 55.0) return "SILVER";
        if (unroundedScore < 70.0) return "GOLD";
        if (unroundedScore < 85.0) return "PLATINUM";
        return "DIAMOND";
    }
}
