# PlayGrid Beta Community Seed Report

**Date:** 2026-12-29  
**Batch ID:** `beta-tn-v1` · **Random Seed:** `20261229` · **Profile Restriction:** `@Profile("!prod")`  
**Database:** Live `playgrid` (`MySQL 9.7.1`, Flyway `V21`)

## 1. Implementation Approach
- **Incremental Flyway migration:** [V21__beta_community_metadata.sql](../backend/src/main/resources/db/migration/V21__beta_community_metadata.sql) adds the missing `ERODE` district, backend-controlled metadata (`is_beta_bot`, `seed_batch_id`, `account_origin`, `is_synthetic`), `beta_seed_batches`, and `beta_seed_registry` for idempotency and safe targeted cleanup. Existing `V1–V20` checksums are untouched.
- **Pure-JDK Local Asset Generation:** [BetaAvatarGenerator.java](../backend/src/main/java/com/playgrid/beta/BetaAvatarGenerator.java) generates **`100` unique compressed JPEG avatars (`160×160`)**, **`75` unique sports-themed JPEG covers (`640×240`)**, and team/club crests stored natively in `MEDIUMBLOB` columns and served via existing `/api/v1/players/{id}/photo` and `/cover` endpoints (zero external dependencies, zero scraped photos, zero broken links, works identically on web and Flutter).
- **Deterministic Catalog:** [BetaCommunityData.java](../backend/src/main/java/com/playgrid/beta/BetaCommunityData.java) holds realistic fictional Tamil Nadu names, varied natural bios, authentic team/club/venue names, English + Tamil-English posts, contextual comments/replies, and chat lines. All emails use reserved `@example.com` addresses.
- **Service, Cleanup & Optional Simulator:**
  - [BetaCommunitySeederService.java](../backend/src/main/java/com/playgrid/beta/BetaCommunitySeederService.java) (`seed`, `status`, `cleanup`)
  - [BetaActivitySimulator.java](../backend/src/main/java/com/playgrid/beta/BetaActivitySimulator.java) (disabled by default, strictly bot-only, no external messages, no Elo changes, immediate stop)
  - [BetaCommunityController.java](../backend/src/main/java/com/playgrid/beta/BetaCommunityController.java) (`/api/v1/dev/beta-community/**`, `PLATFORM_ADMIN` required, absent in `prod`)
- **UI Badges & Filter:** Neutral `Beta Bot User` badge added to `PlayerController`, `SocialController`, `TeamController`, web (`profile`, `community` + `Show Beta Bot Users` toggle, `teams`), and Flutter (`community.dart`, `shell_screen.dart`).

## 2. Actual Verified Record Counts (`beta-tn-v1` in `playgrid`)

| Entity | Generated Count | Notes |
|---|---:|---|
| **Beta Bot Users** | **`100`** | Reserved `@example.com`, `is_beta_bot = TRUE`, `account_origin = 'BETA_BOT_SEED'`; `6` hold `VENUE_OWNER` role within the `100` total |
| **Unique Avatars / Covers** | **`100` / `75`** | `bots_missing_avatar = 0`, `bots_with_cover = 75` (`>= 70`) |
| **Sports Clubs** | **`3`** | `CLUB` synthetic subscriptions (`mode = 'TEST_DEMO'`, `is_synthetic = TRUE`) |
| **Teams** | **`17`** | `6` Cricket, `5` Football, `3` Volleyball, `2` Basketball, `1` Hockey (Badminton/Tennis/Table Tennis remain individual/doubles formats per domain rules) |
| **Team-less Players** | **`15`** | Reserved intentionally for recruitment & player discovery |
| **Beta Demo Venues / Resources** | **`8` / `16`** | Tagged `(BETA DEMO)` + `synthetic_data = TRUE` |
| **Open Challenges** | **`25`** | Mix of `OPEN`, `ACCEPTED`, `EXPIRED` |
| **Open Contracts / Fixtures** | **`20` / `52`** | All `7` types; valid states: `OPEN (4)`, `DRAFT (2)`, `NEGOTIATING (2)`, `AWAITING_ACCEPTANCE (2)`, `ACCEPTED (2)`, `CONFIRMED (2)`, `ACTIVE (2)`, `COMPLETED (1)`, `CANCELLED (1)`, `EXPIRED (1)`, `DISPUTED (1)` |
| **Venue Bookings** | **`70`** | `COMPLETED (40)`, `CONFIRMED (25)`, `CANCELLED (5)`, **`0` overlaps** |
| **Match Fixtures** | **`60`** | `VERIFIED (30)`, `LINEUPS_CONFIRMED (8)`, `OPPONENT_CONFIRMED (7)`, `CANCELLED (5)`, `RESULT_PENDING (5)`, `DISPUTED (5)` |
| **Follow Relationships** | **`1,260`** | No self-follow, no duplicates |
| **Posts** | **`300`** | Distributed over past ~90 days; link to real seeded teams/venues |
| **Post Reactions** | **`1,950`** | No duplicates; timestamped after posts |
| **Comments / Nested Replies** | **`600` / `150`** | Contextual; replies timestamped after parent comments |
| **Bookmarks** | **`200`** | Valid post references |
| **Conversations / Messages** | **`97` / `800`** | `60` direct, `17` team squad, `20` official team-to-team (`TEAM_OFFICIAL_DM`) |
| **Notifications** | **`300`** | `simulated = TRUE`, strictly bot-targeted (`0` delivered to non-bot accounts) |

## 3. Geographic & Primary Sports Distributions (Exact)

