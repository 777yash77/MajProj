-- V8 (MySQL 8+/9+): A group size preference never enrolls another player.
ALTER TABLE play_requests
    ADD COLUMN group_size INT NOT NULL DEFAULT 1,
    ADD CONSTRAINT chk_play_req_group_size CHECK (group_size > 0);

CREATE TABLE proposal_declines (
    proposal_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    material_version INT         NOT NULL,
    declined_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (proposal_id, user_id, material_version),
    CONSTRAINT fk_pd_proposal FOREIGN KEY (proposal_id) REFERENCES match_proposals(id) ON DELETE CASCADE,
    CONSTRAINT fk_pd_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
