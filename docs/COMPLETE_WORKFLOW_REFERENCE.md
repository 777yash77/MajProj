# PlayGrid Complete Workflow Reference

Cross-module multi-user flows showing both **user-visible steps** and **backend/database state changes**.

## 1. New Player Without a Team
1. Registers (`POST /auth/register`) → `users`, `user_roles (PLAYER)`, `player_profiles` created; JWT + refresh cookie issued.
2. Completes onboarding (`/onboarding`) → `player_preferences` & `sport_preferences`.
3. Updates profile, photo, cover, and privacy review (`/profile` / `/rewards`) → `RewardService.evaluateProfileCompletion(userId, true)` awards up to `200` PlayGrid Coins + `100` XP (Level 2) once per milestone (`user_reward_claims`).
4. Discovers recruiting teams (`/teams`) and applies → `team_invitations`.
5. Team Admin/Captain accepts → checks `3`-permanent-team limit and plan roster cap inside `@Transactional`, inserts `team_memberships`, grants `FIRST_TEAM` (`+20c / +30 XP`), joins squad chat automatically.

## 2. Cricket Captain Organizing an `8v8` Match (16-Member Team)
1. Publishes `OPEN` contract (`SINGLE_MATCH`, `Cricket`, `8` starters/side, `₹1,600` budget, `50/50` split).
2. Rival team applies; organizer selects opponent (`POST /contracts/{id}/select`).
3. Rival requests a revised time → `POST /contracts/{id}/revise` creates `version 2` and invalidates any acceptance of `version 1`.
4. Both captains explicitly accept `version 2`.
5. Confirmed venue booking linked (`10`-min hold → owner confirms, half-open MySQL trigger guards slot).
6. Direct UPI obligation (`₹1,600` venue / `₹800` opponent share) tracked independently on `/bookings`.
7. Both captains select `8` starters from their larger permanent rosters (`PUT /preparation/{id}/lineup`).
8. Within `[-30 min, +15 min]` of kickoff, starters complete GPS check-in (`distance + accuracy <= radius`). Only `7/8` on one side → match remains `AWAITING_CHECK_IN`. Once `8/8` verify on both sides → `READY_TO_START`.
9. Captain starts match (`IN_PROGRESS`); both captains submit scores independently; matching scores verify (`VERIFIED`), update `verified_player_stats`, award verified-match coins (`FIRST_VERIFIED_MATCH`), and replay Elo for ranked assigned fixtures.

## 3. Venue-First vs. Opponent-First
- **Venue-first:** Book & confirm slot first → attach booking to `VENUE_FIRST` contract/challenge → if no opponent accepts or opponent withdraws, the **venue booking remains intact** (team can practice or find a replacement).
- **Opponent-first:** Agree terms with rival first (`OPPONENT_FIRST`) → search available venues → link confirmed booking → proceed to lineup & GPS check-in.

## 4. Multi-Match Five-Fixture Contract
- Creates `5` independent `contract_fixtures` rows (`SCHEDULED`).
- Rescheduling, cancelling, or disputing Fixture #3 does not corrupt Fixtures #1, #2, #4, or #5.
- Evidence-backed no-show records require authorized review (`POST /contracts/{id}/no-show/{nsId}/resolve`); series agreements support `2` verified unreversed strikes → `1` administrative loss, stored distinctly from played losses.

## 5. Individual-Sport Match (Badminton / Tennis / Table Tennis)
- Player discovers compatible partners via `GET /courts/players?sport=BADMINTON`.
- Creates Singles (`1v1`) or Doubles (`2v2`) game without any permanent team (`POST /courts`), opponent joins, attendance & scores record verified court statistics.

## 6. Club Administration
- Club admin creates club (`POST /clubs`), attaches teams across sports, publishes club announcements (`POST /clubs/{id}/announcements`).
- `CLUB` subscription counts **unique** active permanent users across all child teams (max `120`).

## 7. Unexpected Failure & Recovery
- **Opponent withdraws pre-match:** Contract/fixture transitions cleanly; confirmed booking stays active for replacement discovery.
- **Discrepant scores:** Match moves to `DISPUTED`, halting Elo updates until moderator invokes `POST /fixtures/{id}/resolve` (replaying Elo deterministically).
- **GPS inaccuracy indoors:** Independent venue staff uses `POST /preparation/{id}/assist` with audit reason.
