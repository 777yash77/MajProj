-- V2 (MySQL 8+/9+): Clubs, teams, permanent memberships (max 3 active enforced transactionally), invitations, subscriptions.

CREATE TABLE subscription_plans (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    code                    VARCHAR(30)  NOT NULL,
    name                    VARCHAR(80)  NOT NULL,
    monthly_price_paise     BIGINT       NOT NULL,
    roster_capacity         INT          NOT NULL,
    is_club_plan            BOOLEAN      NOT NULL DEFAULT FALSE,
    features_json           TEXT         NOT NULL DEFAULT ('[]'),
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_subscription_plans_code (code),
    CONSTRAINT chk_plan_price CHECK (monthly_price_paise >= 0),
    CONSTRAINT chk_plan_cap CHECK (roster_capacity >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE clubs (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    public_club_id      VARCHAR(32)  NOT NULL,
    name                VARCHAR(140) NOT NULL,
    district_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    description         TEXT,
    logo_url            VARCHAR(500),
    owner_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    child_team_cap      INT          NOT NULL DEFAULT 12,
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_clubs_public_id (public_club_id),
    CONSTRAINT fk_clubs_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_clubs_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    CONSTRAINT chk_club_child_cap CHECK (child_team_cap >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE club_admins (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    club_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    granted_by  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_club_admin (club_id, user_id),
    CONSTRAINT fk_club_admins_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE,
    CONSTRAINT fk_club_admins_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_club_admins_granted_by FOREIGN KEY (granted_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE teams (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    public_team_id      VARCHAR(32)  NOT NULL,
    name                VARCHAR(140) NOT NULL,
    sport_format_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    district_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    club_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    captain_user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    logo_url            VARCHAR(500),
    bio                 TEXT,
    recruitment_open    BOOLEAN      NOT NULL DEFAULT TRUE,
    elo_rating          INT          NOT NULL DEFAULT 1200,
    status              VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_teams_public_id (public_team_id),
    INDEX idx_teams_district_format (district_id, sport_format_id, status),
    INDEX idx_teams_club (club_id),
    INDEX idx_teams_captain (captain_user_id),
    CONSTRAINT fk_teams_format FOREIGN KEY (sport_format_id) REFERENCES sport_formats(id),
    CONSTRAINT fk_teams_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_teams_club FOREIGN KEY (club_id) REFERENCES clubs(id),
    CONSTRAINT fk_teams_captain FOREIGN KEY (captain_user_id) REFERENCES users(id),
    CONSTRAINT chk_team_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE team_memberships (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    team_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    role                VARCHAR(25) NOT NULL,
    is_permanent        BOOLEAN     NOT NULL DEFAULT TRUE,
    position_label      VARCHAR(50),
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at           DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    left_at             DATETIME(6),
    added_by            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    -- Stored generated column emulates PostgreSQL partial unique index:
    -- unique (team_id, user_id) WHERE status = 'ACTIVE' while keeping LEFT/REMOVED history.
    active_member_guard CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN user_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_active_team_member (team_id, active_member_guard),
    INDEX idx_memberships_user_active (user_id, is_permanent, status),
    INDEX idx_memberships_team_active (team_id, status),
    CONSTRAINT fk_tm_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_tm_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_tm_added_by FOREIGN KEY (added_by) REFERENCES users(id),
    CONSTRAINT chk_membership_role CHECK (role IN ('CAPTAIN', 'CO_CAPTAIN', 'MEMBER', 'GUEST')),
    CONSTRAINT chk_membership_status CHECK (status IN ('ACTIVE', 'LEFT', 'REMOVED')),
    CONSTRAINT chk_guest_not_permanent CHECK (NOT (role = 'GUEST' AND is_permanent = TRUE))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE team_invitations (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    team_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    kind                VARCHAR(20) NOT NULL,
    proposed_role       VARCHAR(25) NOT NULL DEFAULT 'MEMBER',
    message             TEXT,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    initiated_by_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    responded_by_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    expires_at          DATETIME(6) NOT NULL,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    responded_at        DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_team_invitations_team (team_id, status),
    INDEX idx_team_invitations_user (user_id, status),
    CONSTRAINT fk_inv_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_inv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_inv_initiated_by FOREIGN KEY (initiated_by_id) REFERENCES users(id),
    CONSTRAINT fk_inv_responded_by FOREIGN KEY (responded_by_id) REFERENCES users(id),
    CONSTRAINT chk_inv_kind CHECK (kind IN ('INVITE', 'APPLICATION')),
    CONSTRAINT chk_inv_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE subscriptions (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    scope_type          VARCHAR(20) NOT NULL,
    scope_id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    plan_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    mode                VARCHAR(25) NOT NULL DEFAULT 'TEST_DEMO',
    starts_at           DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ends_at             DATETIME(6),
    created_by_user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_active_subscription (scope_type, scope_id),
    CONSTRAINT fk_sub_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans(id),
    CONSTRAINT fk_sub_created_by FOREIGN KEY (created_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE entitlement_history (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    subscription_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    scope_type          VARCHAR(20) NOT NULL,
    scope_id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    from_plan_code      VARCHAR(30),
    to_plan_code        VARCHAR(30) NOT NULL,
    old_capacity        INT,
    new_capacity        INT         NOT NULL,
    changed_by_user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    note                TEXT,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_entitlement_history_scope (scope_type, scope_id, created_at DESC),
    CONSTRAINT fk_ent_hist_sub FOREIGN KEY (subscription_id) REFERENCES subscriptions(id) ON DELETE CASCADE,
    CONSTRAINT fk_ent_hist_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
