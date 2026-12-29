-- V17 (MySQL 8+/9+): PlayGrid 3.0 — Sport-independent display catalog (incl. Table Tennis),
-- comprehensive player/team/club branding & privacy, club announcements, and the Open Contract Marketplace.

-- 1. Sport-independent display names (preserve internal format codes for historical FKs/standings) + Table Tennis.
UPDATE sport_formats SET name = 'Cricket'    WHERE code = 'CRICKET_BOX';
UPDATE sport_formats SET name = 'Football'   WHERE code = 'FOOTBALL_5V5';
UPDATE sport_formats SET name = 'Volleyball' WHERE code = 'VOLLEYBALL_6V6';
UPDATE sport_formats SET name = 'Basketball' WHERE code = 'BASKETBALL_5V5';
UPDATE sport_formats SET name = 'Hockey'     WHERE code = 'HOCKEY_6V6';

INSERT IGNORE INTO sports (id, code, name, active)
VALUES (UUID(), 'TABLE_TENNIS', 'Table Tennis', TRUE);

INSERT IGNORE INTO sport_formats (sport_id, code, name, team_based, team_size, min_players_per_side, lineup_limit,
                                  expected_duration_min, score_type, draws_allowed, supports_goalkeeper, ranked_eligible, pilot_operational)
SELECT s.id, 'TABLE_TENNIS_SINGLES', 'Table Tennis Singles', FALSE, 1, 1, 1, 45,
       'SETS_POINTS', FALSE, FALSE, TRUE, TRUE
FROM sports s WHERE s.code = 'TABLE_TENNIS';

INSERT IGNORE INTO sport_formats (sport_id, code, name, team_based, team_size, min_players_per_side, lineup_limit,
                                  expected_duration_min, score_type, draws_allowed, supports_goalkeeper, ranked_eligible, pilot_operational)
SELECT s.id, 'TABLE_TENNIS_DOUBLES', 'Table Tennis Doubles', FALSE, 2, 2, 2, 60,
       'SETS_POINTS', FALSE, FALSE, TRUE, TRUE
FROM sports s WHERE s.code = 'TABLE_TENNIS';

-- 2. Player profile expansion: username, cover image, privacy visibility, social links, recruitment availability.
ALTER TABLE player_profiles
    ADD username VARCHAR(40),
    ADD cover_url VARCHAR(500),
    ADD cover_jpeg MEDIUMBLOB,
    ADD profile_visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
    ADD social_links_json TEXT,
    ADD notification_prefs_json TEXT,
    ADD looking_for_team BOOLEAN NOT NULL DEFAULT FALSE,
    ADD temp_availability VARCHAR(80),
    ADD available_as_guest BOOLEAN NOT NULL DEFAULT FALSE,
    ADD UNIQUE KEY uq_player_username (username),
    ADD CONSTRAINT chk_player_visibility CHECK (profile_visibility IN ('PUBLIC', 'PLAYERS_ONLY', 'PRIVATE'));

-- 3. Team branding expansion: cover photo, visibility, reliability score.
ALTER TABLE teams
    ADD cover_url VARCHAR(500),
    ADD cover_jpeg MEDIUMBLOB,
    ADD visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
    ADD reliability_score INT NOT NULL DEFAULT 100,
    ADD CONSTRAINT chk_team_visibility CHECK (visibility IN ('PUBLIC', 'MEMBERS_ONLY')),
    ADD CONSTRAINT chk_team_reliability CHECK (reliability_score >= 0 AND reliability_score <= 100);

-- 4. Club branding & shared announcements.
ALTER TABLE clubs
    ADD tagline VARCHAR(140),
    ADD home_ground VARCHAR(140),
    ADD cover_url VARCHAR(500),
    ADD logo_jpeg MEDIUMBLOB,
    ADD cover_jpeg MEDIUMBLOB;

