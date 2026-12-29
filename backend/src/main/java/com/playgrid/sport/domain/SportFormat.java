package com.playgrid.sport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sport_formats")
public class SportFormat {
    @Id private UUID id;
    @Column(name = "sport_id", nullable = false) private UUID sportId;
    @Column(nullable = false, unique = true, length = 60) private String code;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "team_based", nullable = false) private boolean teamBased;
    @Column(name = "team_size", nullable = false) private int teamSize;
    @Column(name = "min_players_per_side", nullable = false) private int minPlayersPerSide;
    @Column(name = "lineup_limit", nullable = false) private int lineupLimit;
    @Column(name = "expected_duration_min", nullable = false) private int expectedDurationMin;
    @Column(name = "score_type", nullable = false, length = 40) private String scoreType;
    @Column(name = "draws_allowed", nullable = false) private boolean drawsAllowed;
    @Column(name = "supports_goalkeeper", nullable = false) private boolean supportsGoalkeeper;
    @Column(name = "ranked_eligible", nullable = false) private boolean rankedEligible;
    @Column(name = "pilot_operational", nullable = false) private boolean pilotOperational;
    @Column(name = "score_config_json", nullable = false, columnDefinition = "text") private String scoreConfigJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected SportFormat() {}

    public SportFormat(UUID id, UUID sportId, String code, String name, boolean teamBased, int teamSize,
                       int minPlayersPerSide, int lineupLimit, int expectedDurationMin, String scoreType,
                       boolean drawsAllowed, boolean supportsGoalkeeper, boolean rankedEligible,
                       boolean pilotOperational, String scoreConfigJson, Instant createdAt) {
        this.id = id; this.sportId = sportId; this.code = code; this.name = name;
        this.teamBased = teamBased; this.teamSize = teamSize; this.minPlayersPerSide = minPlayersPerSide;
        this.lineupLimit = lineupLimit; this.expectedDurationMin = expectedDurationMin;
        this.scoreType = scoreType; this.drawsAllowed = drawsAllowed;
        this.supportsGoalkeeper = supportsGoalkeeper; this.rankedEligible = rankedEligible;
        this.pilotOperational = pilotOperational; this.scoreConfigJson = scoreConfigJson;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getSportId() { return sportId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isTeamBased() { return teamBased; }
    public int getTeamSize() { return teamSize; }
    public int getMinPlayersPerSide() { return minPlayersPerSide; }
    public int getLineupLimit() { return lineupLimit; }
    public int getExpectedDurationMin() { return expectedDurationMin; }
    public String getScoreType() { return scoreType; }
    public boolean isDrawsAllowed() { return drawsAllowed; }
    public boolean isSupportsGoalkeeper() { return supportsGoalkeeper; }
    public boolean isRankedEligible() { return rankedEligible; }
    public boolean isPilotOperational() { return pilotOperational; }
    public String getScoreConfigJson() { return scoreConfigJson; }
}
