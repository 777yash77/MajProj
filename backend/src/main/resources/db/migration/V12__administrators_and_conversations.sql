ALTER TABLE team_memberships ADD admin_slot INT;
-- Keep the earliest two appointments on legacy squads. Preserve every membership.
UPDATE team_memberships m JOIN (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY team_id ORDER BY joined_at,id) AS seq
    FROM team_memberships WHERE status='ACTIVE' AND role='CO_CAPTAIN'
) a ON a.id=m.id
SET m.admin_slot=IF(a.seq<=2,a.seq+1,NULL),m.role=IF(a.seq<=2,'CO_CAPTAIN','MEMBER');
ALTER TABLE team_memberships
    ADD UNIQUE KEY uq_admin_slot(team_id,admin_slot),
    ADD CONSTRAINT chk_co_admin CHECK (
        (status='ACTIVE' AND role='CO_CAPTAIN' AND admin_slot IS NOT NULL AND admin_slot IN (2,3) AND is_permanent=TRUE)
        OR ((status<>'ACTIVE' OR role<>'CO_CAPTAIN') AND admin_slot IS NULL));

ALTER TABLE conversations ADD venue_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_chat_venue FOREIGN KEY(venue_id) REFERENCES venues(id),
    ADD INDEX idx_chat_kind(kind,team_a_id,team_b_id);
ALTER TABLE conversation_members ADD muted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD INDEX idx_my_chats(user_id,conversation_id);
ALTER TABLE chat_messages ADD jpeg MEDIUMBLOB,
    ADD client_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD UNIQUE KEY uq_chat_retry(conversation_id,acting_user_id,client_id),
    ADD INDEX idx_chat_history(conversation_id,created_at DESC,id DESC);
