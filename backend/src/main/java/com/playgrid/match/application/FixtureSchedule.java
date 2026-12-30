package com.playgrid.match.application;

import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.HashUtils;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class FixtureSchedule {
    private final JdbcTemplate db;
    private final Clock clock;

    public FixtureSchedule(JdbcTemplate db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    public void reserveTeams(UUID home, UUID away, UUID except, Object start, Object end) {
        // Serialize all creation paths on the same ordered pair, even for distinct resources.
        if (db.queryForList("SELECT id FROM teams WHERE id IN (?,?) AND status='ACTIVE' ORDER BY id FOR UPDATE",
                home,away).size()!=2)
            throw ApiException.conflict("TEAM_UNAVAILABLE","Select two different active teams.");
        if (!db.queryForList("""
                SELECT id FROM fixtures WHERE (home_team_id IN (?,?) OR away_team_id IN (?,?))
                  AND id<>? AND status NOT IN ('CANCELLED','EXPIRED','ABANDONED')
                  AND start_at < ? AND end_at > ? LIMIT 1 FOR UPDATE
                """,home,away,home,away,except,end,start).isEmpty())
            throw ApiException.conflict("TEAM_CONFLICT","One team already has a match during this slot.");
    }

    public void validateBooking(UUID booking, UUID format, int capacity) {
        var slots = db.queryForList("""
                SELECT b.id FROM bookings b JOIN resources r ON r.id=b.resource_id AND r.venue_id=b.venue_id
                JOIN venues v ON v.id=b.venue_id JOIN resource_sport_formats rf ON rf.resource_id=r.id
                WHERE b.id=? AND b.booking_status='CONFIRMED' AND b.start_at>? AND r.active
                  AND v.approval_status='APPROVED' AND r.capacity_players>=?
                  AND rf.sport_format_id=? AND (b.sport_format_id IS NULL OR b.sport_format_id=rf.sport_format_id)
                FOR UPDATE
                """,booking,Timestamp.from(clock.instant()),capacity,format);
        if (slots.isEmpty()) throw ApiException.conflict("BOOKING_UNAVAILABLE",
                "Choose a confirmed future slot for this sport with room for both teams and substitutes.");
        if (!db.queryForList("""
                SELECT id FROM fixtures WHERE booking_id=? AND status NOT IN ('CANCELLED','EXPIRED','ABANDONED')
                LIMIT 1 FOR UPDATE
                """,booking).isEmpty())
            throw ApiException.conflict("BOOKING_ASSIGNED","The booking already has a match.");
    }

    public void linkFirst(UUID contract, UUID home, UUID away) {
        var slot = db.queryForMap("""
                SELECT c.booking_id,c.sport_format_id,c.players_per_side,c.substitutes_per_side,b.start_at,b.end_at
                FROM open_contracts c JOIN bookings b ON b.id=c.booking_id WHERE c.id=? FOR UPDATE
                """,contract);
        UUID booking = UUID.fromString(slot.get("booking_id").toString());
        validateBooking(booking,UUID.fromString(slot.get("sport_format_id").toString()),
                2*((int)slot.get("players_per_side")+(int)slot.get("substitutes_per_side")));
        UUID id = UUID.randomUUID();
        reserveTeams(home,away,id,slot.get("start_at"),slot.get("end_at"));
        int added = db.update("""
                INSERT INTO fixtures(id,fixture_ref,home_team_id,away_team_id,sport_format_id,venue_id,resource_id,
                    booking_id,start_at,end_at,status,agreement_version,players_per_side,max_substitutes,
                    rules,scoring,instructions,competitive,match_mode,assigned_by_system)
                SELECT ?,?,h.id,a.id,c.sport_format_id,b.venue_id,b.resource_id,b.id,b.start_at,b.end_at,
                    'OPPONENT_CONFIRMED',c.current_version,c.players_per_side,c.substitutes_per_side,
                    c.rules_text,c.scoring_format,c.equipment_notes,c.intent='COMPETITIVE',
                    IF(c.intent='PRACTICE','PRACTICE','FRIENDLY'),FALSE
                FROM open_contracts c JOIN bookings b ON b.id=c.booking_id
                JOIN teams h ON h.id=c.organizer_team_id AND h.sport_format_id=c.sport_format_id
                JOIN teams a ON a.id=c.opponent_team_id AND a.sport_format_id=c.sport_format_id
                WHERE c.id=? AND (b.team_id IS NULL OR b.team_id IN (h.id,a.id))
                """,id,HashUtils.shortCode("PG-M"),contract);
        if (added!=1 || db.update("""
                UPDATE contract_fixtures SET fixture_id=?,status='SCHEDULED'
                WHERE contract_id=? AND sequence_no=1 AND fixture_id IS NULL AND status IN ('PENDING','SCHEDULED')
                """,id,contract)!=1)
            throw ApiException.conflict("FIXTURE_UNAVAILABLE","The first fixture is closed or incompatible.");
    }

    public void sync(UUID fixture, String state) {
        if (!Set.of("VERIFIED","CANCELLED","EXPIRED","DISPUTED","IN_PROGRESS").contains(state)) return;
        var linked = db.queryForList("SELECT contract_id FROM contract_fixtures WHERE fixture_id=? FOR UPDATE",UUID.class,fixture);
        for (UUID contract : linked) {
            String result = switch (state) {
                case "VERIFIED" -> "COMPLETED";
                case "DISPUTED" -> "DISPUTED";
                case "IN_PROGRESS" -> "SCHEDULED";
                default -> "CANCELLED";
            };
            db.update("UPDATE contract_fixtures SET status=? WHERE fixture_id=? AND status<>'NO_SHOW_REPORTED'",result,fixture);
            db.update("""
                    UPDATE open_contracts c SET status=(
                        SELECT CASE WHEN SUM(status IN ('DISPUTED','NO_SHOW_REPORTED'))>0 THEN 'DISPUTED'
                            WHEN SUM(status NOT IN ('CANCELLED','COMPLETED'))>0 THEN 'ACTIVE'
                            WHEN SUM(status='COMPLETED')>0 THEN 'COMPLETED' ELSE 'CANCELLED' END
                        FROM contract_fixtures WHERE contract_id=c.id
                    ),updated_at=UTC_TIMESTAMP(6) WHERE c.id=?
                    """,contract);
        }
    }
}
