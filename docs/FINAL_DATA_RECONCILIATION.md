# PlayGrid — Final Data Reconciliation Report

**Date:** 2026-12-29  
**Databases Verified:** `playgrid_sim_r2` (`1,162`–`1,203` users, `104`–`122` teams, `1,557`–`1,560` bookings, `4,500` posts, `9,059` reactions, `2,500` comments, `10,000` messages, `3,103`–`3,151` notifications, `130`–`148` fixtures). Live `playgrid` remained untouched.

## 1. Independent Reconciliation Queries & Results

| Derived Check | Authoritative Rule | Result (`playgrid_sim_r2`) | Status |
|---|---|---:|---|
| `overlapping_active_allocs` | Half-open `[start_at, end_at)` across active allocations | **`0` violations** | **PASS** |
| `over_3_perm_teams` | Active permanent memberships per player `<= 3` | **`0` violations** | **PASS** |
| `dup_active_memberships` | One active membership per `(team_id, user_id)` | **`0` violations** | **PASS** |
| `over_2_coadmins` | Active `CO_ADMIN` rows per team `<= 2` | **`0` violations** | **PASS** |
| `over_2_captains` | Active `CAPTAIN` rows per team `<= 2` | **`0` violations** | **PASS** |
| `teams_missing_squad_chat` | Every active team owns a `TEAM_GROUP` conversation | **`0` violations** | **PASS** |
| `negative_payment_balances` | `amount_paise >= 0`, `claimed_paise >= 0`, `0 <= acknowledged_paise <= amount_paise` | **`0` violations** | **PASS** |
| `booking_total_mismatch_vs_venue_ob` | `bookings.quoted_total_paise == payment_obligations.amount_paise` (`counts_as_venue_receipt=TRUE`) | **`0` violations** | **PASS** |
| `team_stats_mismatch` | `played == wins+draws+losses` and `played == friendly+ranked` | **`0` violations** | **PASS** |
| `dup_open_result_disputes` | At most `1` `OPEN` dispute per fixture | **`0` violations** | **PASS** |
| `team_elo_vs_sum_events` | `teams.elo_rating == 1200 + SUM(rating_delta)` for latest `replay_version` | **`0` violations** | **PASS** |
| `club_over_120_distinct` | Distinct active permanent players per club `<= 120` | **`0` violations** | **PASS** |
| `orphan_payment_obligations` | Every obligation references an existing booking | **`0` violations** | **PASS** |
| `orphan_fixture_lineups` | Every lineup references an existing fixture | **`0` violations** | **PASS** |
| `orphan_chat_messages` | Every message references an existing conversation | **`0` violations** | **PASS** |
| `over_cap_independent_teams` | Teams exceeding plan capacity | **`2`** *(expected!)* | **EXPECTED** — the two `Scenario 10` downgraded `PRO → FREE` teams (`12` members preserved without silent ejection) |

## 2. Backup & Restore Reconciliation (`mysqldump` → `playgrid_restore_test`)
- Tool: `mysqldump.exe --single-transaction --routines --triggers --set-gtid-purged=OFF`
- Dump size: **`9,363,543` bytes (`8.93 MB`)**
- Total backup + drop/create + full restore elapsed: **`15.96 s`**
- Restored counts matched source identically: `users=1162`, `bookings=1557`, `posts=4500`, `msgs=10000`, **`triggers=3`** (`trg_alloc_no_overlap_ins`/`upd` + constraint trigger intact).
- Temporary `playgrid_restore_test` and `playgrid_sim` databases dropped cleanly afterward.

## 3. Repeatable Audit Note
All SQL checks above are read-only and safe to run on a scheduled nightly cron against staging/pilot replicas. Run `RankingService.rebuildAllRankings(nextReplayVersion)` only via `PLATFORM_ADMIN` maintenance action if manual dispute correction is ever required.