CREATE TABLE club_announcements (
    id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    club_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    author_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    title          VARCHAR(140) NOT NULL,
    body           TEXT         NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_club_ann_club (club_id, created_at DESC),
    CONSTRAINT fk_ca_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE,
    CONSTRAINT fk_ca_author FOREIGN KEY (author_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 5. Open Contract Marketplace (single, multi-match, recurring, competitive series, individual, venue-first, opponent-first).
CREATE TABLE open_contracts (
    id                       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_ref             VARCHAR(32)  NOT NULL,
    organizer_user_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    organizer_team_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    opponent_user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    opponent_team_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    sport_code               VARCHAR(40)  NOT NULL,
    sport_format_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    contract_type            VARCHAR(32)  NOT NULL,
    intent                   VARCHAR(20)  NOT NULL DEFAULT 'FRIENDLY',
    title                    VARCHAR(160) NOT NULL,
    summary                  TEXT,
    match_count              INT          NOT NULL DEFAULT 1,
    players_per_side         INT          NOT NULL DEFAULT 5,
    substitutes_per_side     INT          NOT NULL DEFAULT 2,
    duration_min             INT          NOT NULL DEFAULT 60,
    scoring_format           VARCHAR(120),
    rules_text               TEXT,
    equipment_notes          VARCHAR(300),
    district_id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    area_label               VARCHAR(140),
    venue_id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    booking_id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    venue_confirmed          BOOLEAN      NOT NULL DEFAULT FALSE,
    schedule_mode            VARCHAR(20)  NOT NULL DEFAULT 'EXACT',
    start_date               DATE,
    end_date                 DATE,
    preferred_time_label     VARCHAR(120),
    recurrence_rule          VARCHAR(120),
    estimated_total_paise    BIGINT       NOT NULL DEFAULT 0,
    split_mode               VARCHAR(20)  NOT NULL DEFAULT 'EQUAL',
    organizer_share_paise    BIGINT       NOT NULL DEFAULT 0,
    opponent_share_paise     BIGINT       NOT NULL DEFAULT 0,
    payment_deadline_note    VARCHAR(200),
    cancellation_policy      VARCHAR(400),
    rescheduling_policy      VARCHAR(400),
    replacement_policy       VARCHAR(300),
    no_show_policy_enabled   BOOLEAN      NOT NULL DEFAULT FALSE,
    no_show_strike_threshold INT          NOT NULL DEFAULT 2,
    no_show_penalty_note     VARCHAR(300),
    skill_preference         VARCHAR(25)  NOT NULL DEFAULT 'ANY',
    status                   VARCHAR(35)  NOT NULL DEFAULT 'OPEN',
    current_version          INT          NOT NULL DEFAULT 1,
    expires_at               DATETIME(6),
    created_at               DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at               DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_open_contract_ref (contract_ref),
    INDEX idx_contracts_discover (status, sport_code, district_id, created_at DESC),
    INDEX idx_contracts_org_user (organizer_user_id, created_at DESC),
    INDEX idx_contracts_org_team (organizer_team_id),
    INDEX idx_contracts_opp_team (opponent_team_id),
    CONSTRAINT fk_oc_org_user FOREIGN KEY (organizer_user_id) REFERENCES users(id),
    CONSTRAINT fk_oc_org_team FOREIGN KEY (organizer_team_id) REFERENCES teams(id),
    CONSTRAINT fk_oc_opp_user FOREIGN KEY (opponent_user_id) REFERENCES users(id),
    CONSTRAINT fk_oc_opp_team FOREIGN KEY (opponent_team_id) REFERENCES teams(id),
    CONSTRAINT fk_oc_format FOREIGN KEY (sport_format_id) REFERENCES sport_formats(id),
    CONSTRAINT fk_oc_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_oc_venue FOREIGN KEY (venue_id) REFERENCES venues(id),
    CONSTRAINT fk_oc_booking FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT chk_oc_type CHECK (contract_type IN (
        'SINGLE_MATCH','MULTI_MATCH','RECURRING_FRIENDLY','COMPETITIVE_SERIES',
        'INDIVIDUAL_SPORT','VENUE_FIRST','OPPONENT_FIRST'
    )),
    CONSTRAINT chk_oc_intent CHECK (intent IN ('FRIENDLY','COMPETITIVE','PRACTICE')),
    CONSTRAINT chk_oc_split CHECK (split_mode IN ('EQUAL','ORGANIZER_PAYS','OPPONENT_PAYS','CUSTOM','PER_MATCH')),
    CONSTRAINT chk_oc_sched CHECK (schedule_mode IN ('EXACT','FLEXIBLE')),
    CONSTRAINT chk_oc_status CHECK (status IN (
        'DRAFT','OPEN','NEGOTIATING','AWAITING_ACCEPTANCE','ACCEPTED',
        'AWAITING_VENUE_CONFIRMATION','CONFIRMED','ACTIVE','COMPLETED',
        'CANCELLED','EXPIRED','DISPUTED'
    )),
    CONSTRAINT chk_oc_counts CHECK (match_count >= 1 AND match_count <= 12 AND players_per_side >= 1 AND players_per_side <= 30),
    CONSTRAINT chk_oc_money CHECK (estimated_total_paise >= 0 AND organizer_share_paise >= 0 AND opponent_share_paise >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contract_versions (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version_number      INT          NOT NULL,
    terms_json          TEXT         NOT NULL,
    change_note         VARCHAR(300) NOT NULL,
    proposed_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_cv_ver (contract_id, version_number),
    CONSTRAINT fk_cv_contract FOREIGN KEY (contract_id) REFERENCES open_contracts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cv_user FOREIGN KEY (proposed_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contract_applications (
    id                    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    applicant_user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    applicant_team_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    counter_share_paise   BIGINT,
    counter_schedule_note VARCHAR(300),
    message               TEXT,
    status                VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at            DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_ca_contract (contract_id, status),
    CONSTRAINT fk_cap_contract FOREIGN KEY (contract_id) REFERENCES open_contracts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cap_user FOREIGN KEY (applicant_user_id) REFERENCES users(id),
    CONSTRAINT fk_cap_team FOREIGN KEY (applicant_team_id) REFERENCES teams(id),
    CONSTRAINT chk_cap_status CHECK (status IN ('PENDING','NEGOTIATING','SELECTED','REJECTED','WITHDRAWN','SUPERSEDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contract_acceptances (
    id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version_number INT          NOT NULL,
    side           VARCHAR(20)  NOT NULL,
    actor_user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    accepted_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_cacc_side (contract_id, version_number, side),
    CONSTRAINT fk_cacc_contract FOREIGN KEY (contract_id) REFERENCES open_contracts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cacc_user FOREIGN KEY (actor_user_id) REFERENCES users(id),
    CONSTRAINT fk_cacc_team FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT chk_cacc_side CHECK (side IN ('ORGANIZER','OPPONENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contract_fixtures (
    id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    sequence_no        INT          NOT NULL,
    fixture_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    scheduled_start_at DATETIME(6),
    scheduled_end_at   DATETIME(6),
    venue_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    cost_paise         BIGINT       NOT NULL DEFAULT 0,
    status             VARCHAR(25)  NOT NULL DEFAULT 'PENDING',
    notes              VARCHAR(300),
    PRIMARY KEY (id),
    UNIQUE KEY uq_cf_seq (contract_id, sequence_no),
    CONSTRAINT fk_cf_contract FOREIGN KEY (contract_id) REFERENCES open_contracts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cf_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures(id),
    CONSTRAINT fk_cf_venue FOREIGN KEY (venue_id) REFERENCES venues(id),
    CONSTRAINT chk_cf_status CHECK (status IN ('PENDING','SCHEDULED','COMPLETED','CANCELLED','DISPUTED','NO_SHOW_REPORTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contract_no_show_records (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    contract_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    contract_fixture_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    offending_team_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    offending_user_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    reported_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    evidence_note       TEXT         NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'REPORTED',
    moderator_user_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    resolution_note     TEXT,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    decided_at          DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_cns_fixture (contract_fixture_id, offending_team_id),
    CONSTRAINT fk_cns_contract FOREIGN KEY (contract_id) REFERENCES open_contracts(id) ON DELETE CASCADE,
    CONSTRAINT fk_cns_cf FOREIGN KEY (contract_fixture_id) REFERENCES contract_fixtures(id) ON DELETE CASCADE,
    CONSTRAINT fk_cns_team FOREIGN KEY (offending_team_id) REFERENCES teams(id),
    CONSTRAINT fk_cns_user FOREIGN KEY (offending_user_id) REFERENCES users(id),
    CONSTRAINT fk_cns_reporter FOREIGN KEY (reported_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_cns_mod FOREIGN KEY (moderator_user_id) REFERENCES users(id),
    CONSTRAINT chk_cns_status CHECK (status IN ('REPORTED','DISPUTED','CONFIRMED','REVERSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
