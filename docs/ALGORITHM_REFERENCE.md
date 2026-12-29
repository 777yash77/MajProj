# PlayGrid Algorithm Reference

Every formula below is copied directly from verified production source files.

## 1. Opponent Matchmaking (`MatchmakingEngine.java`)
Candidates failing same `sportFormatId`, `suspended == false`, `memberCount >= minRequired`, `distanceKm <= maxRadiusKm`, or window overlap are excluded. Remaining candidates are scored:
```text
ratingSimilarity  = max(0, 100 * (1 - |hostElo - candidateElo| / gap))    // default gap = 400
distanceScore     = max(0, 100 * (1 - distanceKm / maxRadiusKm))
timeCompatibility = window overlap ratio (0..100)
newOpponentScore  = hasRecentMatch ? 25 : 100
totalScore        = 0.50 * ratingSimilarity + 0.20 * distanceScore
                  + 0.20 * timeCompatibility + 0.10 * newOpponentScore
```
Tie-break sort: `totalScore DESC`, `ratingDiff ASC`, `distanceKm ASC`, `teamId ASC`.
Verified benchmark (`seed=20261229`, `40` teams): `naiveAvgEloDiff = 178.15 -> scoredAvgEloDiff = 14.30`, `naiveAvgDistKm = 20.04 -> scoredAvgDistKm = 9.43`.

## 2. Balanced Side Partitioning (`MatchmakingEngine.balanceTwoSides`)
Partitions protected player parties into two equal sides (`targetPerSide`) while balancing total skill band: exact bounded backtracking for `<= 14` groups, deterministic greedy fallback for larger inputs.

## 3. Geographic Distance & Geofence Check (`GeoUtils.java` & `PreparationService.java`)
Haversine great-circle formula with `EARTH_RADIUS_KM = 6371.0088`:
```text
a = sin²(Δlat/2) + cos(lat1) * cos(lat2) * sin²(Δlon/2)
c = 2 * atan2(√a, √(1 - a))
metres = 6371008.8 * c
```
GPS check-in accepts when: `0 < accuracy <= min(50, radius / 2)`, `now - 45s <= observedAt <= now + 5s`, and `metres + accuracy <= radius`.

## 4. Competitive Elo & Leaderboard Score (`EloCalculator.java` & `RankingService.java`)
```text
expected(A, B)    = 1 / (1 + 10^((ratingB - ratingA) / 400))
delta(A)          = round(K * (actualA - expected(A, B)))                 // K = 24, seed = 1200
adjustedRecord    = decided == 0 ? 50 : 100 * (wins + 0.5 * draws) / decided
leaderboardScore  = clamp(0, 100, 0.60 * adjustedRecord + 0.20 * opponentStrengthPct
                                 + 0.10 * recentFiveScore + 0.10 * min(100, activityCoveragePct))
```
Tiers evaluated on **unrounded** `leaderboardScore`:
- **Bronze:** `[0, 40)` · **Silver:** `[40, 55)` · **Gold:** `[55, 70)` · **Platinum:** `[70, 85)` · **Diamond:** `[85, 100]`.
- Provisional: `< 5` verified assigned ranked games; championship eligibility threshold: `25`.

## 5. Social Feed Ranking (`FeedRanker.java`)
Reorders only a single `<= 20`-row keyset page so scores never break cursor pagination:
```text
baseScore = (selectedSport ? wInterest : 0) + (follows ? wFollow : 0)
          + (localDistrict ? wDistrict : sameState ? wState : 0)
          + (teamOrClubOrActivePost ? wActivity : 0)
          + (engagedSport ? wInteraction : 0)
          + max(0, 24 - max(0, ageHours))
penalized = baseScore - wRepeatAuthor * seenAuthorCount - wRepeatSport * seenSportCount
```
Default weights (`application` / `SocialController`): `12, 18, 8, 3, 4, 6, 24, 9` (`interest, following, district, state, activity, interaction, repeatedAuthor, repeatedSport`).

## 6. Profile Completion & XP Leveling (`RewardService.java`, `V20`)
- Weighted sum across 10 profile checks (`10+15+10+15+10+10+10+10+5+5 = 100%`). Individual sports satisfy the position step via `preferred_hand_foot`.
- XP level = `MAX(level)` from `xp_level_thresholds` where `min_xp <= xp_total`:
  `L1: 0, L2: 100, L3: 250, L4: 500, L5: 850, L6: 1300, L7: 1900, L8: 2650, L9: 3550, L10: 4600`.

## 7. VenueGuard Temporal Rules Engine
Evaluates detection events per camera/zone using configurable cooldown (`60s` default) and offline heartbeat threshold (`90s` default) with incident deduplication.
