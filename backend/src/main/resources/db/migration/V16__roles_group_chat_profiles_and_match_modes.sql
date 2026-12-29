-- V16 (MySQL 8+/9+): Admin + 2 Co-Admin + 2 Captain role hierarchy, team/player profile media & metadata,
-- custom GROUP chats with WhatsApp-style wallpapers, automatic TEAM_GROUP backfill, and play_requests entry_mode.

-- 1. Team role hierarchy: 1 primary ADMIN, up to 2 CO_ADMIN (admin_slot 2..3), up to 2 CAPTAIN (captain_slot 1..2).
ALTER TABLE team_memberships
    DROP CHECK chk_co_admin,
    DROP CHECK chk_membership_role;

UPDATE team_memberships SET role = 'ADMIN', admin_slot = NULL WHERE role = 'CAPTAIN';
UPDATE team_memberships SET role = 'CO_ADMIN' WHERE role = 'CO_CAPTAIN';

ALTER TABLE team_memberships
    ADD captain_slot INT,
    ADD UNIQUE KEY uq_captain_slot (team_id, captain_slot),
    ADD CONSTRAINT chk_membership_role CHECK (role IN ('ADMIN', 'CO_ADMIN', 'CAPTAIN', 'MEMBER', 'GUEST')),
    ADD CONSTRAINT chk_co_admin CHECK (
        (status='ACTIVE' AND role='CO_ADMIN' AND admin_slot IS NOT NULL AND admin_slot IN (2,3) AND is_permanent=TRUE)
        OR ((status<>'ACTIVE' OR role<>'CO_ADMIN') AND admin_slot IS NULL)),
    ADD CONSTRAINT chk_captain_slot CHECK (
        (status='ACTIVE' AND role='CAPTAIN' AND captain_slot IS NOT NULL AND captain_slot IN (1,2) AND is_permanent=TRUE)
        OR ((status<>'ACTIVE' OR role<>'CAPTAIN') AND captain_slot IS NULL));

-- 2. Team & player profile metadata and sanitised JPEG avatar blobs (read only via /photo endpoints).
ALTER TABLE teams
    ADD tagline VARCHAR(140),
    ADD home_ground VARCHAR(140),
    ADD jersey_color VARCHAR(40),
    ADD avatar_jpeg MEDIUMBLOB;

ALTER TABLE player_profiles
    ADD avatar_jpeg MEDIUMBLOB,
    ADD jersey_number INT,
    ADD preferred_hand_foot VARCHAR(30),
    ADD CONSTRAINT chk_jersey_number CHECK (jersey_number IS NULL OR (jersey_number >= 0 AND jersey_number <= 99));

-- 3. Group chat metadata, wallpapers, and custom group member roles.
ALTER TABLE conversations
    ADD description VARCHAR(500),
    ADD wallpaper VARCHAR(32) NOT NULL DEFAULT 'TURF_DOODLE',
    ADD avatar_jpeg MEDIUMBLOB,
    ADD avatar_url VARCHAR(500),
    ADD CONSTRAINT chk_conv_wallpaper CHECK (wallpaper IN (
        'DEFAULT','TURF_DOODLE','NIGHT_PITCH','SLATE_GRID','WARM_SAND','OCEAN_MIST','LIME_PULSE','MINIMAL_DOTS'
    ));

ALTER TABLE conversation_members
    ADD role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    ADD CONSTRAINT chk_conv_member_role CHECK (role IN ('ADMIN','MEMBER'));

-- 4. Explicit match entry mode on play_requests (FREE_AGENT, GROUP, TEAM).
ALTER TABLE play_requests
    ADD entry_mode VARCHAR(20) NOT NULL DEFAULT 'FREE_AGENT',
    ADD CONSTRAINT chk_play_entry_mode CHECK (entry_mode IN ('FREE_AGENT','GROUP','TEAM'));

UPDATE play_requests
SET entry_mode = CASE
    WHEN team_id IS NOT NULL THEN 'TEAM'
    WHEN group_size > 1 THEN 'GROUP'
    ELSE 'FREE_AGENT'
END;

-- 5. Backfill automatic TEAM_GROUP squad chat for every active team missing one.
INSERT INTO conversations (id, kind, team_a_id, request_status, title, description, wallpaper, created_by_user_id, created_at, updated_at)
SELECT UUID(), 'TEAM_GROUP', t.id, 'ACCEPTED', CONCAT(LEFT(t.name, 125), ' Squad Chat'),
       CONCAT('Official squad chat for ', LEFT(t.name, 140)), 'TURF_DOODLE', t.captain_user_id, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM teams t
WHERE t.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1 FROM conversations c WHERE c.kind = 'TEAM_GROUP' AND c.team_a_id = t.id
  );

INSERT IGNORE INTO conversation_members (conversation_id, user_id, role, joined_at)
SELECT c.id, m.user_id, IF(m.role = 'ADMIN', 'ADMIN', 'MEMBER'), UTC_TIMESTAMP(6)
FROM conversations c
JOIN team_memberships m ON m.team_id = c.team_a_id AND m.status = 'ACTIVE' AND m.is_permanent = TRUE
WHERE c.kind = 'TEAM_GROUP';

-- 6. Update current_chat_access view for ADMIN / CO_ADMIN / CAPTAIN and custom GROUP conversations.
CREATE OR REPLACE VIEW current_chat_access AS
SELECT c.id conversation_id, cm.user_id, NULL AS team_id FROM conversations c
JOIN conversation_members cm ON cm.conversation_id=c.id
WHERE c.kind='PLAYER_DM' AND NOT EXISTS (
    SELECT 1 FROM conversation_members other JOIN user_blocks b
      ON (b.blocker_id=cm.user_id AND b.blocked_id=other.user_id)
      OR (b.blocked_id=cm.user_id AND b.blocker_id=other.user_id)
    WHERE other.conversation_id=c.id)
UNION ALL
SELECT c.id, cm.user_id, NULL AS team_id FROM conversations c
JOIN conversation_members cm ON cm.conversation_id=c.id
WHERE c.kind='GROUP'
UNION ALL
SELECT c.id, m.user_id, m.team_id FROM conversations c
JOIN team_memberships m ON m.team_id=c.team_a_id OR m.team_id=c.team_b_id
JOIN teams t ON t.id=m.team_id AND t.status='ACTIVE'
WHERE m.status='ACTIVE' AND m.is_permanent AND
     (c.kind='TEAM_GROUP' OR (c.kind='TEAM_OFFICIAL_DM' AND m.role IN ('ADMIN','CO_ADMIN','CAPTAIN')))
UNION ALL
SELECT c.id, c.created_by_user_id, NULL FROM conversations c WHERE c.kind='VENUE'
UNION ALL
SELECT c.id, v.owner_user_id, NULL FROM conversations c JOIN venues v ON c.venue_id=v.id WHERE c.kind='VENUE'
UNION ALL
SELECT c.id, s.user_id, NULL FROM conversations c JOIN venue_staff s ON c.venue_id=s.venue_id
WHERE c.kind='VENUE' AND s.invite_status='ACTIVE' AND s.can_manage_bookings AND s.revoked_at IS NULL
    AND (s.expires_at IS NULL OR s.expires_at>UTC_TIMESTAMP(6));
