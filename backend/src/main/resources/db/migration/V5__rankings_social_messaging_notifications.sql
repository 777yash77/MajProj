-- V5 (MySQL 8+/9+): Elo rating events, standings, verified stats, reputation, badges, social feed, messaging, notifications.

CREATE TABLE team_rating_events (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    team_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    fixture_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    season_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    replay_version      INT         NOT NULL DEFAULT 1,
    pre_rating          INT         NOT NULL,
    opponent_team_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    opponent_pre_rating INT         NOT NULL,
    actual_score        DOUBLE      NOT NULL,
    expected_score      DOUBLE      NOT NULL,
    k_factor            INT         NOT NULL DEFAULT 24,
    rating_delta        INT         NOT NULL,
    post_rating         INT         NOT NULL,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_rating_event_replay (team_id, fixture_id, replay_version),
    INDEX idx_rating_events_team (team_id, created_at DESC),
    CONSTRAINT fk_tre_team FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT fk_tre_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures(id),
    CONSTRAINT fk_tre_season FOREIGN KEY (season_id) REFERENCES seasons(id),
    CONSTRAINT fk_tre_opp FOREIGN KEY (opponent_team_id) REFERENCES teams(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE verified_team_stats (
    team_id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    played_games         INT         NOT NULL DEFAULT 0,
    wins                 INT         NOT NULL DEFAULT 0,
    draws                INT         NOT NULL DEFAULT 0,
    losses               INT         NOT NULL DEFAULT 0,
    admin_losses         INT         NOT NULL DEFAULT 0,
    abandoned_games      INT         NOT NULL DEFAULT 0,
    friendly_games       INT         NOT NULL DEFAULT 0,
    ranked_games         INT         NOT NULL DEFAULT 0,
    commitments_total    INT         NOT NULL DEFAULT 0,
    commitments_attended INT         NOT NULL DEFAULT 0,
    win_rate_pct         DOUBLE      NOT NULL DEFAULT 0.0,
    updated_at           DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (team_id),
    CONSTRAINT fk_vts_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE verified_player_stats (
    user_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    appearances       INT         NOT NULL DEFAULT 0,
    guest_appearances INT         NOT NULL DEFAULT 0,
    wins              INT         NOT NULL DEFAULT 0,
    draws             INT         NOT NULL DEFAULT 0,
    losses            INT         NOT NULL DEFAULT 0,
    win_rate_pct      DOUBLE      NOT NULL DEFAULT 0.0,
    updated_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_vps_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE district_standings (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    season_id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    verified_assigned_games INT         NOT NULL DEFAULT 0,
    wins                    INT         NOT NULL DEFAULT 0,
    draws                   INT         NOT NULL DEFAULT 0,
    losses                  INT         NOT NULL DEFAULT 0,
    adjusted_record_score   DOUBLE      NOT NULL DEFAULT 50.0,
    opponent_strength_pct   DOUBLE      NOT NULL DEFAULT 50.0,
    recent_five_score       DOUBLE      NOT NULL DEFAULT 50.0,
    activity_coverage_score DOUBLE      NOT NULL DEFAULT 0.0,
    leaderboard_score       DOUBLE      NOT NULL DEFAULT 0.0,
    tier                    VARCHAR(20) NOT NULL DEFAULT 'BRONZE',
    provisional             BOOLEAN     NOT NULL DEFAULT TRUE,
    rank_position           INT         NOT NULL DEFAULT 0,
    computed_at             DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_season_team_standing (season_id, team_id),
    INDEX idx_standings_season_rank (season_id, provisional, leaderboard_score DESC),
    CONSTRAINT fk_ds_season FOREIGN KEY (season_id) REFERENCES seasons(id),
    CONSTRAINT fk_ds_team FOREIGN KEY (team_id) REFERENCES teams(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE reputation_reviews (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    fixture_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reviewer_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_team_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reliability_score   INT         NOT NULL,
    sportsmanship_score INT         NOT NULL,
    friendliness_score  INT         NOT NULL,
    comment             TEXT,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_reputation_review (fixture_id, reviewer_user_id, target_team_id),
    CONSTRAINT fk_rr_rev_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures(id),
    CONSTRAINT fk_rr_rev_user FOREIGN KEY (reviewer_user_id) REFERENCES users(id),
    CONSTRAINT fk_rr_rev_team FOREIGN KEY (target_team_id) REFERENCES teams(id),
    CONSTRAINT chk_rep_rel CHECK (reliability_score BETWEEN 1 AND 5),
    CONSTRAINT chk_rep_sport CHECK (sportsmanship_score BETWEEN 1 AND 5),
    CONSTRAINT chk_rep_friend CHECK (friendliness_score BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE badge_assignments (
    id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    team_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    badge_code VARCHAR(40) NOT NULL,
    awarded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    revoked_at DATETIME(6),
    reason     TEXT,
    PRIMARY KEY (id),
    UNIQUE KEY uq_team_badge (team_id, badge_code),
    CONSTRAINT fk_ba_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE media_objects (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    owner_user_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    scope_type      VARCHAR(25)  NOT NULL,
    scope_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    object_key      VARCHAR(255) NOT NULL,
    content_type    VARCHAR(80)  NOT NULL,
    byte_size       BIGINT       NOT NULL,
    sha256_hex      VARCHAR(64),
    retention_until DATETIME(6),
    deleted_at      DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_media_object_key (object_key),
    CONSTRAINT fk_mo_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    CONSTRAINT chk_mo_size CHECK (byte_size >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE posts (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    author_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    club_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    sport_code        VARCHAR(40),
    district_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    state_code        VARCHAR(20) NOT NULL DEFAULT 'TN',
    audience          VARCHAR(20) NOT NULL DEFAULT 'DISTRICT',
    post_type         VARCHAR(25) NOT NULL DEFAULT 'UPDATE',
    body              TEXT        NOT NULL,
    media_object_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    linked_fixture_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    deleted_at        DATETIME(6),
    created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_posts_feed (audience, district_id, created_at DESC),
    CONSTRAINT fk_posts_author FOREIGN KEY (author_user_id) REFERENCES users(id),
    CONSTRAINT fk_posts_team FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT fk_posts_club FOREIGN KEY (club_id) REFERENCES clubs(id),
    CONSTRAINT fk_posts_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_posts_media FOREIGN KEY (media_object_id) REFERENCES media_objects(id),
    CONSTRAINT fk_posts_fixture FOREIGN KEY (linked_fixture_id) REFERENCES fixtures(id),
    CONSTRAINT chk_post_audience CHECK (audience IN ('DISTRICT', 'STATE', 'NATIONAL', 'TEAM', 'CLUB'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_comments (
    id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    post_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    author_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    body           TEXT        NOT NULL,
    deleted_at     DATETIME(6),
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_pc_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_author FOREIGN KEY (author_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_reactions (
    post_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reaction   VARCHAR(20) NOT NULL DEFAULT 'LIKE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (post_id, user_id),
    CONSTRAINT fk_pr_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_pr_react_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE conversations (
    id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    kind               VARCHAR(25)  NOT NULL,
    team_a_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    team_b_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    request_status     VARCHAR(20)  NOT NULL DEFAULT 'ACCEPTED',
    title              VARCHAR(140),
    created_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_conv_team_a FOREIGN KEY (team_a_id) REFERENCES teams(id),
    CONSTRAINT fk_conv_team_b FOREIGN KEY (team_b_id) REFERENCES teams(id),
    CONSTRAINT fk_conv_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE conversation_members (
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_read_at    DATETIME(6),
    joined_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_cm_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_cm_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE chat_messages (
    id                   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    conversation_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    acting_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    representing_team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    body                 TEXT        NOT NULL,
    created_at           DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_chat_messages_conv (conversation_id, created_at DESC),
    CONSTRAINT fk_cmsg_conv FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_cmsg_actor FOREIGN KEY (acting_user_id) REFERENCES users(id),
    CONSTRAINT fk_cmsg_team FOREIGN KEY (representing_team_id) REFERENCES teams(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    recipient_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    category          VARCHAR(40)  NOT NULL,
    severity          VARCHAR(20)  NOT NULL DEFAULT 'INFO',
    title             VARCHAR(160) NOT NULL,
    body              TEXT         NOT NULL,
    action_link       VARCHAR(255),
    venue_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    reference_type    VARCHAR(40),
    reference_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    simulated         BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at           DATETIME(6),
    produced_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_notifications_recipient (recipient_user_id, read_at, created_at DESC),
    CONSTRAINT fk_notif_user FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_venue FOREIGN KEY (venue_id) REFERENCES venues(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
