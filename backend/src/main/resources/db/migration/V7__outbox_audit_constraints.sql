-- V7 (MySQL 8+/9+): Durable database-backed transactional outbox, delivery tracking, and append-only audit log.

CREATE TABLE outbox_events (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    topic           VARCHAR(60) NOT NULL,
    aggregate_type  VARCHAR(40) NOT NULL,
    aggregate_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    payload_json    TEXT        NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts        INT         NOT NULL DEFAULT 0,
    max_attempts    INT         NOT NULL DEFAULT 5,
    next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    locked_until    DATETIME(6),
    last_error      TEXT,
    produced_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6),
    PRIMARY KEY (id),
    INDEX idx_outbox_pending (status, next_attempt_at),
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE alert_deliveries (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    outbox_event_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    notification_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    venue_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    channel           VARCHAR(25) NOT NULL,
    recipient_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status            VARCHAR(20) NOT NULL,
    produced_at       DATETIME(6) NOT NULL,
    delivered_at      DATETIME(6),
    latency_ms        BIGINT,
    attempt_number    INT         NOT NULL DEFAULT 1,
    error_message     TEXT,
    created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_alert_deliveries_venue (venue_id, created_at DESC),
    CONSTRAINT fk_ad_outbox FOREIGN KEY (outbox_event_id) REFERENCES outbox_events(id) ON DELETE SET NULL,
    CONSTRAINT fk_ad_notif FOREIGN KEY (notification_id) REFERENCES notifications(id) ON DELETE SET NULL,
    CONSTRAINT fk_ad_venue FOREIGN KEY (venue_id) REFERENCES venues(id) ON DELETE CASCADE,
    CONSTRAINT fk_ad_recipient FOREIGN KEY (recipient_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE audit_events (
    id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (UUID()),
    actor_user_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    action         VARCHAR(80) NOT NULL,
    entity_type    VARCHAR(40) NOT NULL,
    entity_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    venue_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    team_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    correlation_id VARCHAR(64),
    metadata_json  TEXT        NOT NULL DEFAULT ('{}'),
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_audit_events_entity (entity_type, entity_id, created_at DESC),
    INDEX idx_audit_events_venue (venue_id, created_at DESC),
    INDEX idx_audit_events_actor (actor_user_id, created_at DESC),
    CONSTRAINT fk_ae_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
