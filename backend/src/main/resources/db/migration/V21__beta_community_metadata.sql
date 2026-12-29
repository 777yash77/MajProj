-- V21: Realistic Beta Community metadata (100 Beta Bot Users), Erode district,
-- batch registry for idempotent seeding & safe targeted cleanup, and synthetic flags.

INSERT IGNORE INTO districts (id, code, name, state_code, state_name, country_code, center_lat, center_lon, created_at)
VALUES (UUID(), 'ERODE', 'Erode', 'TN', 'Tamil Nadu', 'IN', 11.3410, 77.7172, UTC_TIMESTAMP(6));

ALTER TABLE player_profiles
    ADD is_beta_bot BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD account_origin VARCHAR(32) NOT NULL DEFAULT 'USER_REGISTERED',
    ADD INDEX idx_pp_beta_batch (seed_batch_id, is_beta_bot),
    ADD CONSTRAINT chk_pp_origin CHECK (account_origin IN ('USER_REGISTERED', 'DEMO_SEED', 'BETA_BOT_SEED'));

ALTER TABLE teams
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_teams_batch (seed_batch_id);

ALTER TABLE clubs
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_clubs_batch (seed_batch_id);

ALTER TABLE venues
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_venues_batch (seed_batch_id);

ALTER TABLE posts
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_posts_batch (seed_batch_id);

ALTER TABLE open_contracts
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_oc_batch (seed_batch_id);

ALTER TABLE challenges
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_ch_batch (seed_batch_id);

ALTER TABLE bookings
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_bk_batch (seed_batch_id);

ALTER TABLE fixtures
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_fx_batch (seed_batch_id);

ALTER TABLE subscriptions
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_sub_batch (seed_batch_id);

ALTER TABLE conversations
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD seed_batch_id VARCHAR(64),
    ADD INDEX idx_conv_batch (seed_batch_id);

-- Batch registry guarantees idempotent reruns and safe targeted cleanup (never touches genuine users).
CREATE TABLE beta_seed_batches (
    batch_id       VARCHAR(64) NOT NULL,
    random_seed    BIGINT      NOT NULL,
    profile_count  INT         NOT NULL DEFAULT 0,
    status         VARCHAR(24) NOT NULL DEFAULT 'SEEDING',
    summary_json   JSON,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    cleaned_at     DATETIME(6),
    PRIMARY KEY (batch_id),
    CONSTRAINT chk_bsb_status CHECK (status IN ('SEEDING', 'ACTIVE', 'CLEANED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE beta_seed_registry (
    batch_id     VARCHAR(64) NOT NULL,
    entity_type  VARCHAR(40) NOT NULL,
    entity_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (batch_id, entity_type, entity_id),
    INDEX idx_bsr_type_id (entity_type, entity_id),
    CONSTRAINT fk_bsr_batch FOREIGN KEY (batch_id) REFERENCES beta_seed_batches(batch_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
