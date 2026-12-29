-- V1 (MySQL 8+/9+): Core districts, sports/formats, identity, roles, auth tokens, player profiles, blocks/reports.

CREATE TABLE districts (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(100) NOT NULL,
    state_code      VARCHAR(20)  NOT NULL DEFAULT 'TN',
    state_name      VARCHAR(100) NOT NULL DEFAULT 'Tamil Nadu',
    country_code    VARCHAR(10)  NOT NULL DEFAULT 'IN',
    center_lat      DOUBLE       NOT NULL,
    center_lon      DOUBLE       NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_districts_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sports (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(80)  NOT NULL,
    description     TEXT,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_sports_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sport_formats (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    sport_id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    code                    VARCHAR(60)  NOT NULL,
    name                    VARCHAR(100) NOT NULL,
    team_based              BOOLEAN      NOT NULL DEFAULT TRUE,
    team_size               INT          NOT NULL,
    min_players_per_side    INT          NOT NULL,
    lineup_limit            INT          NOT NULL,
    expected_duration_min   INT          NOT NULL,
    score_type              VARCHAR(40)  NOT NULL,
    draws_allowed           BOOLEAN      NOT NULL DEFAULT TRUE,
    supports_goalkeeper     BOOLEAN      NOT NULL DEFAULT FALSE,
    ranked_eligible         BOOLEAN      NOT NULL DEFAULT TRUE,
    pilot_operational       BOOLEAN      NOT NULL DEFAULT FALSE,
    score_config_json       TEXT         NOT NULL DEFAULT ('{}'),
    created_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_sport_formats_code (code),
    CONSTRAINT fk_sport_formats_sport FOREIGN KEY (sport_id) REFERENCES sports(id),
    CONSTRAINT chk_team_size CHECK (team_size >= 1),
    CONSTRAINT chk_min_players CHECK (min_players_per_side >= 1),
    CONSTRAINT chk_lineup_limit CHECK (lineup_limit >= team_size),
    CONSTRAINT chk_duration_min CHECK (expected_duration_min >= 15),
    CONSTRAINT chk_min_le_team_size CHECK (min_players_per_side <= team_size)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE users (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    public_player_id    VARCHAR(32)  NOT NULL,
    email               VARCHAR(255) NOT NULL,
    password_hash       VARCHAR(255) NOT NULL,
    display_name        VARCHAR(120) NOT NULL,
    phone_masked        VARCHAR(32),
    adult_confirmed     BOOLEAN      NOT NULL DEFAULT TRUE,
    enabled             BOOLEAN      NOT NULL DEFAULT TRUE,
    suspended_reason    TEXT,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_public_player_id (public_player_id),
    UNIQUE KEY uq_users_email (email),
    CONSTRAINT chk_users_adult CHECK (adult_confirmed = TRUE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_roles (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    role        VARCHAR(40) NOT NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_role (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_user_role CHECK (role IN (
        'PLAYER', 'TEAM_CAPTAIN', 'TEAM_CO_CAPTAIN', 'CLUB_ADMIN',
        'VENUE_OWNER', 'VENUE_STAFF', 'VENUE_SECURITY',
        'PLATFORM_ADMIN', 'MODERATOR'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE role_assignments (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    role            VARCHAR(40) NOT NULL,
    scope_type      VARCHAR(32) NOT NULL,
    scope_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    granted_by      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    granted_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    revoked_at      DATETIME(6),
    revoked_by      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    reason          TEXT,
    PRIMARY KEY (id),
    INDEX idx_role_assignments_user (user_id, revoked_at),
    INDEX idx_role_assignments_scope (scope_type, scope_id, revoked_at),
    CONSTRAINT fk_role_assign_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_assign_granted_by FOREIGN KEY (granted_by) REFERENCES users(id),
    CONSTRAINT fk_role_assign_revoked_by FOREIGN KEY (revoked_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refresh_tokens (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    family_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_hash          VARCHAR(128) NOT NULL,
    client_type         VARCHAR(20)  NOT NULL DEFAULT 'WEB',
    expires_at          DATETIME(6)  NOT NULL,
    revoked_at          DATETIME(6),
    replaced_by_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_refresh_token_hash (token_hash),
    INDEX idx_refresh_tokens_user (user_id, revoked_at),
    INDEX idx_refresh_tokens_family (family_id),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_replaced_by FOREIGN KEY (replaced_by_id) REFERENCES refresh_tokens(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE password_recovery_tokens (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_hash      VARCHAR(128) NOT NULL,
    expires_at      DATETIME(6)  NOT NULL,
    used_at         DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_recovery_token_hash (token_hash),
    CONSTRAINT fk_recovery_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE player_profiles (
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    avatar_url          VARCHAR(500),
    bio                 TEXT,
    district_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    sports_csv          VARCHAR(255) NOT NULL DEFAULT 'FOOTBALL',
    positions_csv       VARCHAR(255) NOT NULL DEFAULT '',
    experience_band     VARCHAR(30)  NOT NULL DEFAULT 'INTERMEDIATE',
    availability_note   VARCHAR(255),
    recruitment_open    BOOLEAN      NOT NULL DEFAULT TRUE,
    show_stats_public   BOOLEAN      NOT NULL DEFAULT TRUE,
    allow_direct_chat   BOOLEAN      NOT NULL DEFAULT TRUE,
    search_opt_in_area  VARCHAR(120),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id),
    INDEX idx_player_profiles_district (district_id, recruitment_open),
    CONSTRAINT fk_player_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_player_profiles_district FOREIGN KEY (district_id) REFERENCES districts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_blocks (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    blocker_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    blocked_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reason          TEXT,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_block (blocker_id, blocked_id),
    CONSTRAINT fk_user_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

DELIMITER $$
CREATE TRIGGER trg_user_blocks_no_self_ins
BEFORE INSERT ON user_blocks
FOR EACH ROW
BEGIN
    IF NEW.blocker_id = NEW.blocked_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'chk_no_self_block';
    END IF;
END$$
DELIMITER ;

CREATE TABLE content_reports (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    reporter_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_type         VARCHAR(40) NOT NULL,
    target_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reason_code         VARCHAR(50) NOT NULL,
    details             TEXT,
    status              VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    moderator_user_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    resolution_note     TEXT,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at         DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_content_reports_status (status, created_at DESC),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_user_id) REFERENCES users(id),
    CONSTRAINT fk_reports_moderator FOREIGN KEY (moderator_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
