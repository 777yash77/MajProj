CREATE TABLE post_bookmarks (
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(user_id,post_id),
    FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY(post_id) REFERENCES posts(id) ON DELETE CASCADE
);
CREATE TABLE social_follows (
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    kind VARCHAR(8) NOT NULL,
    PRIMARY KEY(user_id,target_id,kind),
    FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
    CHECK(kind IN ('PLAYER','TEAM','CLUB') AND user_id<>target_id)
);
ALTER TABLE posts ADD INDEX idx_public_stream(deleted_at,created_at DESC,id DESC),
    ADD INDEX idx_sport_stream(sport_code,deleted_at,created_at DESC,id DESC);
ALTER TABLE post_comments ADD parent_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_comment_parent FOREIGN KEY(parent_id) REFERENCES post_comments(id),
    ADD INDEX idx_thread(post_id,created_at,id);
ALTER TABLE post_reactions ADD INDEX idx_personal_reactions(user_id,post_id);
