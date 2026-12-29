-- Personal membership persists. Team and venue permissions are always derived from current grants.
CREATE VIEW current_chat_access AS
SELECT c.id conversation_id, cm.user_id, NULL AS team_id FROM conversations c
JOIN conversation_members cm ON cm.conversation_id=c.id
WHERE c.kind='PLAYER_DM' AND NOT EXISTS (
    SELECT 1 FROM conversation_members other JOIN user_blocks b
      ON (b.blocker_id=cm.user_id AND b.blocked_id=other.user_id)
      OR (b.blocked_id=cm.user_id AND b.blocker_id=other.user_id)
    WHERE other.conversation_id=c.id)
UNION ALL
SELECT c.id,m.user_id,m.team_id FROM conversations c
JOIN team_memberships m ON m.team_id=c.team_a_id OR m.team_id=c.team_b_id
JOIN teams t ON t.id=m.team_id AND t.status='ACTIVE'
WHERE m.status='ACTIVE' AND m.is_permanent AND
     (c.kind='TEAM_GROUP' OR (c.kind='TEAM_OFFICIAL_DM' AND m.role IN ('CAPTAIN','CO_CAPTAIN')))
UNION ALL
SELECT c.id,c.created_by_user_id,NULL FROM conversations c WHERE c.kind='VENUE'
UNION ALL
SELECT c.id,v.owner_user_id,NULL FROM conversations c JOIN venues v ON c.venue_id=v.id WHERE c.kind='VENUE'
UNION ALL
SELECT c.id,s.user_id,NULL FROM conversations c JOIN venue_staff s ON c.venue_id=s.venue_id
WHERE c.kind='VENUE' AND s.invite_status='ACTIVE' AND s.can_manage_bookings AND s.revoked_at IS NULL
    AND (s.expires_at IS NULL OR s.expires_at>UTC_TIMESTAMP(6));
