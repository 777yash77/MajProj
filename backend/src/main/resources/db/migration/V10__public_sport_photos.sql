-- V10 (MySQL 8+/9+): Public sport photos (bounded JPEG, metadata stripped in SportPhotos).
CREATE TABLE public_sport_photos (
    post_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    gallery_team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    description     VARCHAR(160) NOT NULL,
    jpeg            MEDIUMBLOB   NOT NULL,
    PRIMARY KEY (post_id),
    INDEX photos_by_team (gallery_team_id),
    CONSTRAINT fk_psp_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_psp_team FOREIGN KEY (gallery_team_id) REFERENCES teams(id) ON DELETE SET NULL,
    CONSTRAINT chk_psp_jpeg_size CHECK (OCTET_LENGTH(jpeg) BETWEEN 1 AND 524288)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
