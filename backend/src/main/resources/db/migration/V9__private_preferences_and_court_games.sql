-- V9 (MySQL 8+/9+): Private player preferences, team recruitment metadata, and court games.
INSERT IGNORE INTO sports (id, code, name, description)
VALUES (UUID(), 'TENNIS', 'Tennis', 'Singles and doubles');

INSERT IGNORE INTO sport_formats (
    id, sport_id, code, name, team_based, team_size, min_players_per_side,
    lineup_limit, expected_duration_min, score_type, draws_allowed, ranked_eligible
)
SELECT UUID(), s.id, CONCAT('TENNIS_', UPPER(f.kind)), CONCAT('Tennis ', f.kind),
       FALSE, f.n, f.n, f.n, 60, 'SETS_POINTS', FALSE, FALSE
FROM sports s
CROSS JOIN (SELECT 'Singles' AS kind, 1 AS n UNION ALL SELECT 'Doubles', 2) f
WHERE s.code = 'TENNIS';

CREATE TABLE player_preferences (
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    first_name  VARCHAR(80)  NOT NULL,
    gender      VARCHAR(12)  NOT NULL,
    birth_date  DATE         NOT NULL,
    district_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    play_area   VARCHAR(120) NOT NULL,
    radius_km   INT          NOT NULL,
    step        INT          NOT NULL,
    completed   BOOLEAN      NOT NULL,
    revision    INT          NOT NULL DEFAULT 1,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_pp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_pp_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT chk_pp_radius CHECK (radius_km BETWEEN 1 AND 200),
    CONSTRAINT chk_pp_step CHECK (step BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sport_preferences (
    user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    sport    VARCHAR(40) NOT NULL,
    settings JSON        NOT NULL,
    PRIMARY KEY (user_id, sport),
    CONSTRAINT fk_sp_user FOREIGN KEY (user_id) REFERENCES player_preferences(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_sp_sport FOREIGN KEY (sport) REFERENCES sports(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE team_recruitment (
    team_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    experience TEXT,
    intent     TEXT,
    positions  TEXT,
    schedule   TEXT,
    PRIMARY KEY (team_id),
    CONSTRAINT fk_tr_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE court_games (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    host_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    invited_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    partner           BOOLEAN      NOT NULL DEFAULT FALSE,
    format_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    district_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    booking_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    place             VARCHAR(140) NOT NULL,
    start_at          DATETIME(6)  NOT NULL,
    end_at            DATETIME(6)  NOT NULL,
    total_paise       BIGINT       NOT NULL,
    status            VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    -- Stored generated column emulates unique (booking_id) WHERE status <> 'CANCELLED'
    active_booking_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN status <> 'CANCELLED' THEN booking_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY court_game_booking (active_booking_id),
    INDEX court_open (status, start_at),
    CONSTRAINT fk_cg_host FOREIGN KEY (host_id) REFERENCES users(id),
    CONSTRAINT fk_cg_invited FOREIGN KEY (invited_id) REFERENCES users(id),
    CONSTRAINT fk_cg_format FOREIGN KEY (format_id) REFERENCES sport_formats(id),
    CONSTRAINT fk_cg_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_cg_booking FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT chk_cg_range CHECK (end_at > start_at),
    CONSTRAINT chk_cg_total CHECK (total_paise >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE court_players (
    game_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    seat        INT     NOT NULL,
    share_paise BIGINT  NOT NULL,
    attended    BOOLEAN NOT NULL DEFAULT FALSE,
    home_score  INT,
    away_score  INT,
    PRIMARY KEY (game_id, user_id),
    UNIQUE KEY uq_court_players_seat (game_id, seat),
    INDEX court_player_history (user_id),
    CONSTRAINT fk_cp_game FOREIGN KEY (game_id) REFERENCES court_games(id) ON DELETE CASCADE,
    CONSTRAINT fk_cp_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT chk_cp_home CHECK (home_score IS NULL OR home_score >= 0),
    CONSTRAINT chk_cp_away CHECK (away_score IS NULL OR away_score >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
