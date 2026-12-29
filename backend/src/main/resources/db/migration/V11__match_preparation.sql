-- Keep format IDs and historical scoring records intact. New agreements own their sizes.
ALTER TABLE play_requests ADD players_per_side INT NULL,
    ADD CONSTRAINT chk_request_size CHECK (players_per_side BETWEEN 1 AND 30 AND group_size <= players_per_side);
ALTER TABLE venues ADD geofence_metres INT NOT NULL DEFAULT 100,
    ADD CONSTRAINT chk_venue_radius CHECK (geofence_metres BETWEEN 25 AND 500);

ALTER TABLE fixtures DROP CHECK chk_fixture_status,
    ADD players_per_side INT,
    ADD max_substitutes INT NOT NULL DEFAULT 0,
    ADD agreement_version INT NOT NULL DEFAULT 0,
    ADD competitive BOOLEAN NOT NULL DEFAULT FALSE,
    ADD rules VARCHAR(1000), ADD scoring VARCHAR(500), ADD instructions VARCHAR(500),
    ADD INDEX idx_fixture_slot (resource_id, start_at, end_at),
    ADD INDEX idx_recheck (status, start_at),
    ADD CONSTRAINT chk_agreement_size CHECK (players_per_side BETWEEN 2 AND 30 AND max_substitutes BETWEEN 0 AND 20),
    ADD CONSTRAINT chk_preparation_state CHECK (status IN (
        'SCHEDULED','CHECK_IN_OPEN','DRAFT','OPPONENT_CONFIRMED','LINEUPS_CONFIRMED',
        'AWAITING_CHECK_IN','READY_TO_START','IN_PROGRESS','RESULT_PENDING','VERIFIED',
        'DISPUTED','CANCELLED','EXPIRED','ABANDONED'));
ALTER TABLE fixture_lineups
    ADD substitute BOOLEAN NOT NULL DEFAULT FALSE,
    ADD participation VARCHAR(12) NOT NULL DEFAULT 'INVITED',
    ADD CONSTRAINT chk_rsvp CHECK (participation IN ('INVITED','CONFIRMED','UNAVAILABLE')),
    ADD INDEX idx_lineup_overlap (user_id,fixture_id);
