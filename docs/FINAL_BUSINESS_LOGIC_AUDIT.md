# PlayGrid — Final Business Logic & State-Machine Audit

**Date:** 2026-12-29  
**Verified Against:** MySQL `9.7.1` (`playgrid` and `playgrid_test`, Flyway `V1`–`V17`), Spring Boot `3.5.16`.

## 1. Core Invariants Verified

| Invariant | Mechanism | Live `playgrid` Check | Test Evidence |
|---|---|---|---|
| Half-open booking intervals `[start, end)` | `resources ... FOR UPDATE` + locking overlap check + `trg_alloc_no_overlap_ins`/`upd` triggers | `0` overlapping allocations | `partialOverlapAndMidnightBookingRaceSafety` |
| Max `3` active permanent teams per player | `users ... FOR UPDATE` + locking `team_memberships` count (guests excluded) | `0` violations | `PlayGridIntegrationTest` |
| Team leadership (`1 Admin`, max `2 Co-admins`, max `2 Captains`) | `uq_admin_slot` (`2..3`), `uq_captain_slot` (`1..2`), `CHECK` constraints, `FOR UPDATE` | `0` violations | `cricketPreparationOfficialChatAndFeed` |
| Automatic squad group chat | Created inside `TeamService.createTeam(...)` + `V16` backfill | `0` teams missing chat | Live DB (`4/4` active teams) |
| Zero venue/team-share double-counting | `counts_as_venue_receipt=TRUE` (`₹1,600`) vs `FALSE` (`₹800`) | `0` negative obligations | `PlayGridIntegrationTest`, `concurrentPartialPaymentsAndOverpaymentRejection` |
| Exact integer-paise money | `BIGINT` paise + `MoneyUtils.splitEqualPaise` | `0` negative values | `CoreDomainAlgorithmsTest`, `ContractController` |
| No silent member ejection on downgrade | `SubscriptionService.changePlan` retains roster; `TeamService` blocks new adds | Consistent | `subscriptionDowngradePreservesRosterAndDisputeDedup` |
| Club distinct player cap | `COUNT(DISTINCT user_id)` across child teams | Consistent | `playGrid3ContractsProfilesClubsAndSports` |
| Explicit lineups & GPS attendance gate | Premature match start blocked until all agreed starters verified | Consistent | `cricketPreparationOfficialChatAndFeed` |
| Team-sport minimum side size (`>= 2`) | `MatchmakingController` blocks `RANKED` for `FREE_AGENT`/`GROUP` and `groupSize < 2` for `GROUP` | Consistent | `cricketPreparationOfficialChatAndFeed`, `v17-play.png` |
| Deterministic Elo replay (`1200`, `K=24`) | `RankingService.rebuildAllRankings` with monotonic `replay_version` (`MAX + 1`) | Consistent | `CoreDomainAlgorithmsTest`, `PlayGridIntegrationTest` |

## 2. Subscription Plan Naming Reconciliation
The certification prompt labels the middle tiers **Plus (`₹499 / 16`)** and **Pro (`₹1,499 / 25`)**, whereas the existing repo database & `AGENTS.md` define:
- `FREE`: `₹0` / `11` permanent team members
- `PRO`: `₹499` / `16` permanent team members
- `ELITE`: `₹1,499` / `25` permanent team members
- `CLUB`: `₹2,999` / `120` distinct active permanent players across child teams

Per strict compatibility rules, existing `subscription_plans.code` values were **not** renamed. Prices and capacities match exactly.

## 3. State-Machine Transition Matrices Verified

### Open Contracts (`open_contracts.status`)
- Allowed: `DRAFT → OPEN` (`publish`), `OPEN → NEGOTIATING` (counteroffer), `OPEN|NEGOTIATING → AWAITING_ACCEPTANCE` (`selectOpponent`), `AWAITING_ACCEPTANCE → AWAITING_ACCEPTANCE` (first acceptance), dual acceptance on current version → `CONFIRMED` (or `AWAITING_VENUE_CONFIRMATION`), `confirm-venue → CONFIRMED`, `revise` → increments `current_version` and resets to `AWAITING_ACCEPTANCE` (invalidates old version acceptances!), `cancel → CANCELLED`, independent fixture `COMPLETED` → `ACTIVE` / `COMPLETED`.
- Prohibited & rejected: `apply`/`accept` on `EXPIRED` (`expires_at <= now`), `accept` on stale version (`STALE_VERSION`), `selectOpponent` after opponent already chosen, `reportNoShow` when `no_show_policy_enabled = FALSE`, `revise`/`cancel` by outsider (`403`), mutating `COMPLETED`/`CANCELLED` `contract_fixtures` (`FIXTURE_TERMINAL`).

### Fixtures & Results (`fixtures.status`)
- Legacy QR path: `SCHEDULED → CHECK_IN_OPEN → RESULT_PENDING → DISPUTED|VERIFIED`.
- PlayGrid 2.0/3.0 prep path: `DRAFT → OPPONENT_CONFIRMED → LINEUPS_CONFIRMED → AWAITING_CHECK_IN → READY_TO_START → IN_PROGRESS → RESULT_PENDING → DISPUTED|VERIFIED`.
- Prohibited & rejected: submitting scores before start/check-in, submitting extra scores while `DISPUTED` (now leaves exactly `1` `OPEN` dispute row), moderator resolve on non-`DISPUTED`/non-`VERIFIED` fixtures, duplicate QR/GPS check-in, self-scoring both sides by same representative.

### Payment Obligations & Evidence
- `OPEN → CLAIMED → PARTIALLY_ACKNOWLEDGED → ACKNOWLEDGED | DISPUTED`.
- Concurrent partial claims now lock `payment_obligations FOR UPDATE` and atomically update `bookings` via SQL (eliminating optimistic-lock crash); claims exceeding `amount_paise - acknowledged_paise` are rejected (`AMOUNT_EXCEEDS_BALANCE`).

### Bookings (`bookings.booking_status`)
- `HOLD → AWAITING_CONFIRMATION → CONFIRMED | CANCELLED | EXPIRED`.
- Midnight-spanning `[23:30, 00:30)` and partially overlapping `[18:00, 19:00)` vs `[18:30, 19:30)` intervals verified race-safe (`1` win, `1` `409 SLOT_ALREADY_ALLOCATED`).

## 4. Ranking Algorithm Limitations Documented
- Friendlies, practice, and unverified/disputed games never affect Elo or district standings.
- `administrative_losses` are stored separately from played `losses` and never alter player stats.
- Repeated-opponent collusion dampening beyond natural Elo diminishing returns (winning against much lower Elo yields fewer points) is **not** separately capped in `RankingService` — document as a post-pilot enhancement.