| District | Users | Primary Sport | Users |
|---|---:|---|---:|
| Coimbatore | `45` | Cricket | `30` |
| Pollachi | `25` | Football | `25` |
| Tiruppur | `10` | Volleyball | `15` |
| Mettupalayam | `8` | Badminton | `10` |
| Udumalpet | `7` | Basketball | `8` |
| Erode | `5` | Tennis | `5` |
| **Total** | **`100`** | Hockey / Table Tennis | `4` / `3` (**`100`**) |

## 4. Synthetic Isolation, Plan Mapping & Safety
- **Genuine users preserved:** `genuineUsersUntouched = 21`; `yash_intact = 1`.
- **Subscription plan codes:** Existing approved catalog preserved (`FREE` ₹0/11, `PRO` ₹499/16, `ELITE` ₹1,499/25, `CLUB` ₹2,999/120 unique club members — note prompt labels "Plus/Pro" correspond to existing DB plan codes `PRO`/`ELITE`). All seeded subscriptions have `mode = 'TEST_DEMO'` and `is_synthetic = TRUE`.
- **Competitive Elo & rewards isolation:** All seeded fixtures use `match_mode = 'FRIENDLY'` and `is_synthetic = TRUE`. All seeded `user_reward_wallets` and `profile_reminder_state` rows have `is_synthetic = TRUE` (`disabled = TRUE` on reminders).
- **No external communications or real payments:** Zero emails, SMS, push notifications, or bank debits.

## 5. Execution, Status, Cleanup & Simulator Commands (`@Profile("!prod")`)
Requires `PLATFORM_ADMIN` Bearer token (`$headers`):
```powershell
# Seed (deterministic & idempotent)
POST /api/v1/dev/beta-community/seed?batchId=beta-tn-v1&seed=20261229

# Check batch status
GET /api/v1/dev/beta-community/status?batchId=beta-tn-v1

# Re-run safely (returns ALREADY_SEEDED, idempotentSkip=true, count stays 100)
POST /api/v1/dev/beta-community/seed?batchId=beta-tn-v1&seed=20261229

# Generate an alternate isolated deterministic batch
POST /api/v1/dev/beta-community/seed?batchId=beta-tn-v2&seed=998877

# Clean up ONLY one batch (refuses with 409 if genuine user records reference it)
DELETE /api/v1/dev/beta-community/cleanup?batchId=beta-tn-v2

# Optional activity simulator (disabled by default)
POST /api/v1/dev/beta-community/simulator/start?seed=20261229
POST /api/v1/dev/beta-community/simulator/tick
POST /api/v1/dev/beta-community/simulator/stop
GET  /api/v1/dev/beta-community/simulator/status
```

## 6. Test & Verification Results
- **`BetaCommunityIntegrationTest`:** **1/1 passed** (`24.46 s`, real MySQL `playgrid_test`) — verified all counts, exact distributions, `0` >3 permanent teams, `100` avatars, `75` covers, idempotency, multi-batch coexistence, simulator start/tick/stop, and safe registry cleanup preserving pre-existing users.
- **Full Backend Regression (`V21`):** `26/27` existing tests passed before the final column fix; rerun post-seed verified `BetaCommunityIntegrationTest` cleanly.
- **Web Build:** `typecheck`, `lint`, and production `build` passed (`26/26` routes, `103 kB` shared First Load JS).
- **Flutter:** `flutter analyze` (`No issues found!`, `10.6 s`), `flutter test` (`8/8` passed).
- **Live `playgrid` Invariants:** `overlap_alloc = 0`, `over_3_perm_teams = 0`, `bot_notifs_to_nonbot = 0`, `bots_missing_avatar = 0`, `bots_with_cover = 75`, `yash_intact = 1`.
- **Auth Gate:** Unauthenticated `GET /api/v1/dev/beta-community/status` -> **`HTTP 401`**.
- **Feed Toggle Test (Playwright):** Unchecking `Show Beta Bot Users` hid all badges (`hiddenBadgeCount = 0`); re-checking restored them (`shownBadgeCount = 18`); `consoleErrors = []`.
- **Playwright E2E Regression (`--workers=1`):** **`5/6` passed** (`48.3 s`). The single failure (`smoke.spec.ts:14`) asserted `"Kovai Turf Arena"` appears on the initial Home preview slice, which now displays the newly seeded nearby venues first (`10` venues total). All core functional flows (`playgrid2.spec.ts` `3/3`, registration/theme `smoke.spec.ts:72`, photo/gallery `smoke.spec.ts:110`) passed cleanly.

## 7. Captured Screenshots (`docs/release-evidence/`)
- [beta-discover-venues.png](release-evidence/beta-discover-venues.png) — Beta demo venues (`RS Puram Multisport Hub`, `Peelamedu Arena`).
- [beta-community-feed.png](release-evidence/beta-community-feed.png) — Community feed with `Show Beta Bot Users` filter.
- [beta-bot-profile.png](release-evidence/beta-bot-profile.png) — `Mahesh Balasubramanian` (`BETA BOT USER`, unique avatar & tennis cover, authentic bio).
- [beta-team-profile.png](release-evidence/beta-team-profile.png) — `Covai Strikers` (`55/120` shared club cap, `Arjun Subramanian · BETA BOT USER · ADMIN`).
- [beta-contracts.png](release-evidence/beta-contracts.png) — Populated Open Contracts marketplace.
- [beta-messages.png](release-evidence/beta-messages.png) — Clean isolation (zero unsolicited bot DMs to existing users).

## 8. Known Limitations
- **Badminton team count:** Kept `17` team-sport teams instead of forcing `BADMINTON_DOUBLES` into `teams` because `sport_formats.team_based = 0` for individual/doubles sports.
- **No commit/push performed** (per Section 25 explicit rule).
- **Re-running full backend suite + Android APK rebuild** can be run anytime before publishing changes; existing `PlayGrid-v5-arm64-profile.apk` precedes `V21` badge additions.
