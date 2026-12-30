CREATE TABLE standing_changes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    position_no INT NOT NULL,
    tier VARCHAR(20) NOT NULL,
    score DOUBLE NOT NULL,
    games INT NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    INDEX idx_standing_history (season_id,team_id,id DESC),
    FOREIGN KEY (season_id) REFERENCES seasons(id) ON DELETE CASCADE,
    FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
);
INSERT INTO standing_changes(season_id,team_id,position_no,tier,score,games,recorded_at)
SELECT ds.season_id,ds.team_id,ds.rank_position,ds.tier,ds.leaderboard_score,ds.verified_assigned_games,ds.computed_at
FROM district_standings ds JOIN teams t ON t.id=ds.team_id
WHERE NOT t.is_synthetic AND NOT ds.provisional AND ds.rank_position>0 AND ds.verified_assigned_games>0;

CREATE TABLE player_styles (
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    labels VARCHAR(128) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
