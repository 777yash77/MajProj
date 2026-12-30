package com.playgrid.match.application;

import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.shared.util.LiveUpdates;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ParticipationService {
    private final JdbcTemplate db;
    private final LiveUpdates live;

    public ParticipationService(JdbcTemplate db, LiveUpdates live) {
        this.db = db;
        this.live = live;
    }

    public record Entry(UUID userId, UUID teamId, String name, boolean substitute) {}

    public List<Entry> eligible(UUID id) {
        return db.query("""
                SELECT a.user_id, a.team_id, u.display_name, l.substitute
                FROM fixture_attendance a JOIN fixtures f ON a.fixture_id=f.id JOIN users u ON u.id=a.user_id
                LEFT JOIN fixture_lineups l ON l.fixture_id=f.id AND l.user_id=a.user_id AND l.team_id=a.team_id
                WHERE a.fixture_id=? AND (f.agreement_version=0 OR l.participation='CONFIRMED')
                ORDER BY a.team_id,l.substitute,u.display_name,a.user_id
                """,(r,i)->new Entry(SqlUuid.get(r,"user_id"),SqlUuid.get(r,"team_id"),
                r.getString("display_name"),r.getBoolean("substitute")),id);
    }

    public String ballot(UUID id, List<UUID> requested) {
        var eligible = eligible(id);
        var selected = requested == null ? List.<UUID>of() : requested;
        var distinct = new HashSet<>(selected);
        var actual = eligible.stream().filter(e -> distinct.contains(e.userId())).toList();
        if (selected.size()!=distinct.size() || actual.size()!=selected.size()) {
            throw ApiException.badRequest("INELIGIBLE_PARTICIPANT","Select each checked-in participant once.");
        }
        if (actual.stream().map(Entry::teamId).distinct().count()!=2) {
            throw ApiException.badRequest("CONFIRM_PARTICIPANTS","Confirm who played for both teams.");
        }
        return JsonUtils.toJson(selected.stream().sorted().toList());
    }

    public boolean disagree(UUID id) {
        var votes = db.queryForList("SELECT score_detail_json FROM score_submissions WHERE fixture_id=?",String.class,id);
        // Pre-V22 score rows have an object placeholder instead of an actual player list.
        return votes.size()==2 && (!votes.get(0).equals(votes.get(1)) || !votes.get(0).startsWith("["));
    }

    public void record(UUID id) {
        if (disagree(id)) throw ApiException.conflict("PARTICIPANT_DISPUTE","Both teams must reconcile who played first.");
        db.update("""
                INSERT INTO fixture_participants (fixture_id,user_id,team_id,was_guest,source)
                SELECT a.fixture_id,a.user_id,a.team_id,EXISTS(
                    SELECT 1 FROM team_memberships m WHERE m.team_id=a.team_id AND m.user_id=a.user_id
                    AND m.status='ACTIVE' AND m.role='GUEST'),'MUTUAL'
                FROM fixture_attendance a JOIN fixtures f ON f.id=a.fixture_id
                WHERE a.fixture_id=? AND NOT f.is_synthetic AND 2=(
                    SELECT COUNT(DISTINCT s.submitted_by_user_id) FROM score_submissions s
                    WHERE s.fixture_id=a.fixture_id AND JSON_CONTAINS(s.score_detail_json,JSON_QUOTE(a.user_id)))
                """,id);
        if (db.queryForObject("SELECT COUNT(DISTINCT team_id) FROM fixture_participants WHERE fixture_id=? AND source='MUTUAL'",
                Integer.class,id) != 2)
            throw ApiException.conflict("PARTICIPANT_DISPUTE","Both sides must confirm actual participants from both teams.");
    }

    public void changed(UUID id) {
        live.changed(db.queryForList("""
                SELECT DISTINCT m.user_id FROM team_memberships m JOIN fixtures f
                ON m.team_id IN (f.home_team_id,f.away_team_id) WHERE f.id=? AND m.status='ACTIVE'
                """,UUID.class,id),"match");
    }
}
