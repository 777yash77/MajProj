-- V19: Persisted PlayGrid profile themes, accessible accent presets, layout modes, featured team, pinned post,
-- and optional team secondary color + motto for authentic sports identity customization.
ALTER TABLE player_profiles
    ADD profile_theme VARCHAR(24) NOT NULL DEFAULT 'CLASSIC',
    ADD accent_preset VARCHAR(24) NOT NULL DEFAULT 'PITCH_GREEN',
    ADD profile_layout VARCHAR(20) NOT NULL DEFAULT 'BALANCED',
    ADD featured_team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD pinned_post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT chk_profile_theme CHECK (profile_theme IN ('CLASSIC','STADIUM','MIDNIGHT','MINIMAL','COMPETITIVE','COMMUNITY')),
    ADD CONSTRAINT chk_accent_preset CHECK (accent_preset IN ('PITCH_GREEN','ELECTRIC_LIME','ROYAL_BLUE','CRIMSON','AMBER','SLATE')),
    ADD CONSTRAINT chk_profile_layout CHECK (profile_layout IN ('BALANCED','COMPACT','SHOWCASE'));

ALTER TABLE teams
    ADD secondary_color VARCHAR(40),
    ADD motto VARCHAR(160);
