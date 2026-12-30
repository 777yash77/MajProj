package com.playgrid.match.application;

import com.playgrid.match.api.PreparationController.*;
import com.playgrid.notification.application.NotificationService;
import com.playgrid.shared.audit.AuditService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.GeoUtils;
import com.playgrid.shared.util.HashUtils;
import com.playgrid.shared.util.LiveUpdates;
import com.playgrid.team.application.TeamService;
import com.playgrid.venue.application.VenueAccessService;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PreparationService {
    private final JdbcTemplate db;
    private final TeamService teams;
    private final VenueAccessService venues;
    private final AuditService audit;
    private final LiveUpdates live;
    private final NotificationService inbox;
    private final Clock clock;
    private final com.playgrid.match.application.FixtureSchedule schedule;
    private final ParticipationService participation;

    public PreparationService(com.playgrid.match.application.FixtureSchedule schedule, JdbcTemplate db, TeamService teams, VenueAccessService venues,
                              AuditService audit, LiveUpdates live, NotificationService inbox, Clock clock, ParticipationService participation) {
        this.participation = participation;
        this.db = db;
        this.teams = teams;
        this.venues = venues;
        this.audit = audit;
        this.live = live;
        this.inbox = inbox;
        this.clock = clock;
        this.schedule = schedule;
    }

    private record Game(UUID id, UUID home, UUID away, UUID venue, UUID booking, int version,
                        int size, int subs, String status, Instant start, Instant end) {
        boolean includes(UUID team) { return home.equals(team) || away.equals(team); }
        boolean open(Instant now) {
            return !now.isBefore(start.minusSeconds(1800)) && now.isBefore(start.plusSeconds(900)) && now.isBefore(end);
        }
    }

    private static final Set<String> PRE = Set.of("OPPONENT_CONFIRMED", "LINEUPS_CONFIRMED", "AWAITING_CHECK_IN", "READY_TO_START");

    private static void check(boolean valid, String message) {
        if (!valid) throw ApiException.conflict("MATCH_CONDITION", message);
    }

    private Game game(UUID id, Integer version) {
        var g = db.query("SELECT * FROM fixtures WHERE id=? FOR UPDATE", (r,i) ->
                new Game(id, SqlUuid.get(r,"home_team_id"), SqlUuid.get(r,"away_team_id"),
                        SqlUuid.get(r,"venue_id"), SqlUuid.get(r,"booking_id"), r.getInt("agreement_version"),
                        r.getInt("players_per_side"), r.getInt("max_substitutes"), r.getString("status"),
                        r.getTimestamp("start_at").toInstant(), r.getTimestamp("end_at").toInstant()), id)
                .stream().findFirst().orElseThrow(() -> ApiException.notFound("MATCH_MISSING", "Match not found"));
        check(version == null || version == g.version, "Agreement changed. Review the new version.");
        return g;
    }

    private List<UUID> recipients(Game g) {
        return db.queryForList("""
                SELECT user_id FROM fixture_lineups WHERE fixture_id=?
                UNION SELECT user_id FROM team_memberships WHERE team_id IN (?,?) AND status='ACTIVE'
                  AND role IN ('ADMIN','CO_ADMIN','CAPTAIN')
                UNION SELECT owner_user_id FROM venues WHERE id=?
                """, UUID.class, g.id, g.home, g.away, g.venue);
    }

    private void notify(UUID user, UUID id, String title, String message) {
        inbox.createAndDispatch(user, "MATCH", "INFO", title, message, "/matches?id=" + id,
                null, "FIXTURE", id, false, clock.instant(), null);
    }

    public UUID configure(UUID id, UUID actor, Agreement a) {
        var previous = id == null ? null : game(id, a.version());
        if (previous != null) {
            check(previous.home.equals(a.home()) && previous.away.equals(a.away())
                    && (PRE.contains(previous.status) || previous.status.equals("DRAFT")), "Cannot revise this match.");
            check(db.queryForObject("""
                    SELECT COUNT(*) FROM fixtures WHERE id=? AND (challenge_id IS NULL OR booking_id=?)
                    AND (series_id IS NULL OR (resource_id=(SELECT resource_id FROM bookings WHERE id=?)
                    AND start_at=(SELECT start_at FROM bookings WHERE id=?) AND end_at=(SELECT end_at FROM bookings WHERE id=?)))
                    """, Integer.class, id, a.bookingId(), a.bookingId(), a.bookingId(), a.bookingId()) == 1,
                    "The linked agreement requires the original slot.");
        }
        if (id!=null) {
            check(db.queryForList("SELECT id FROM contract_fixtures WHERE fixture_id=?",id).isEmpty(),
                    "This match uses accepted contract terms. Cancel it before organising a replacement.");
            check(db.queryForList("""
                    SELECT c.id FROM challenges c JOIN fixtures f ON f.challenge_id=c.id
                    WHERE f.id=? AND c.players_per_side IS NOT NULL AND c.players_per_side<>?
                    """,id,a.players()).isEmpty(),"Use the agreed challenge team size.");
        }
        var home = teams.requireTeam(a.home());
        teams.requireOfficialRepresentative(home, actor);
        check(!a.home().equals(a.away()) && !teams.isOfficialRepresentative(a.away(), actor),
                "Choose an independent opponent.");
        var slots = db.queryForList("""
                SELECT b.*, r.capacity_players, sf.sport_id FROM bookings b
                JOIN resources r ON r.id=b.resource_id AND r.venue_id=b.venue_id AND r.active
                JOIN venues v ON v.id=b.venue_id AND v.approval_status='APPROVED'
                JOIN sport_formats sf ON sf.id=? AND sf.team_based
                JOIN sport_formats af ON af.sport_id=sf.sport_id
                JOIN teams t ON t.id=? AND t.sport_format_id=af.id AND t.status='ACTIVE'
                WHERE b.id=? AND b.booking_status='CONFIRMED' AND b.start_at>?
                  AND (b.booked_by_user_id=? OR b.team_id=?) AND (b.team_id IS NULL OR b.team_id=?)
                  AND EXISTS (SELECT 1 FROM resource_sport_formats rf JOIN sport_formats f ON rf.sport_format_id=f.id
                              WHERE rf.resource_id=r.id AND f.sport_id=sf.sport_id
                              AND (b.sport_format_id IS NULL OR b.sport_format_id=f.id))
                FOR UPDATE
                """, home.getSportFormatId(), a.away(), a.bookingId(), Timestamp.from(clock.instant()), actor, a.home(), a.home());
        check(!slots.isEmpty() && "ACTIVE".equals(home.getStatus()), "Select a confirmed future booking and teams for the same sport.");
        var s = slots.get(0);
        check(2 * (a.players() + a.substitutes()) <= (int)s.get("capacity_players"), "Players and substitutes exceed venue capacity.");
        UUID key = id == null ? UUID.randomUUID() : id;
        schedule.reserveTeams(a.home(),a.away(),key,s.get("start_at"),s.get("end_at"));
        check(db.queryForObject("""
                SELECT COUNT(*) FROM fixtures WHERE id<>? AND resource_id=? AND start_at<? AND end_at>?
                AND status NOT IN ('CANCELLED','EXPIRED','ABANDONED')
                """, Integer.class, key, s.get("resource_id"), s.get("end_at"), s.get("start_at")) == 0, "Slot already assigned.");
        if (previous == null) {
            db.update("""
                    INSERT INTO fixtures(id,fixture_ref,home_team_id,away_team_id,sport_format_id,venue_id,resource_id,start_at,end_at,status)
                    VALUES (?,?,?,?,?,?,?,?,?,'DRAFT')
                    """, key, HashUtils.shortCode("PG-M"), a.home(), a.away(), home.getSportFormatId(),
                    s.get("venue_id"), s.get("resource_id"), s.get("start_at"), s.get("end_at"));
        } else {
            live.changed(recipients(previous), "match");
            db.update("DELETE FROM fixture_attendance WHERE fixture_id=?", id);
            db.update("DELETE FROM fixture_lineups WHERE fixture_id=?", id);
        }
        db.update("""
                UPDATE fixtures SET booking_id=?,venue_id=?,resource_id=?,start_at=?,end_at=?,players_per_side=?,
                  max_substitutes=?,competitive=?,rules=?,scoring=?,instructions=?,agreement_version=agreement_version+1,
                  status='DRAFT',updated_at=UTC_TIMESTAMP(6) WHERE id=?
                """, a.bookingId(), s.get("venue_id"), s.get("resource_id"), s.get("start_at"), s.get("end_at"),
                a.players(), a.substitutes(), a.competitive(), a.rules(), a.scoring(), a.instructions(), key);
        Game g = game(key, null);
        audit.record(actor,"MATCH_AGREEMENT","FIXTURE",key,Map.of("version",g.version,"terms",a));
        for (UUID u : recipients(g)) if (teams.isOfficialRepresentative(g.away, u))
            notify(u,key,"Match proposal",home.getName() + " requests your approval for version " + g.version);
        live.changed(recipients(g), "match");
        return key;
    }

    public void select(UUID id, UUID actor, Selection input) {
        var g = game(id, input.version());
        UUID team = input.teamId();
        check(g.includes(team) && PRE.contains(g.status), "Lineup changes require opponent approval.");
        teams.requireOfficialRepresentative(teams.requireTeam(team), actor);
        check(input.starters().size() == g.size && input.substitutes().size() <= g.subs, "Select the agreed number of starters and substitutes.");
        List<UUID> players = new ArrayList<>(input.starters());
        players.addAll(input.substitutes());
        check(new HashSet<>(players).size() == players.size(), "Duplicate player.");
        var old = db.queryForList("SELECT user_id FROM fixture_lineups WHERE fixture_id=? AND team_id=?", UUID.class,id,team);
        var declined = db.queryForList("SELECT user_id FROM fixture_lineups WHERE fixture_id=? AND team_id=? AND participation='UNAVAILABLE'", UUID.class,id,team);
        check(Collections.disjoint(declined,players),"Replace unavailable players before saving.");
        // Serialize selections on the same player across different fixtures. Current reads follow the lock.
        players.sort(Comparator.naturalOrder());
        for (UUID user : players) {
            db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE", user);
            check(db.queryForObject("""
                    SELECT COUNT(*) FROM court_players cp JOIN court_games cg ON cg.id=cp.game_id
                    WHERE cp.user_id=? AND cg.status<>'CANCELLED' AND cg.start_at<? AND cg.end_at>?
                    """,Integer.class,user,Timestamp.from(g.end),Timestamp.from(g.start))==0,
                    "Player already has a court game at this time.");
            check(teams.isPermanentActiveMember(team,user), "Select active permanent roster members.");
            check(db.queryForObject("""
                    SELECT COUNT(*) FROM fixture_lineups l JOIN fixtures f ON f.id=l.fixture_id
                    WHERE l.user_id=? AND ((f.id=? AND l.team_id<>?) OR (f.id<>? AND l.participation<>'UNAVAILABLE'
                    AND f.status NOT IN ('CANCELLED','EXPIRED','ABANDONED') AND f.start_at<? AND f.end_at>?))
                    """,Integer.class,user,id,team,id,Timestamp.from(g.end),Timestamp.from(g.start)) == 0,
                    "Player is already on the opposite side or in an overlapping match.");
        }
        for (UUID user : old) if (!players.contains(user)) {
            db.update("DELETE FROM fixture_attendance WHERE fixture_id=? AND user_id=?",id,user);
            db.update("DELETE FROM fixture_lineups WHERE fixture_id=? AND user_id=?",id,user);
        }
        for (UUID user : players) {
            boolean sub = input.substitutes().contains(user);
            if (old.contains(user)) {
                db.update("UPDATE fixture_lineups SET substitute=? WHERE fixture_id=? AND user_id=?",sub,id,user);
            } else {
                db.update("INSERT INTO fixture_lineups(id,fixture_id,team_id,user_id,substitute) VALUES (UUID(),?,?,?,?)",id,team,user,sub);
                notify(user,id,"You’re in the lineup","Confirm availability for " + teams.requireTeam(team).getName() + ".");
            }
        }
        audit.record(actor,"LINEUP_SELECTED","FIXTURE",id,g.venue,team,Map.of("selection",input));
        live.changed(old, "match");
        refresh(g);
    }

    private void state(Game g, String status) {
        if (!g.status.equals(status))
            db.update("UPDATE fixtures SET status=?,updated_at=UTC_TIMESTAMP(6) WHERE id=?",status,g.id);
        if (!g.status.equals(status)) schedule.sync(g.id,status);
        live.changed(recipients(g), "match");
    }

    private String refresh(Game g) {
        Instant now = clock.instant();
        if (!now.isBefore(g.start.plusSeconds(900)) || !now.isBefore(g.end)) {
            state(g,"EXPIRED");
            return "EXPIRED";
        }
        var counts = db.query("""
                SELECT l.team_id,COUNT(*) AS accepted,COUNT(a.id) AS arrived
                FROM fixture_lineups l JOIN team_memberships m ON m.team_id=l.team_id AND m.user_id=l.user_id
                    AND m.status='ACTIVE' AND m.is_permanent
                LEFT JOIN fixture_attendance a ON a.fixture_id=l.fixture_id AND a.user_id=l.user_id AND a.team_id=l.team_id
                WHERE l.fixture_id=? AND l.participation='CONFIRMED' AND NOT l.substitute GROUP BY l.team_id
                """,(r,i) -> new int[]{r.getInt("accepted"),r.getInt("arrived")},g.id);
        String next = "OPPONENT_CONFIRMED";
        if (counts.size()==2 && counts.stream().allMatch(c -> c[0]==g.size)) {
            next = !g.open(now) ? "LINEUPS_CONFIRMED" :
                    counts.stream().allMatch(c -> c[1]==g.size) ? "READY_TO_START" : "AWAITING_CHECK_IN";
        }
        if ("AWAITING_CHECK_IN".equals(next) && !"AWAITING_CHECK_IN".equals(g.status)) {
            for (UUID u : db.queryForList("SELECT user_id FROM fixture_lineups WHERE fixture_id=? AND participation='CONFIRMED'",UUID.class,g.id))
                notify(u,g.id,"PlayGrid Check-In","Check in at the venue before the window closes.");
        }
        state(g,next);
        return next;
    }

    private void checkSeries(Game g) {
        check(db.queryForList("""
                SELECT f.id FROM fixtures f LEFT JOIN series_agreements s ON s.id=f.series_id
                WHERE f.id=? AND (f.series_id IS NULL OR s.status='ACTIVE') FOR UPDATE
                """,g.id).size()==1, "Complete the current series agreement first.");
    }

    public void act(UUID id, UUID actor, String action, int version) {
        Game g = game(id, version);
        boolean home = teams.isOfficialRepresentative(g.home, actor);
        boolean away = teams.isOfficialRepresentative(g.away, actor);
        boolean draft = g.status.equals("DRAFT");
        check(draft || PRE.contains(g.status), "This match is closed for preparation.");
        switch (action) {
            case "approve" -> {
                check(draft && g.version > 0 && g.size>0 && away && !home && clock.instant().isBefore(g.start),
                        "An independent opponent administrator must approve the current terms before kickoff.");
                checkSeries(g);
                state(g,"OPPONENT_CONFIRMED");
            }
            case "cancel" -> {
                check(home || away, "Only participating team administrators can cancel.");
                state(g,"CANCELLED");
            }
            case "start" -> {
                check((home || away) && !draft && g.open(clock.instant()), "Start requires an administrator during check-in.");
                check(db.queryForList("""
                        SELECT b.id FROM bookings b JOIN resources r ON b.resource_id=r.id
                        JOIN venues v ON v.id=b.venue_id WHERE b.id=? AND b.booking_status='CONFIRMED'
                        AND v.approval_status='APPROVED' AND r.active AND r.capacity_players>=? FOR UPDATE
                        """, g.booking, 2*(g.size+g.subs)).size()==1, "Booking or venue is no longer available.");
                db.queryForList("""
                        SELECT m.id FROM team_memberships m JOIN fixture_lineups l ON l.team_id=m.team_id
                        AND l.user_id=m.user_id WHERE l.fixture_id=? FOR UPDATE
                        """,id);
                checkSeries(g);
                check("READY_TO_START".equals(refresh(g)), "Both teams must have all starters verified.");
                state(g,"IN_PROGRESS");
            }
            case "confirm", "decline" -> {
                check(!draft && db.update("""
                        UPDATE fixture_lineups SET participation=? WHERE fixture_id=? AND user_id=?
                        AND participation='INVITED'
                        """, action.equals("confirm") ? "CONFIRMED" : "UNAVAILABLE",id,actor)==1,
                        "Only invited players can respond once.");
                refresh(g);
            }
            default -> throw ApiException.badRequest("ACTION","Unknown action");
        }
        audit.record(actor,"MATCH_" + action.toUpperCase(Locale.ROOT),"FIXTURE",id,Map.of("version",version));
    }

    public void checkIn(UUID id, UUID actor, Location loc, Assistance staff) {
        Game g = game(id, staff == null ? loc.version() : staff.version());
        Instant now = clock.instant();
        check(g.open(now) && Set.of("LINEUPS_CONFIRMED","AWAITING_CHECK_IN","READY_TO_START").contains(g.status),
                "Check-in opens 30 minutes before kickoff and closes 15 minutes after. Both lineups must be confirmed.");
        UUID user = actor;
        if (staff != null) {
            venues.requireBookingManager(g.venue,actor);
            user = staff.player();
            check(!actor.equals(user) && !teams.isOfficialRepresentative(g.home, actor)
                    && !teams.isOfficialRepresentative(g.away, actor), "Ask independent venue staff to verify attendance.");
        }
        var selected = db.queryForList("""
                SELECT l.team_id FROM fixture_lineups l JOIN team_memberships m ON l.team_id=m.team_id
                AND l.user_id=m.user_id AND m.is_permanent AND m.status='ACTIVE'
                WHERE l.fixture_id=? AND l.user_id=? AND l.participation='CONFIRMED'
                """, UUID.class,id,user);
        check(selected.size()==1, "Only confirmed active players can check in.");
        var venue = db.queryForList("""
                SELECT latitude, longitude, geofence_metres FROM venues v JOIN bookings b ON b.venue_id=v.id
                WHERE v.id=? AND v.approval_status='APPROVED' AND b.id=? AND b.booking_status='CONFIRMED' FOR UPDATE
                """,g.venue,g.booking);
        check(!venue.isEmpty(), "Venue or booking unavailable.");
        if (staff == null) {
            var v = venue.get(0);
            int radius = ((Number) v.get("geofence_metres")).intValue();
            check(Math.abs(loc.latitude())<=90 && Math.abs(loc.longitude())<=180
                    && loc.accuracy()>0 && loc.accuracy()<=Math.min(50,radius/2.0)
                    && !loc.observedAt().isBefore(now.minusSeconds(45)) && !loc.observedAt().isAfter(now.plusSeconds(5)),
                    "Location is stale or inaccurate. Try outdoors or ask venue staff.");
            double metres = GeoUtils.metres(loc.latitude(),loc.longitude(),((Number) v.get("latitude")).doubleValue(),((Number) v.get("longitude")).doubleValue());
            check(metres+loc.accuracy()<=radius,"Outside the verified area or too near its edge. Move closer or ask staff.");
        }
        check(db.queryForObject("SELECT COUNT(*) FROM fixture_attendance WHERE fixture_id=? AND user_id=?",Integer.class,id,user)==0,
                "Already checked in.");
        db.update("""
                INSERT INTO fixture_attendance(id,fixture_id,team_id,user_id,method,verified_by_user_id,checked_in_at)
                VALUES(UUID(),?,?,?,?,?,?)
                """,id,selected.get(0),user,staff==null ? "GPS" : "STAFF_MANUAL",staff==null ? null : actor,Timestamp.from(now));
        audit.record(actor,"MATCH_CHECK_IN","FIXTURE",id,g.venue,selected.get(0),
                Map.of("player",user,"reason",staff==null ? "GPS" : staff.reason()));
        refresh(g);
    }

    public Map<String,Object> detail(UUID id, UUID actor) {
        Game g = game(id,null);
        List<UUID> managed = List.of(g.home,g.away).stream().filter(t -> teams.isOfficialRepresentative(t,actor)).toList();
        boolean manager = false;
        try { venues.requireBookingManager(g.venue,actor); manager = true; }
        catch (ApiException denied) { /* Only team members may proceed. */ }
        if (!manager && !teams.isPermanentActiveMember(g.home,actor) && !teams.isPermanentActiveMember(g.away,actor))
            throw ApiException.forbidden("PRIVATE_LINEUP","Only participants and authorised venue staff can view preparation.");
        if (g.status.equals("LINEUPS_CONFIRMED") && g.open(clock.instant())) refresh(g);
        var result = new LinkedHashMap<String,Object>(db.queryForMap("""
                SELECT f.agreement_version AS version,f.players_per_side AS players,f.max_substitutes AS substitutes,
                  f.competitive,f.rules,f.scoring,f.instructions,IF(f.status='VERIFIED','COMPLETED',f.status) AS status,
                  v.name AS venue,v.approval_status AS approval,v.geofence_metres AS radius,
                  b.payment_summary_status AS payment,b.booking_status AS bookingStatus,b.quoted_total_paise AS pricePaise,
                  s.name AS sport,r.name AS resource
                FROM fixtures f JOIN venues v ON v.id=f.venue_id JOIN resources r ON r.id=f.resource_id
                JOIN sport_formats sf ON sf.id=f.sport_format_id JOIN sports s ON s.id=sf.sport_id
                LEFT JOIN bookings b ON b.id=f.booking_id WHERE f.id=?
                """,id));
        result.put("managed",managed);
        result.put("contractLinked",!db.queryForList("SELECT id FROM contract_fixtures WHERE fixture_id=?",id).isEmpty());
        if (managed.size()==1 && Set.of("IN_PROGRESS","RESULT_PENDING","DISPUTED","CHECK_IN_OPEN").contains(g.status)) {
            result.put("eligible",participation.eligible(id));
            result.put("participantDispute","DISPUTED".equals(g.status) && participation.disagree(id));
            var own = db.queryForList("SELECT home_score AS homeScore,away_score AS awayScore FROM score_submissions WHERE fixture_id=? AND team_id=?",id,managed.get(0));
            if (!own.isEmpty()) result.put("submitted",own.get(0));
        }
        result.put("canAssist",manager && managed.isEmpty());
        result.put("windowOpen",g.open(clock.instant()));
        result.put("startAt",g.start);
        result.put("endAt",g.end);
        result.put("bookingId",g.booking);
        result.put("lineup",db.queryForList("""
                SELECT l.team_id AS teamId,l.user_id AS userId,u.display_name AS name,l.substitute,l.participation,
                       a.method AS attendance
                FROM fixture_lineups l JOIN users u ON u.id=l.user_id
                LEFT JOIN fixture_attendance a ON a.fixture_id=l.fixture_id AND a.user_id=l.user_id
                WHERE l.fixture_id=? ORDER BY l.substitute,u.display_name
                """,id));
        return result;
    }

    public void radius(UUID id, UUID actor, int metres) {
        venues.requireOwner(id,actor);
        check(metres>=25 && metres<=500,"Choose 25–500 metres.");
        db.update("UPDATE venues SET geofence_metres=? WHERE id=?",metres,id);
        audit.record(actor,"CHECK_IN_RADIUS","VENUE",id,Map.of("metres",metres));
    }

    @Scheduled(fixedDelay=15000)
    public void advance() {
        Instant now = clock.instant();
        var ids = db.queryForList("""
                SELECT id FROM fixtures WHERE (status='LINEUPS_CONFIRMED' AND start_at<=?)
                OR (status IN ('DRAFT','OPPONENT_CONFIRMED','AWAITING_CHECK_IN','READY_TO_START')
                    AND (start_at<=? OR end_at<=?)) ORDER BY start_at LIMIT 50 FOR UPDATE SKIP LOCKED
                """,UUID.class,Timestamp.from(now.plusSeconds(1800)),Timestamp.from(now.minusSeconds(900)),Timestamp.from(now));
        for (UUID id : ids) refresh(game(id,null));
    }
}
