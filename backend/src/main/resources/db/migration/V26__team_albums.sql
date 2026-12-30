CREATE TABLE team_album_photos (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    uploader_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    album VARCHAR(80) NOT NULL,
    caption VARCHAR(160) NOT NULL,
    members_only BOOLEAN NOT NULL,
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    cover BOOLEAN NOT NULL DEFAULT FALSE,
    thumbnail MEDIUMBLOB NOT NULL,
    jpeg MEDIUMBLOB NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_album_time(team_id,created_at DESC,id),
    INDEX idx_album_name(team_id,members_only,album,cover),
    FOREIGN KEY (team_id) REFERENCES teams(id),
    FOREIGN KEY (uploader_id) REFERENCES users(id)
);
