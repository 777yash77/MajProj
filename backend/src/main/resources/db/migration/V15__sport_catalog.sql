-- Provision the catalog independently of synthetic demo accounts. Existing IDs stay in place.
INSERT IGNORE INTO sports(code,name) VALUES ('FOOTBALL','Football'),('CRICKET','Cricket'),
    ('VOLLEYBALL','Volleyball'),('BASKETBALL','Basketball'),('BADMINTON','Badminton');
INSERT IGNORE INTO sport_formats(sport_id,code,name,team_based,team_size,min_players_per_side,lineup_limit,
    expected_duration_min,score_type,draws_allowed,supports_goalkeeper,ranked_eligible,pilot_operational)
SELECT id,CASE code WHEN 'FOOTBALL' THEN 'FOOTBALL_5V5' WHEN 'CRICKET' THEN 'CRICKET_BOX'
    WHEN 'BASKETBALL' THEN 'BASKETBALL_5V5' ELSE 'VOLLEYBALL_6V6' END,
    name,TRUE,5,2,30,60,CASE code WHEN 'FOOTBALL' THEN 'GOALS' WHEN 'CRICKET' THEN 'RUNS_WICKETS'
    WHEN 'BASKETBALL' THEN 'POINTS' ELSE 'SETS_POINTS' END,
    code IN ('FOOTBALL','CRICKET'),code='FOOTBALL',code='FOOTBALL',TRUE
FROM sports WHERE code IN ('FOOTBALL','CRICKET','VOLLEYBALL','BASKETBALL');
INSERT IGNORE INTO sport_formats(sport_id,code,name,team_based,team_size,min_players_per_side,lineup_limit,
    expected_duration_min,score_type,draws_allowed,ranked_eligible,pilot_operational)
SELECT s.id,CONCAT('BADMINTON_',UPPER(f.kind)),CONCAT('Badminton ',f.kind),FALSE,f.n,f.n,f.n,45,
    'SETS_POINTS',FALSE,TRUE,TRUE
FROM sports s CROSS JOIN (SELECT 'Singles' kind,1 n UNION ALL SELECT 'Doubles',2) f WHERE s.code='BADMINTON';
INSERT IGNORE INTO subscription_plans(code,name,monthly_price_paise,roster_capacity,is_club_plan) VALUES
    ('FREE','Free Team',0,11,FALSE),('PRO','Pro Team',49900,16,FALSE),
    ('ELITE','Elite Team',149900,25,FALSE),('CLUB','Club Organisation',299900,120,TRUE);
