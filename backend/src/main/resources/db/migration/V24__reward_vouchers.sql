-- V24: Coin Redemption Vouchers (100 coins = ₹10 off turf booking test-mode direct-venue voucher, plus perks).
-- PlayGrid MVP holds no funds, debits no bank accounts, and never modifies competitive Elo or standings.

CREATE TABLE reward_voucher_catalog (
    code          VARCHAR(48)  NOT NULL,
    category      VARCHAR(24)  NOT NULL,
    title         VARCHAR(120) NOT NULL,
    description   VARCHAR(300) NOT NULL,
    coin_cost     BIGINT       NOT NULL,
    value_paise   BIGINT       NOT NULL DEFAULT 0,
    valid_days    INT          NOT NULL DEFAULT 30,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code),
    CONSTRAINT chk_rvc_cost CHECK (coin_cost > 0),
    CONSTRAINT chk_rvc_val CHECK (value_paise >= 0),
    CONSTRAINT chk_rvc_days CHECK (valid_days > 0),
    CONSTRAINT chk_rvc_cat CHECK (category IN ('TURF', 'COURT', 'GEAR', 'PERK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO reward_voucher_catalog (code, category, title, description, coin_cost, value_paise, valid_days, active) VALUES
    ('TURF_10',    'TURF',  '₹10 Off Turf Booking',        '100 coins = ₹10 off at pilot turfs during direct-venue coordination (test mode).', 100, 1000, 30, TRUE),
    ('COURT_15',   'COURT', '₹15 Off Court Session',       '150 coins = ₹15 off Badminton or Tennis court bookings (test mode).',              150, 1500, 30, TRUE),
    ('BOOST_POST', 'PERK',  'Matchday Highlight Boost',    'Pin one recruitment or highlight post in your local feed badge (test mode).',      200,    0, 14, TRUE),
    ('TURF_25',    'TURF',  '₹25 Off Turf Booking',        '250 coins = ₹25 off at pilot turfs during direct-venue coordination (test mode).', 250, 2500, 30, TRUE),
    ('GEAR_30',    'GEAR',  '₹30 Partner Gear Credit',     '300 coins = ₹30 off partner bibs, balls, or grip tape (test mode).',              300, 3000, 45, TRUE),
    ('TURF_50',    'TURF',  '₹50 Matchday Turf Voucher',   '500 coins = ₹50 off weekend 5v5 or cricket turf bookings (test mode).',           500, 5000, 45, TRUE);

CREATE TABLE user_reward_vouchers (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    voucher_code    VARCHAR(32)  NOT NULL,
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    catalog_code    VARCHAR(48)  NOT NULL,
    title           VARCHAR(120) NOT NULL,
    category        VARCHAR(24)  NOT NULL,
    coins_spent     BIGINT       NOT NULL,
    value_paise     BIGINT       NOT NULL DEFAULT 0,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    idempotency_key VARCHAR(120) NOT NULL,
    is_synthetic    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at      DATETIME(6)  NOT NULL,
    used_at         DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_urv_code (voucher_code),
    UNIQUE KEY uq_urv_idem (idempotency_key),
    INDEX idx_urv_user (user_id, created_at DESC),
    CONSTRAINT fk_urv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_urv_cat FOREIGN KEY (catalog_code) REFERENCES reward_voucher_catalog(code),
    CONSTRAINT chk_urv_status CHECK (status IN ('ACTIVE', 'USED', 'EXPIRED')),
    CONSTRAINT chk_urv_coins CHECK (coins_spent > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
