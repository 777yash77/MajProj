package com.playgrid.discovery.api;

import com.playgrid.discovery.application.PreferenceService;
import com.playgrid.discovery.domain.Preferences.Sport;
import com.playgrid.shared.db.SqlUuid;
import com.playgrid.shared.security.CurrentUser;
import com.playgrid.shared.util.GeoUtils;
import com.playgrid.sport.persistence.DistrictRepository;
import com.playgrid.subscription.application.SubscriptionService;
import com.playgrid.team.application.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/discovery/teams")
public class TeamSearchController {
    private final JdbcTemplate db;
    private final TeamService teams;
    private final SubscriptionService plans;
    private final DistrictRepository districts;
    private final PreferenceService prefs;

    public TeamSearchController(JdbcTemplate db, TeamService teams, SubscriptionService plans,
                                DistrictRepository districts, PreferenceService prefs) {
        this.db=db;
        this.teams=teams;
        this.plans=plans;
        this.districts=districts;
        this.prefs=prefs;
    }

    public record Recruitment(@Size(max=30) String experience, @Size(max=30) String intent,
                              @Size(max=120) String positions, @Size(max=120) String schedule) {}

    @PutMapping("/{id}")
    @Transactional
    public Recruitment edit(@PathVariable UUID id, @Valid @RequestBody Recruitment r) {
        teams.requireOfficialRepresentative(teams.requireTeam(id), CurrentUser.require().userId());
        db.update("""
                INSERT INTO team_recruitment(team_id,experience,intent,positions,schedule) VALUES (?,?,?,?,?) AS new_row
                ON DUPLICATE KEY UPDATE
                experience=new_row.experience,intent=new_row.intent,positions=new_row.positions,schedule=new_row.schedule
                """,id,r.experience(),r.intent(),r.positions(),r.schedule());
        return r;
    }

    public record Pick(UUID id, String name, String publicTeamId, String sport, String location, String captain,
                       int capacity, int eloRating, String tier, boolean recruitmentOpen, Double reliability,
                       Double sportsmanship, double distanceKm, Recruitment recruiting, int fit, String reason) {}

    @GetMapping
    public List<Pick> search(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String sport,
                             @RequestParam(required=false) UUID districtId, @RequestParam(required=false) Integer radius,
                             @RequestParam(defaultValue="0") int minRating, @RequestParam(defaultValue="") String tier,
                             @RequestParam(defaultValue="false") boolean open, @RequestParam(defaultValue="0") int reliability,
                             @RequestParam(defaultValue="0") int sportsmanship, @RequestParam(defaultValue="") String experience,
                             @RequestParam(defaultValue="") String position, @RequestParam(defaultValue="") String intent,
                             @RequestParam(defaultValue="") String schedule, @RequestParam(defaultValue="0") int page) {
        UUID me=CurrentUser.require().userId();
        var p=prefs.get(me);
        var district=districts.findById(districtId!=null?districtId:p.districtId()).orElseThrow();
        var picks=db.query("""
                SELECT t.*,d.name location,d.center_lat,d.center_lon,u.display_name,s.code sport,
                  tr.experience,tr.intent,tr.positions,tr.schedule,
                  (SELECT tier FROM district_standings ds WHERE ds.team_id=t.id LIMIT 1) tier,
                  (SELECT avg(reliability_score) FROM reputation_reviews WHERE target_team_id=t.id) rel,
                  (SELECT avg(sportsmanship_score) FROM reputation_reviews WHERE target_team_id=t.id) fair
                FROM teams t JOIN users u ON t.captain_user_id=u.id JOIN districts d ON d.id=t.district_id
                  JOIN sport_formats sf ON t.sport_format_id=sf.id JOIN sports s ON sf.sport_id=s.id
                  LEFT JOIN team_recruitment tr ON tr.team_id=t.id
                WHERE t.status='ACTIVE' AND (s.code=? OR ?='') AND (NOT ? OR t.recruitment_open)
                  AND t.elo_rating>=? AND LOWER(CONCAT(t.name,' ',t.public_team_id,' ',d.name)) LIKE LOWER(?)
                  AND NOT EXISTS(SELECT 1 FROM user_blocks WHERE (blocker_id=? AND blocked_id=u.id)
                  OR (blocked_id=? AND blocker_id=u.id))
                """,(r,i)->{
            double km=GeoUtils.haversineKm(district.getCenterLat(),district.getCenterLon(),r.getDouble("center_lat"),r.getDouble("center_lon"));
            String code=r.getString("sport");
            Sport pref=p.sports().stream().filter(x->x.code().equals(code)).findFirst().orElse(null);
            Recruitment ad=new Recruitment(r.getString("experience"),r.getString("intent"),r.getString("positions"),r.getString("schedule"));
            if (km>(radius!=null?radius:pref!=null && pref.radiusKm()!=null?pref.radiusKm():p.radiusKm()) || !matches(tier,r.getString("tier"))
                    || !matches(experience,ad.experience()) || !matches(intent,ad.intent()) || !matches(position,ad.positions())
                    || !matches(schedule,ad.schedule()) || r.getDouble("rel")<reliability || r.getDouble("fair")<sportsmanship) return null;
            UUID club=SqlUuid.get(r, "club_id"),id=SqlUuid.get(r, "id");
            int cap=plans.getEffectivePlan(club==null?"TEAM":"CLUB",club==null?id:club).getRosterCapacity();
            boolean recruiting=r.getBoolean("recruitment_open");
            int fit=(recruiting?3:0)+(pref==null?0:3);
            List<String> why=new ArrayList<>();
            why.add(km+" km between district centres");
            if (recruiting) why.add("recruiting "+Objects.toString(ad.positions(),""));
            if (ad.schedule()!=null && !ad.schedule().isBlank()) why.add(ad.schedule());
            if (pref!=null) {
                if (pref.experience()!=null && pref.experience().name().equals(ad.experience())) {fit+=2;why.add("similar experience");}
                if (pref.intent()!=null && pref.intent().name().equals(ad.intent())) {fit+=2;why.add("same play style");}
                if (pref.position()!=null && !pref.position().isBlank() && matches(pref.position(),ad.positions())) fit+=3;
            }
            return new Pick(id,r.getString("name"),r.getString("public_team_id"),code,r.getString("location"),
                    r.getString("display_name"),cap,r.getInt("elo_rating"),r.getString("tier"),recruiting,
                    r.getObject("rel")==null?null:r.getDouble("rel"),r.getObject("fair")==null?null:r.getDouble("fair"),
                    km,ad,fit,String.join(" · ",why));
        },sport,sport,open,minRating,"%"+q.trim()+"%",me,me);
        return picks.stream().filter(Objects::nonNull).sorted(Comparator.comparingInt(Pick::fit).reversed()
                .thenComparingDouble(Pick::distanceKm).thenComparing(Pick::id)).skip(Math.max(0,page)*20L).limit(20).toList();
    }

    private static boolean matches(String filter, String value) {
        return filter.isBlank() || Objects.toString(value,"").toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT));
    }
}