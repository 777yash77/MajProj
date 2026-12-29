-- Attendance is evidence of presence, not a claim that somebody took the field.
CREATE TABLE fixture_participants (
    fixture_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    team_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    was_guest BOOLEAN NOT NULL,
    source VARCHAR(20) NOT NULL,
    PRIMARY KEY (fixture_id,user_id),
    INDEX idx_played_history(user_id,fixture_id),
    FOREIGN KEY (fixture_id,user_id) REFERENCES fixture_attendance(fixture_id,user_id) ON DELETE CASCADE,
    FOREIGN KEY (team_id) REFERENCES teams(id),
    CHECK (source IN ('MUTUAL','LEGACY'))
);
-- Preserve the historical basis of existing aggregates without labelling it mutual.
INSERT INTO fixture_participants (fixture_id,user_id,team_id,was_guest,source)
SELECT a.fixture_id,a.user_id,a.team_id,EXISTS(
    SELECT 1 FROM team_memberships m WHERE m.team_id=a.team_id AND m.user_id=a.user_id AND m.role='GUEST'
    AND m.status='ACTIVE'),'LEGACY'
FROM fixture_attendance a JOIN fixtures f ON f.id=a.fixture_id
WHERE f.status='VERIFIED' AND NOT f.is_synthetic;

CREATE TABLE ranking_replay_guard (id INT PRIMARY KEY);
INSERT INTO ranking_replay_guard VALUES (1);
