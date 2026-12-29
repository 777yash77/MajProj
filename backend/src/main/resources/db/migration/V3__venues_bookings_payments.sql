-- V3 (MySQL 8+/9+): Venues, staff permissions, resources, availability/price rules, quotes, concurrent-safe bookings (resource FOR UPDATE + overlap triggers), direct UPI payments & ledger.

CREATE TABLE venues (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    owner_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name                VARCHAR(160) NOT NULL,
    district_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    area_label          VARCHAR(120) NOT NULL,
    address_public      VARCHAR(300) NOT NULL,
    contact_preference  VARCHAR(120),
    description         TEXT,
    latitude            DOUBLE       NOT NULL,
    longitude           DOUBLE       NOT NULL,
    timezone            VARCHAR(50)  NOT NULL DEFAULT 'Asia/Kolkata',
    approval_status     VARCHAR(25)  NOT NULL DEFAULT 'PENDING',
    approved_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    approved_at         DATETIME(6),
    approval_note       TEXT,
    amenities_json      TEXT         NOT NULL DEFAULT ('[]'),
    public_images_json  TEXT         NOT NULL DEFAULT ('[]'),
    monitoring_notice   TEXT,
    synthetic_data      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_venues_district_status (district_id, approval_status),
    INDEX idx_venues_owner (owner_user_id),
    CONSTRAINT fk_venues_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    CONSTRAINT fk_venues_district FOREIGN KEY (district_id) REFERENCES districts(id),
    CONSTRAINT fk_venues_approved_by FOREIGN KEY (approved_by_user_id) REFERENCES users(id),
    CONSTRAINT chk_venue_approval CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE venue_staff (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    venue_id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    staff_label             VARCHAR(80) NOT NULL DEFAULT 'Staff',
    can_manage_bookings     BOOLEAN     NOT NULL DEFAULT TRUE,
    can_manage_schedule     BOOLEAN     NOT NULL DEFAULT FALSE,
    can_view_security       BOOLEAN     NOT NULL DEFAULT FALSE,
    can_manage_security     BOOLEAN     NOT NULL DEFAULT FALSE,
    can_view_evidence       BOOLEAN     NOT NULL DEFAULT FALSE,
    invite_status           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    invited_by_user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    expires_at              DATETIME(6),
    revoked_at              DATETIME(6),
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_venue_staff (venue_id, user_id),
    INDEX idx_venue_staff_user (user_id, invite_status),
    CONSTRAINT fk_vs_venue FOREIGN KEY (venue_id) REFERENCES venues(id) ON DELETE CASCADE,
    CONSTRAINT fk_vs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_vs_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id),
    CONSTRAINT chk_staff_status CHECK (invite_status IN ('PENDING', 'ACTIVE', 'REVOKED', 'EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE resources (
    id                          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    venue_id                    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name                        VARCHAR(100) NOT NULL,
    surface_type                VARCHAR(60),
    timezone                    VARCHAR(50)  NOT NULL DEFAULT 'Asia/Kolkata',
    capacity_players            INT          NOT NULL DEFAULT 10,
    base_price_per_hour_paise   BIGINT       NOT NULL,
    slot_duration_min           INT          NOT NULL DEFAULT 60,
    cancellation_cutoff_hours   INT          NOT NULL DEFAULT 24,
    cancellation_policy_text    TEXT         NOT NULL DEFAULT ('Full direct reconciliation eligible before cutoff; weather closures eligible for reschedule.'),
    active                      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at                  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at                  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version                     BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_resources_venue (venue_id, active),
    CONSTRAINT fk_resources_venue FOREIGN KEY (venue_id) REFERENCES venues(id) ON DELETE CASCADE,
    CONSTRAINT chk_res_capacity CHECK (capacity_players >= 2),
    CONSTRAINT chk_res_price CHECK (base_price_per_hour_paise >= 0),
    CONSTRAINT chk_res_slot CHECK (slot_duration_min >= 30),
    CONSTRAINT chk_res_cutoff CHECK (cancellation_cutoff_hours >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE resource_sport_formats (
    resource_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    sport_format_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (resource_id, sport_format_id),
    CONSTRAINT fk_rsf_resource FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
    CONSTRAINT fk_rsf_format FOREIGN KEY (sport_format_id) REFERENCES sport_formats(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE availability_rules (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    resource_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    day_of_week     INT     NOT NULL,
    open_time       TIME    NOT NULL,
    close_time      TIME    NOT NULL,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT fk_avail_resource FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
    CONSTRAINT chk_avail_dow CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_open_before_close CHECK (close_time > open_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE price_rules (
    id                   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    resource_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    label                VARCHAR(80) NOT NULL,
    day_of_week          INT,
    start_time           TIME        NOT NULL,
    end_time             TIME        NOT NULL,
    price_per_hour_paise BIGINT      NOT NULL,
    priority             INT         NOT NULL DEFAULT 0,
    enabled              BOOLEAN     NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT fk_price_resource FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
    CONSTRAINT chk_price_dow CHECK (day_of_week IS NULL OR day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_price_nonneg CHECK (price_per_hour_paise >= 0),
    CONSTRAINT chk_price_times CHECK (end_time > start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE resource_blocks (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    resource_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    block_type          VARCHAR(25) NOT NULL,
    reason              TEXT        NOT NULL,
    start_at            DATETIME(6) NOT NULL,
    end_at              DATETIME(6) NOT NULL,
    created_by_user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    active              BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_rb_resource FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
    CONSTRAINT fk_rb_user FOREIGN KEY (created_by_user_id) REFERENCES users(id),
    CONSTRAINT chk_block_range CHECK (end_at > start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE booking_quotes (
    id                          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    resource_id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    requested_by_user_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    sport_format_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    start_at                    DATETIME(6) NOT NULL,
    end_at                      DATETIME(6) NOT NULL,
    total_paise                 BIGINT      NOT NULL,
    currency                    VARCHAR(10) NOT NULL DEFAULT 'INR',
    cancellation_cutoff_hours   INT         NOT NULL,
    terms_snapshot_json         TEXT        NOT NULL,
    valid_until                 DATETIME(6) NOT NULL,
    created_at                  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_bq_resource FOREIGN KEY (resource_id) REFERENCES resources(id),
    CONSTRAINT fk_bq_user FOREIGN KEY (requested_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_bq_format FOREIGN KEY (sport_format_id) REFERENCES sport_formats(id),
    CONSTRAINT chk_quote_total CHECK (total_paise >= 0),
    CONSTRAINT chk_quote_range CHECK (end_at > start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bookings (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    booking_ref             VARCHAR(32)  NOT NULL,
    venue_id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    resource_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    quote_id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    booked_by_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    sport_format_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    start_at                DATETIME(6)  NOT NULL,
    end_at                  DATETIME(6)  NOT NULL,
    booking_flow            VARCHAR(25)  NOT NULL DEFAULT 'DIRECT_PAYER',
    booking_status          VARCHAR(30)  NOT NULL DEFAULT 'HOLD',
    payment_summary_status  VARCHAR(30)  NOT NULL DEFAULT 'UNPAID',
    quoted_total_paise      BIGINT       NOT NULL,
    idempotency_key         VARCHAR(100),
    hold_expires_at         DATETIME(6),
    notes                   TEXT,
    cancellation_reason     TEXT,
    cancelled_by_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    cancelled_at            DATETIME(6),
    confirmed_by_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    confirmed_at            DATETIME(6),
    created_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version                 BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_bookings_ref (booking_ref),
    UNIQUE KEY uq_booking_idempotency (booked_by_user_id, idempotency_key),
    INDEX idx_bookings_resource_time (resource_id, start_at, end_at),
    INDEX idx_bookings_venue_status (venue_id, booking_status, start_at),
    INDEX idx_bookings_hold_expiry (booking_status, hold_expires_at),
    CONSTRAINT fk_bookings_venue FOREIGN KEY (venue_id) REFERENCES venues(id),
    CONSTRAINT fk_bookings_resource FOREIGN KEY (resource_id) REFERENCES resources(id),
    CONSTRAINT fk_bookings_quote FOREIGN KEY (quote_id) REFERENCES booking_quotes(id),
    CONSTRAINT fk_bookings_user FOREIGN KEY (booked_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_bookings_team FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT fk_bookings_format FOREIGN KEY (sport_format_id) REFERENCES sport_formats(id),
    CONSTRAINT fk_bookings_cancelled_by FOREIGN KEY (cancelled_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_bookings_confirmed_by FOREIGN KEY (confirmed_by_user_id) REFERENCES users(id),
    CONSTRAINT chk_booking_total CHECK (quoted_total_paise >= 0),
    CONSTRAINT chk_booking_range CHECK (end_at > start_at),
    CONSTRAINT chk_booking_status CHECK (booking_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT chk_booking_flow CHECK (booking_flow IN ('DIRECT_PAYER', 'CONDITIONAL_SPLIT', 'OFFLINE_MANUAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Half-open interval [start_at, end_at) allocation table.
-- Protected by BOTH transactional `resources ... FOR UPDATE` row locking in Java AND BEFORE INSERT/UPDATE triggers below!
CREATE TABLE booking_allocations (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    resource_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    booking_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    resource_block_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    allocation_status   VARCHAR(30) NOT NULL,
    start_at            DATETIME(6) NOT NULL,
    end_at              DATETIME(6) NOT NULL,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    released_at         DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_allocations_booking (booking_id),
    INDEX idx_allocations_resource_block (resource_block_id),
    INDEX idx_alloc_resource_active_range (resource_id, allocation_status, start_at, end_at),
    CONSTRAINT fk_alloc_resource FOREIGN KEY (resource_id) REFERENCES resources(id),
    CONSTRAINT fk_alloc_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    CONSTRAINT fk_alloc_block FOREIGN KEY (resource_block_id) REFERENCES resource_blocks(id) ON DELETE CASCADE,
    CONSTRAINT chk_alloc_range CHECK (end_at > start_at),
    CONSTRAINT chk_alloc_status CHECK (allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE', 'RELEASED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

DELIMITER $$
CREATE TRIGGER trg_alloc_no_overlap_ins
BEFORE INSERT ON booking_allocations
FOR EACH ROW
BEGIN
    IF NEW.allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE') THEN
        IF EXISTS (
            SELECT 1 FROM booking_allocations
            WHERE resource_id = NEW.resource_id
              AND allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE')
              AND start_at < NEW.end_at
              AND end_at > NEW.start_at
        ) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ex_no_overlapping_active_allocation';
        END IF;
    END IF;
END$$

CREATE TRIGGER trg_alloc_no_overlap_upd
BEFORE UPDATE ON booking_allocations
FOR EACH ROW
BEGIN
    IF NEW.allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE') THEN
        IF EXISTS (
            SELECT 1 FROM booking_allocations
            WHERE resource_id = NEW.resource_id
              AND id <> NEW.id
              AND allocation_status IN ('HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED', 'MANUAL_BLOCK', 'MAINTENANCE')
              AND start_at < NEW.end_at
              AND end_at > NEW.start_at
        ) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ex_no_overlapping_active_allocation';
        END IF;
    END IF;
END$$
DELIMITER ;

CREATE TABLE payment_obligations (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    booking_id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    obligation_type         VARCHAR(35)  NOT NULL,
    mode                    VARCHAR(30)  NOT NULL DEFAULT 'TEST_MANUAL_DIRECT',
    payer_user_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    payer_team_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    recipient_type          VARCHAR(20)  NOT NULL,
    recipient_venue_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    recipient_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    recipient_team_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    amount_paise            BIGINT       NOT NULL,
    claimed_paise           BIGINT       NOT NULL DEFAULT 0,
    acknowledged_paise      BIGINT       NOT NULL DEFAULT 0,
    currency                VARCHAR(10)  NOT NULL DEFAULT 'INR',
    purpose                 VARCHAR(200) NOT NULL,
    status                  VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
    counts_as_venue_receipt BOOLEAN      NOT NULL DEFAULT FALSE,
    due_at                  DATETIME(6),
    idempotency_key         VARCHAR(100),
    created_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version                 BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_obligations_idem (idempotency_key),
    INDEX idx_obligations_booking (booking_id),
    INDEX idx_obligations_payer (payer_user_id, status),
    INDEX idx_obligations_recipient_venue (recipient_venue_id, counts_as_venue_receipt, status),
    CONSTRAINT fk_ob_booking FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT fk_ob_payer_user FOREIGN KEY (payer_user_id) REFERENCES users(id),
    CONSTRAINT fk_ob_payer_team FOREIGN KEY (payer_team_id) REFERENCES teams(id),
    CONSTRAINT fk_ob_rec_venue FOREIGN KEY (recipient_venue_id) REFERENCES venues(id),
    CONSTRAINT fk_ob_rec_user FOREIGN KEY (recipient_user_id) REFERENCES users(id),
    CONSTRAINT fk_ob_rec_team FOREIGN KEY (recipient_team_id) REFERENCES teams(id),
    CONSTRAINT chk_ob_amount CHECK (amount_paise >= 0),
    CONSTRAINT chk_ob_claimed CHECK (claimed_paise >= 0),
    CONSTRAINT chk_ob_ack CHECK (acknowledged_paise >= 0),
    CONSTRAINT chk_obligation_status CHECK (status IN ('OPEN', 'CLAIMED', 'PARTIALLY_ACKNOWLEDGED', 'ACKNOWLEDGED', 'DISPUTED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_evidence (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    obligation_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    submitted_by_user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    claimed_amount_paise    BIGINT       NOT NULL,
    method                  VARCHAR(30)  NOT NULL,
    external_reference      VARCHAR(120),
    evidence_object_key     VARCHAR(255),
    verification_label      VARCHAR(35)  NOT NULL DEFAULT 'UNVERIFIED_CLAIM',
    status                  VARCHAR(25)  NOT NULL DEFAULT 'SUBMITTED',
    acknowledged_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    acknowledged_at         DATETIME(6),
    review_note             TEXT,
    idempotency_key         VARCHAR(100),
    submitted_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_evidence_idem (idempotency_key),
    INDEX idx_payment_evidence_obligation (obligation_id),
    CONSTRAINT fk_pe_obligation FOREIGN KEY (obligation_id) REFERENCES payment_obligations(id),
    CONSTRAINT fk_pe_submitted_by FOREIGN KEY (submitted_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_pe_ack_by FOREIGN KEY (acknowledged_by_user_id) REFERENCES users(id),
    CONSTRAINT chk_pe_amount CHECK (claimed_amount_paise > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_disputes (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    obligation_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    raised_by_user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    reason                  TEXT        NOT NULL,
    status                  VARCHAR(25) NOT NULL DEFAULT 'OPEN',
    resolved_by_user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    resolution_note         TEXT,
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at             DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_pd_obligation FOREIGN KEY (obligation_id) REFERENCES payment_obligations(id),
    CONSTRAINT fk_pd_raised_by FOREIGN KEY (raised_by_user_id) REFERENCES users(id),
    CONSTRAINT fk_pd_resolved_by FOREIGN KEY (resolved_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_ledger_entries (
    id                      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    booking_id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    obligation_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    evidence_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    entry_type              VARCHAR(40) NOT NULL,
    amount_paise            BIGINT      NOT NULL,
    actor_user_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    counts_as_venue_receipt BOOLEAN     NOT NULL DEFAULT FALSE,
    note                    TEXT,
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_payment_ledger_booking (booking_id, created_at),
    CONSTRAINT fk_ple_booking FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT fk_ple_obligation FOREIGN KEY (obligation_id) REFERENCES payment_obligations(id),
    CONSTRAINT fk_ple_evidence FOREIGN KEY (evidence_id) REFERENCES payment_evidence(id),
    CONSTRAINT fk_ple_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
