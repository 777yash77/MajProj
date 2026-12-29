-- V18: Ensure pilot districts exist on fresh non-demo (prod) databases + feed/social covering indexes.
-- Note: INSERT IGNORE preserves existing district IDs on already-seeded databases.
INSERT IGNORE INTO districts (id, code, name, state_code, state_name, country_code, center_lat, center_lon, created_at) VALUES
    (UUID(), 'COIMBATORE',   'Coimbatore',   'TN', 'Tamil Nadu', 'IN', 11.0168, 76.9558, UTC_TIMESTAMP(6)),
    (UUID(), 'POLLACHI',     'Pollachi',     'TN', 'Tamil Nadu', 'IN', 10.6609, 77.0048, UTC_TIMESTAMP(6)),
    (UUID(), 'METTUPALAYAM', 'Mettupalayam', 'TN', 'Tamil Nadu', 'IN', 11.3000, 76.9400, UTC_TIMESTAMP(6)),
    (UUID(), 'UDUMALPET',    'Udumalpet',    'TN', 'Tamil Nadu', 'IN', 10.5881, 77.2478, UTC_TIMESTAMP(6)),
    (UUID(), 'TIRUPPUR',     'Tiruppur',     'TN', 'Tamil Nadu', 'IN', 11.1085, 77.3411, UTC_TIMESTAMP(6)),
    (UUID(), 'VALPARAI',     'Valparai',     'TN', 'Tamil Nadu', 'IN', 10.3269, 76.9554, UTC_TIMESTAMP(6));

-- Covering indexes to eliminate full-table scans on pilot-scale (4.5k+ posts) social feeds.
CREATE INDEX idx_posts_active_created ON posts (deleted_at, created_at DESC, id DESC);
CREATE INDEX idx_posts_active_district ON posts (deleted_at, audience, district_id, created_at DESC, id DESC);
CREATE INDEX idx_posts_active_audience ON posts (deleted_at, audience, created_at DESC, id DESC);
CREATE INDEX idx_pr_user_post ON post_reactions (user_id, post_id);
CREATE INDEX idx_pc_post_active ON post_comments (post_id, deleted_at);
CREATE INDEX idx_fx_booking_status ON fixtures (booking_id, status);
