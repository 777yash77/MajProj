package com.playgrid.sport.domain;

import com.playgrid.shared.error.ApiException;

/** Extendable score validator adapter per sport format. */
public final class ScoreValidator {
    private ScoreValidator() {}

    public static void validate(SportFormat format, int homeScore, int awayScore) {
        if (homeScore < 0 || awayScore < 0) {
            throw ApiException.badRequest("INVALID_SCORE", "Scores cannot be negative");
        }
        if (!format.isDrawsAllowed() && homeScore == awayScore) {
            throw ApiException.badRequest("DRAW_NOT_ALLOWED", format.getName() + " does not permit draw results");
        }
        int limit = "RUNS_WICKETS".equals(format.getScoreType()) ? 2000 : 300;
        if (homeScore > limit || awayScore > limit) {
            throw ApiException.badRequest("SCORE_OUT_OF_RANGE", "Submitted score exceeds plausible format limit");
        }
    }
}
