-- V20: Backend-authoritative Profile Completion Engine, Configurable Reminders,
-- PlayGrid Coins (non-monetary, non-transferable), Experience Points (XP), Levels & Cosmetic Redemption.
-- Strictly separated from Competitive Elo Rating (never modifies teams.elo_rating or district_standings).

ALTER TABLE player_profiles
    ADD privacy_reviewed_at DATETIME(6),
    ADD is_synthetic BOOLEAN NOT NULL DEFAULT FALSE;

-- Configurable reward catalog (profile milestones = 200 max coins; participation milestones = non-spammy events).
CREATE TABLE reward_catalog (
    code          VARCHAR(48)  NOT NULL,
    category      VARCHAR(24)  NOT NULL,
    title         VARCHAR(120) NOT NULL,
    description   VARCHAR(300) NOT NULL,
    coins         BIGINT       NOT NULL,
    xp            BIGINT       NOT NULL DEFAULT 0,
    one_time      BOOLEAN      NOT NULL DEFAULT TRUE,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code),
    CONSTRAINT chk_rc_coins CHECK (coins >= 0),
    CONSTRAINT chk_rc_xp CHECK (xp >= 0),
    CONSTRAINT chk_rc_cat CHECK (category IN ('PROFILE', 'PARTICIPATION', 'ACHIEVEMENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO reward_catalog (code, category, title, description, coins, xp, one_time, active) VALUES
    ('PROFILE_DISPLAY_USERNAME', 'PROFILE', 'Name & username', 'Set your display name and a unique username.', 10, 0, TRUE, TRUE),
    ('PROFILE_AVATAR',           'PROFILE', 'Profile photo', 'Upload a profile photograph.', 25, 0, TRUE, TRUE),
    ('PROFILE_BIO',              'PROFILE', 'Player bio', 'Add a meaningful biography (10+ characters).', 15, 0, TRUE, TRUE),
    ('PROFILE_SPORTS',           'PROFILE', 'Preferred sports', 'Choose your preferred sports.', 20, 0, TRUE, TRUE),
    ('PROFILE_LOCALITY',         'PROFILE', 'District or locality', 'Add your district or playing area.', 10, 0, TRUE, TRUE),
    ('PROFILE_POSITION',         'PROFILE', 'Position or style', 'Add a playing position or individual-sport preference.', 10, 0, TRUE, TRUE),
    ('PROFILE_SKILL',            'PROFILE', 'Skill level', 'Select your skill level.', 10, 0, TRUE, TRUE),
    ('PROFILE_AVAILABILITY',     'PROFILE', 'Availability', 'Share when you are available to play.', 20, 0, TRUE, TRUE),
    ('PROFILE_COVER',            'PROFILE', 'Cover image', 'Upload a cover photograph.', 20, 0, TRUE, TRUE),
    ('PROFILE_PRIVACY_REVIEW',   'PROFILE', 'Privacy review', 'Review your profile visibility and chat preferences.', 10, 0, TRUE, TRUE),
    ('PROFILE_COMPLETE_BONUS',   'PROFILE', 'Profile 100% bonus', 'Complete your entire sports profile (max 200 total profile coins).', 50, 100, TRUE, TRUE),
    ('FIRST_POST',               'PARTICIPATION', 'First post', 'Publish your first eligible community post.', 10, 20, TRUE, TRUE),
    ('FIRST_TEAM',               'PARTICIPATION', 'First team', 'Join or create your first permanent team.', 20, 30, TRUE, TRUE),
    ('FIRST_VERIFIED_MATCH',     'PARTICIPATION', 'First verified match', 'Complete your first verified match.', 30, 25, TRUE, TRUE),
    ('FIVE_VERIFIED_MATCHES',    'PARTICIPATION', 'Five verified matches', 'Complete 5 verified matches.', 50, 50, TRUE, TRUE),
    ('TEN_VERIFIED_MATCHES',     'PARTICIPATION', 'Ten verified matches', 'Complete 10 verified matches.', 100, 100, TRUE, TRUE),
    ('FIRST_SPORTSMANSHIP',      'ACHIEVEMENT',   'First sportsmanship badge', 'Earn your first sportsmanship achievement.', 25, 40, TRUE, TRUE),
    ('FIRST_INDIVIDUAL_MATCH',   'PARTICIPATION', 'First individual match', 'Complete your first eligible individual-sport match.', 30, 25, TRUE, TRUE);

-- Configurable deterministic account level thresholds (separate from Bronze–Diamond competitive tiers).
CREATE TABLE xp_level_thresholds (
    level  INT    NOT NULL,
    min_xp BIGINT NOT NULL,
    PRIMARY KEY (level),
    CONSTRAINT chk_xpl_level CHECK (level >= 1),
    CONSTRAINT chk_xpl_min CHECK (min_xp >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO xp_level_thresholds (level, min_xp) VALUES
    (1, 0), (2, 100), (3, 250), (4, 500), (5, 850),
    (6, 1300), (7, 1900), (8, 2650), (9, 3550), (10, 4600);

-- Non-monetary cosmetic redemption catalog (never affects rankings, verification, or reliability).
CREATE TABLE cosmetic_items (
    code          VARCHAR(48)  NOT NULL,
    item_type     VARCHAR(24)  NOT NULL,
    name          VARCHAR(120) NOT NULL,
    description   VARCHAR(300) NOT NULL,
    coin_cost     BIGINT       NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code),
    CONSTRAINT chk_ci_cost CHECK (coin_cost > 0),
    CONSTRAINT chk_ci_type CHECK (item_type IN ('ACCENT', 'THEME', 'AVATAR_FRAME', 'ACHIEVEMENT_FRAME', 'COVER_COLLECTION', 'HEADER_STYLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO cosmetic_items (code, item_type, name, description, coin_cost, active) VALUES
    ('ACCENT_CLASSIC',    'ACCENT',            'Classic profile accent',       'Refined emerald accent highlight for your profile.', 50, TRUE),
    ('THEME_STADIUM',     'THEME',             'Stadium profile theme',        'Evening turf header tone inspired by floodlit pitches.', 75, TRUE),
    ('THEME_MIDNIGHT',    'THEME',             'Midnight profile theme',       'Deep navy athletic header palette.', 100, TRUE),
    ('FRAME_AVATAR',      'AVATAR_FRAME',      'Custom avatar frame',          'Crisp ring border around your profile crest.', 100, TRUE),
    ('FRAME_ACHIEVEMENT', 'ACHIEVEMENT_FRAME', 'Animated achievement frame',   'Subtle emblem highlight for verified milestones.', 150, TRUE),
    ('COVER_COLLECTION',  'COVER_COLLECTION',  'Sports cover collection',      'Curated minimal stadium banner artwork.', 150, TRUE),
    ('HEADER_SPECIAL',    'HEADER_STYLE',      'Special profile header style', 'Showcase masthead layout for your sports résumé.', 200, TRUE);

-- Authoritative wallet (locked FOR UPDATE on every earn, spend, and reversal).
CREATE TABLE user_reward_wallets (
    user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    coin_balance BIGINT      NOT NULL DEFAULT 0,
    xp_total     BIGINT      NOT NULL DEFAULT 0,
    level        INT         NOT NULL DEFAULT 1,
    is_synthetic BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_urw_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_urw_balance CHECK (coin_balance >= 0),
    CONSTRAINT chk_urw_xp CHECK (xp_total >= 0),
    CONSTRAINT chk_urw_level CHECK (level >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One-time milestone lock table prevents duplicate grants even under concurrent requests or different idempotency keys.
CREATE TABLE user_reward_claims (
    user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reward_code  VARCHAR(48) NOT NULL,
    claimed_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, reward_code),
    CONSTRAINT fk_urc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_urc_code FOREIGN KEY (reward_code) REFERENCES reward_catalog(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Immutable auditable ledger of every coin & XP movement (never silently rewritten; use REVERSAL/ADJUST rows).
CREATE TABLE reward_transactions (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    tx_type         VARCHAR(20)  NOT NULL,
    reward_code     VARCHAR(48),
    source_event    VARCHAR(100) NOT NULL,
    coins_delta     BIGINT       NOT NULL,
    xp_delta        BIGINT       NOT NULL DEFAULT 0,
    balance_after   BIGINT       NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    is_synthetic    BOOLEAN      NOT NULL DEFAULT FALSE,
    note            VARCHAR(300),
    actor_user_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_rt_idem (idempotency_key),
    INDEX idx_rt_user_created (user_id, created_at DESC),
    INDEX idx_rt_synthetic (is_synthetic, created_at DESC),
    CONSTRAINT fk_rt_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_rt_type CHECK (tx_type IN ('EARN', 'REDEEM', 'REVERSAL', 'ADJUST')),
    CONSTRAINT chk_rt_bal_after CHECK (balance_after >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- User-owned cosmetics (PRIMARY KEY prevents duplicate purchases under concurrency).
CREATE TABLE user_cosmetics (
    user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    item_code    VARCHAR(48) NOT NULL,
    equipped     BOOLEAN     NOT NULL DEFAULT FALSE,
    purchased_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, item_code),
    CONSTRAINT fk_uc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_uc_item FOREIGN KEY (item_code) REFERENCES cosmetic_items(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- User achievements derived strictly from verified events.
CREATE TABLE user_achievements (
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    badge_code  VARCHAR(48)  NOT NULL,
    title       VARCHAR(120) NOT NULL,
    unlocked_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, badge_code),
    CONSTRAINT fk_ua_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Respectful profile completion reminder state (24h, 3d, 7d, 14d max; stops after final or completion).
CREATE TABLE profile_reminder_state (
    user_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    completed_once   BOOLEAN     NOT NULL DEFAULT FALSE,
    reminders_sent   INT         NOT NULL DEFAULT 0,
    last_sent_at     DATETIME(6),
    snoozed_until    DATETIME(6),
    dismissed        BOOLEAN     NOT NULL DEFAULT FALSE,
    disabled         BOOLEAN     NOT NULL DEFAULT FALSE,
    timezone         VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    quiet_start_hour INT         NOT NULL DEFAULT 22,
    quiet_end_hour   INT         NOT NULL DEFAULT 7,
    is_synthetic     BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_prs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_prs_quiet_start CHECK (quiet_start_hour >= 0 AND quiet_start_hour <= 23),
    CONSTRAINT chk_prs_quiet_end CHECK (quiet_end_hour >= 0 AND quiet_end_hour <= 23)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Unique stage log guarantees duplicate scheduler runs / multi-node jobs NEVER duplicate a reminder.
CREATE TABLE profile_reminder_log (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    stage           INT          NOT NULL,
    notification_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    message         VARCHAR(300) NOT NULL,
    sent_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_prl_user_stage (user_id, stage),
    CONSTRAINT fk_prl_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_prl_stage CHECK (stage IN (1, 2, 3, 4))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
