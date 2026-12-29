package com.playgrid.discovery.application;

import com.playgrid.discovery.domain.Preferences;
import com.playgrid.discovery.domain.Preferences.*;
import com.playgrid.shared.error.ApiException;
import com.playgrid.shared.util.JsonUtils;
import com.playgrid.sport.persistence.DistrictRepository;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreferenceService {
    private final JdbcTemplate db;
    private final Clock clock;
    private final DistrictRepository districts;

    public PreferenceService(JdbcTemplate db, Clock clock, DistrictRepository districts) {
        this.db = db;
        this.clock = clock;
        this.districts = districts;
    }

    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Preferences get(UUID user) {
        List<Sport> sports = db.query("SELECT settings FROM sport_preferences WHERE user_id=? ORDER BY sport",
                (r,i) -> JsonUtils.fromJson(r.getString(1), Sport.class), user);
        return db.queryForObject("""
                SELECT u.display_name, p.*, COALESCE(p.district_id, pp.district_id) AS district
                FROM users u LEFT JOIN player_profiles pp ON pp.user_id=u.id
                LEFT JOIN player_preferences p ON p.user_id=u.id WHERE u.id=?
                """, (r,i) -> {
            String name = r.getString("display_name");
            if (r.getString("first_name")==null) {
                return new Preferences(name.trim().split(" ")[0], name, Gender.PRIVATE, null,
                        com.playgrid.shared.db.SqlUuid.get(r, "district"), "", 25, 1, false, 0, sports);
            }
            java.sql.Date bd = r.getDate("birth_date");
            return new Preferences(r.getString("first_name"), name, Gender.valueOf(r.getString("gender")),
                    bd == null ? null : bd.toLocalDate(), com.playgrid.shared.db.SqlUuid.get(r, "district"),
                    r.getString("play_area"), r.getInt("radius_km"), r.getInt("step"),
                    r.getBoolean("completed"), r.getInt("revision"), sports);
        }, user);
    }

    @Transactional
    public Preferences save(UUID user, Preferences p) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Kolkata")));
        if (p.birthDate().isAfter(today.minusYears(18)) || p.birthDate().isBefore(today.minusYears(125))) {
            throw ApiException.badRequest("ADULT_REQUIRED", "Enter a valid date of birth. Players must be at least 18.");
        }
        if (!districts.existsById(p.districtId())) throw ApiException.badRequest("DISTRICT", "Select a district.");
        db.queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE",UUID.class,user);
        var old = get(user);
        if (old.revision()!=p.revision()) throw ApiException.conflict("STALE_SETTINGS","Preferences changed elsewhere. Reload to review.");
        if ((p.completed() || old.completed() || p.step()==3) && p.sports().isEmpty()) {
            throw ApiException.badRequest("SPORT_REQUIRED", "Select a sport to continue.");
        }
        Set<String> selected = new HashSet<>();
        for (Sport s : p.sports()) {
            boolean court = Set.of("TENNIS","BADMINTON").contains(s.code());
            if (!selected.add(s.code()) || (!court && !Set.of("FOOTBALL","CRICKET","VOLLEYBALL","BASKETBALL").contains(s.code()))
                    || !Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM sports WHERE code=? AND active=TRUE)", Boolean.class, s.code()))) {
                throw ApiException.badRequest("SPORT", "Select each available sport only once.");
            }
            if (s.goal()!=null && court != EnumSet.of(Goal.OPPONENT, Goal.PARTNER, Goal.COURT, Goal.FRIENDS).contains(s.goal())) {
                throw ApiException.badRequest("SPORT_GOAL", "Choose a goal for this sport.");
            }
            if ((s.start()==null)!=(s.end()==null) || (s.start()!=null && !s.start().isBefore(s.end()))) {
                throw ApiException.badRequest("TIME_RANGE", "Choose both times with the end after the start.");
            }
        }
        db.update("""
                INSERT INTO player_preferences(user_id,first_name,gender,birth_date,district_id,play_area,radius_km,step,completed)
                VALUES(?,?,?,?,?,?,?,?,?) AS new_row
                ON DUPLICATE KEY UPDATE
                  first_name=new_row.first_name,
                  gender=new_row.gender,
                  birth_date=new_row.birth_date,
                  district_id=new_row.district_id,
                  play_area=new_row.play_area,
                  radius_km=new_row.radius_km,
                  step=new_row.step,
                  completed=new_row.completed,
                  revision=player_preferences.revision+1
                """,user,p.firstName().trim(),p.gender().name(),java.sql.Date.valueOf(p.birthDate()),p.districtId(),
                Objects.toString(p.playArea(),""),p.radiusKm(),p.step(),p.completed() || old.completed());
        db.update("UPDATE users SET display_name=?, updated_at=NOW(6), version=version+1 WHERE id=?",p.displayName().trim(),user);
        db.update("DELETE FROM sport_preferences WHERE user_id=?",user);
        for (Sport sport:p.sports()) {
            db.update("INSERT INTO sport_preferences(user_id,sport,settings) VALUES(?,?,CAST(? AS JSON))", user, sport.code(), JsonUtils.toJson(sport));
        }
        return get(user);
    }
}