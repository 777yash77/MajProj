package com.playgrid.court.application;

import com.playgrid.booking.application.BookingService;
import com.playgrid.court.api.CourtController.*;
import com.playgrid.discovery.application.PreferenceService;
import com.playgrid.discovery.domain.Preferences.*;
import com.playgrid.identity.persistence.UserBlockRepository;
import com.playgrid.notification.application.NotificationService;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.*;
import com.playgrid.sport.persistence.*;
import com.playgrid.venue.persistence.VenueRepository;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourtService {
    private final JdbcTemplate db;
    private final PreferenceService prefs;
    private final DistrictRepository districts;
    private final SportFormatRepository formats;
    private final BookingService bookings;
    private final VenueRepository venues;
    private final UserBlockRepository blocks;
    private final NotificationService notices;
    private final Clock clock;

    public CourtService(JdbcTemplate db, PreferenceService prefs, DistrictRepository districts,
                        SportFormatRepository formats, BookingService bookings, VenueRepository venues,
                        UserBlockRepository blocks, NotificationService notices, Clock clock) {
        this.db=db;
        this.prefs=prefs;
        this.districts=districts;
        this.formats=formats;
        this.bookings=bookings;
        this.venues=venues;
        this.blocks=blocks;
        this.notices=notices;
        this.clock=clock;
    }

    public record Candidate(UUID userId,String name,double distanceKm,Experience experience,
                            Intent intent, Mode mode, List<Integer> days,LocalTime start,LocalTime end) {}

    private boolean accepts(Opponent filter,String gender) {
        return filter==null || filter==Opponent.ANY || filter.name().equals(gender);
    }

    public List<Candidate> players(UUID me,String sport) {
        if (!Set.of("BADMINTON","TENNIS").contains(sport)) return List.of();
        var profile=prefs.get(me);
        var pref=profile.sports().stream().filter(s -> s.code().equals(sport)).findFirst().orElse(null);
        if (pref==null || !profile.completed()) return List.of();
        var origin=districts.findById(profile.districtId()).orElseThrow();
        var candidates=db.query("""
                SELECT u.id,u.display_name,d.center_lat,d.center_lon,p.gender,p.radius_km,s.settings
                  FROM sport_preferences s JOIN player_preferences p ON p.user_id=s.user_id
                  JOIN users u ON u.id=p.user_id JOIN districts d ON d.id=p.district_id
                 WHERE s.sport=? AND p.completed AND u.enabled AND u.id<>?
                   AND JSON_UNQUOTE(JSON_EXTRACT(s.settings, '$.discoverable')) = 'true'
                   AND NOT EXISTS(SELECT 1 FROM user_blocks WHERE (blocked_id=u.id AND blocker_id=?)
                     OR (blocked_id=? AND blocker_id=u.id))
                """,(r,i)->{
            Sport other=JsonUtils.fromJson(r.getString("settings"),Sport.class);
            double km=GeoUtils.haversineKm(origin.getCenterLat(),origin.getCenterLon(),r.getDouble("center_lat"),r.getDouble("center_lon"));
            if (km>Objects.requireNonNullElse(pref.radiusKm(),profile.radiusKm())
                    || km>Objects.requireNonNullElse(other.radiusKm(),r.getInt("radius_km"))
                    || !accepts(pref.opponentGender(),r.getString("gender"))
                    || !accepts(other.opponentGender(),profile.gender().name())
                    || (pref.mode()!=null && other.mode()!=null && pref.mode()!=other.mode())
                    || (pref.intent()!=null && other.intent()!=null && pref.intent()!=other.intent())
                    || (pref.days()!=null && other.days()!=null && !pref.days().isEmpty() && !other.days().isEmpty()
                        && Collections.disjoint(pref.days(),other.days()))
                    || (pref.start()!=null && other.start()!=null && (!pref.start().isBefore(other.end())
                        || !other.start().isBefore(pref.end())))) return null;
            return new Candidate(SqlUuid.get(r, "id"),r.getString("display_name"),km,other.experience(),
                    other.intent(),other.mode(),other.days(),other.start(),other.end());
        },sport,me,me,me);
        return candidates.stream().filter(Objects::nonNull).sorted(Comparator.comparingDouble(Candidate::distanceKm)).limit(50).toList();
    }

    public record Game(UUID id,String host,String format,String sport,String place,Instant startAt,Instant endAt,
                       long totalPaise,long sharePaise,int seats,int joined,String status,boolean booked,
                       boolean mine,boolean hosting,boolean attended,boolean submitted,String score,String side,boolean direct) {}

    public List<Game> list(UUID me) {
        return db.query("""
                SELECT g.*,u.display_name, sf.name,sf.team_size,s.code,c.seat,c.attended,c.home_score,c.away_score,
                    (SELECT count(*) FROM court_players x WHERE x.game_id=g.id) AS joined
                FROM court_games g JOIN users u ON u.id=g.host_id JOIN sport_formats sf ON sf.id=g.format_id
                JOIN sports s ON s.id=sf.sport_id LEFT JOIN court_players c ON c.game_id=g.id AND c.user_id=?
                WHERE c.seat IS NOT NULL OR (g.status='OPEN' AND g.start_at>? AND (g.invited_id IS NULL OR g.invited_id=?)
                  AND NOT EXISTS(SELECT 1 FROM user_blocks WHERE (blocked_id=u.id AND blocker_id=?) OR (blocked_id=? AND blocker_id=u.id)))
                ORDER BY g.created_at DESC LIMIT 100
                """,(r,i)->{
            int seat=r.getInt("seat"),joined=r.getInt("joined"),count=r.getInt("team_size")*2;
            boolean mine=r.getObject("seat")!=null;
            String status=r.getString("status");
            String score=status.equals("VERIFIED")?r.getInt("home_score")+" – "+r.getInt("away_score"):"";
            int position=mine?seat:nextSeat(joined,r.getBoolean("partner"));
            return new Game(SqlUuid.get(r, "id"),r.getString("display_name"),r.getString("name"),r.getString("code"),
                    r.getString("place"),r.getTimestamp("start_at").toInstant(),r.getTimestamp("end_at").toInstant(),
                    r.getLong("total_paise"), MoneyUtils.splitEqualPaise(r.getLong("total_paise"),count).get(position),
                    count,joined,status,r.getObject("booking_id")!=null,mine,me.equals(SqlUuid.get(r, "host_id")),
                    r.getBoolean("attended"),r.getObject("home_score")!=null,score,position%2==0?"Home":"Away",r.getObject("invited_id")!=null);
        },me,java.sql.Timestamp.from(clock.instant()),me,me,me);
    }

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public UUID create(UUID me, Invitation req) {
        var profile=prefs.get(me);
        UUID district=profile.districtId();
        var format=formats.findById(req.formatId()).orElseThrow(()->ApiException.badRequest("FORMAT","Select a court format."));
        String sport=format.getCode().split("_")[0];
        require(Set.of("BADMINTON","TENNIS").contains(sport) && !format.isTeamBased(),"Choose tennis or badminton.");
        require(!req.partner() || format.getTeamSize()==2,"Partners require doubles.");
        if (req.invitedId()!=null) {
            require(players(me,sport).stream().anyMatch(c->c.userId().equals(req.invitedId()) &&
                    (c.mode()==null || format.getCode().endsWith(c.mode().name()))),"Player is unavailable for this format.");
        }
        Instant start=req.startAt(),end=req.endAt();
        long total=req.totalPaise();
        String place=req.place();
        if (req.bookingId()!=null) {
            var booking=bookings.requireBooking(req.bookingId());
            require(me.equals(booking.getBookedByUserId()) && booking.getBookingStatus().equals("CONFIRMED")
                    && Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM resource_sport_formats WHERE resource_id=? AND sport_format_id=?)",
                    Boolean.class,booking.getResourceId(),format.getId())),"Choose your confirmed court booking for this format.");
            start=booking.getStartAt();
            end=booking.getEndAt();
            total=booking.getQuotedTotalPaise();
            var venue=venues.findById(booking.getVenueId()).orElseThrow();
            district=venue.getDistrictId();
            place=venue.getName();
        }
        require(start!=null && start.isAfter(clock.instant()) && end!=null && end.isAfter(start)
                && place!=null && !place.isBlank(),"Enter a public court and future time window.");
        UUID id=UUID.randomUUID();
        db.update("""
                INSERT INTO court_games(id,host_id,invited_id,format_id,district_id,booking_id,place,start_at,end_at,total_paise,partner)
                VALUES(?,?,?,?,?,?,?,?,?,?,?)
                """,id,me,req.invitedId(),req.formatId(),district,req.bookingId(),place,
                java.sql.Timestamp.from(start),java.sql.Timestamp.from(end),total,req.partner());
        add(id,me,0,total,format.getTeamSize()*2);
        if (req.invitedId()!=null) notify(req.invitedId(),id,"Court invitation",format.getName()+" · Review the time, court and share before joining.");
        return id;
    }

    private void add(UUID id,UUID user,int seat,long total,int count) {
        // Share the player lock with team selection. Under READ COMMITTED the second writer sees the first.
        db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE",user);
        require(db.queryForObject("""
                SELECT NOT EXISTS (
                    SELECT 1 FROM court_players cp JOIN court_games other ON cp.game_id=other.id
                    JOIN court_games g ON g.id=? WHERE cp.user_id=? AND other.status<>'CANCELLED'
                      AND other.start_at<g.end_at AND other.end_at>g.start_at)
                AND NOT EXISTS (
                    SELECT 1 FROM fixture_lineups l JOIN fixtures f ON f.id=l.fixture_id
                    JOIN court_games g ON g.id=? WHERE l.user_id=? AND l.participation<>'UNAVAILABLE'
                      AND f.status NOT IN ('CANCELLED','EXPIRED','ABANDONED')
                      AND f.start_at<g.end_at AND f.end_at>g.start_at)
                """,Boolean.class,id,user,id,user),"You already have a game at this time.");
        db.update("INSERT INTO court_players(game_id,user_id,seat,share_paise) VALUES(?,?,?,?)",
                id,user,seat,MoneyUtils.splitEqualPaise(total,count).get(seat));
    }

    private void notify(UUID user, UUID game,String title,String text) {
        notices.createAndDispatch(user,"MATCH","INFO",title,text,"/courts",null,"COURT_GAME",game,false,clock.instant(),null);
    }

    private static void require(boolean valid,String detail) {
        if (!valid) throw ApiException.conflict("COURT_TERMS",detail);
    }

    private int nextSeat(int joined,boolean partner) {
        if (partner && joined==1) return 2;
        if (partner && joined==2) return 1;
        return joined;
    }

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String,String> act(UUID me,UUID id,String action,Score score,Integer expectedJoined) {
        var rows=db.queryForList("""
                SELECT g.*,sf.team_size,b.booking_status FROM court_games g JOIN sport_formats sf ON g.format_id=sf.id
                LEFT JOIN bookings b ON b.id=g.booking_id WHERE g.id=? FOR UPDATE OF g
                """,id);
        if (rows.isEmpty()) throw ApiException.notFound("COURT_GAME","Game unavailable.");
        var game=rows.get(0);
        UUID host=com.playgrid.shared.db.SqlUuid.from(game.get("host_id")),invite=com.playgrid.shared.db.SqlUuid.from(game.get("invited_id"));
        var players=db.queryForList("SELECT user_id FROM court_players WHERE game_id=?",UUID.class,id);
        String status=(String)game.get("status");
        int seats=((Number)game.get("team_size")).intValue()*2;
        Instant start=toInstant(game.get("start_at"));
        boolean member=players.contains(me);
        if (!member && (!"OPEN".equals(status) || invite!=null && !me.equals(invite)
                || players.stream().anyMatch(p->blocks.existsBlockBetween(p,me)))) {
            throw ApiException.forbidden("COURT_ACCESS","You cannot respond to this invitation.");
        }
        if (!action.equals("cancel") && game.get("booking_id")!=null) {
            require("CONFIRMED".equals(game.get("booking_status")) || "COMPLETED".equals(game.get("booking_status")),"Court booking is no longer confirmed.");
        }
        switch(action) {
            case "join" -> {
                require(!member && start.isAfter(clock.instant()) && players.size()<seats,"Invitation unavailable.");
                require(Objects.equals(expectedJoined,players.size()),"Players have changed. Refresh and review your side and share.");
                int seat=nextSeat(players.size(),Boolean.TRUE.equals(game.get("partner")));
                add(id,me,seat,((Number)game.get("total_paise")).longValue(),seats);
                if (players.size()+1==seats) status="AGREED";
                if (invite!=null) db.update("UPDATE court_games SET invited_id=NULL WHERE id=?",id);
                notify(host,id,"Court terms accepted","A player joined your game.");
            }
            case "decline","cancel" -> {
                require((action.equals("decline")?me.equals(invite):me.equals(host))
                        && status.equals("OPEN"),"Only an outstanding invitation can be closed.");
                status="CANCELLED";
            }
            case "attend" -> {
                require(member && status.equals("AGREED") && !start.isAfter(clock.instant()),"Confirm attendance once an agreed game starts.");
                db.update("UPDATE court_players SET attended=true WHERE game_id=? AND user_id=?",id,me);
            }
            case "scores" -> {
                require(member && (status.equals("AGREED") || status.equals("DISPUTED")) && !score.home().equals(score.away())
                        && Integer.valueOf(1).equals(db.queryForObject("SELECT COALESCE(MIN(attended), 0) FROM court_players WHERE game_id=?",Integer.class,id)),
                        "All players must confirm attendance and the score must have a winner.");
                db.update("UPDATE court_players SET home_score=?,away_score=? WHERE game_id=? AND user_id=?",score.home(),score.away(),id,me);
                if (db.queryForObject("SELECT count(home_score) FROM court_players WHERE game_id=?",Integer.class,id)==seats) {
                    status=db.queryForObject("SELECT COUNT(DISTINCT home_score, away_score) FROM court_players WHERE game_id=?",Integer.class,id)==1
                            ? "VERIFIED":"DISPUTED";
                }
            }
            default -> throw ApiException.badRequest("ACTION","Unknown game action.");
        }
        db.update("UPDATE court_games SET status=? WHERE id=?",status,id);
        return Map.of("status",status);
    }

    private static Instant toInstant(Object v) {
        if (v instanceof java.sql.Timestamp ts) return ts.toInstant();
        if (v instanceof LocalDateTime ldt) return ldt.toInstant(ZoneOffset.UTC);
        throw new IllegalStateException("Unexpected timestamp value: " + v);
    }

    public List<Map<String,Object>> record(UUID user) {
        return db.queryForList("""
                SELECT s.name, count(*) appearances, sum(won) wins, round(avg(won)*100,1) AS win_rate
                FROM (SELECT game_id, CASE WHEN ((seat%2=0)=(home_score>away_score)) THEN 1 ELSE 0 END won
                      FROM court_players WHERE user_id=?) x
                JOIN court_games g ON g.id=x.game_id JOIN sport_formats f ON f.id=g.format_id
                JOIN sports s ON s.id=f.sport_id WHERE g.status='VERIFIED' GROUP BY s.name
                """,user);
    }
}