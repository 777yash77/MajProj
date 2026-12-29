ALTER TABLE challenges ADD players_per_side INT NULL,
    ADD CONSTRAINT chk_challenge_side CHECK (players_per_side BETWEEN 2 AND 30),
    ADD INDEX idx_open_challenge(status,sport_format_id,players_per_side,start_at);

ALTER TABLE fixtures ADD INDEX idx_home_interval(home_team_id,start_at,end_at),
    ADD INDEX idx_away_interval(away_team_id,start_at,end_at);
ALTER TABLE open_contracts ADD INDEX idx_offer_expiry(status,expires_at);
