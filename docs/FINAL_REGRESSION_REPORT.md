# PlayGrid Final Regression Report

**Date:** 2026-12-29  
**Environment:** Windows 11, JDK 20 (`-Dmaven.compiler.release=20`), MySQL `9.7.1` (`playgrid` & `playgrid_test`), Node/Next.js `15.5.31`, Playwright (system Chrome), Flutter SDK (`android-arm64` profile APK).

## Automated Test Suite Results

| Layer | Suite / Command | Result | Details |
|---|---|---|---|
| **Backend** | `mvn -B -o ... surefire:test "-Dmaven.compiler.release=20"` | **27 total: 26 passed, 0 failed, 0 errors, 1 skipped** (`63 s`) | `CoreDomainAlgorithmsTest` (6/6), `MatchmakingBenchmarkTest` (1/1), `TemporalRulesEngineTest` (3/3), `PlayGridIntegrationTest` (5/5), `ReleaseCertificationIntegrationTest` (7/7), `RewardsAndRemindersIntegrationTest` (3/3, Scenarios A–J + controlled-clock reminders), `FeedRankerTest` (1/1). `AdversarialSimulationTest` skipped by default (isolated `playgrid_sim_r2` run completed previously). |
| **Edge Agent** | `monitoring-agent`: `mvn -B -o test "-Dmaven.compiler.release=20"` | **2 passed, 0 failed** (`3.749 s`) | `SourceAllowlistValidatorTest` |
| **Web Build** | `npm run typecheck && npm run lint && npm run build` | **PASS** (`0` TS/ESLint errors) | `26/26` static routes generated; shared JS `103 kB`; `/rewards` `3.02 kB` (`118 kB` First Load JS); `/profile` `6.6 kB` (`122 kB` First Load JS). |
| **Web E2E** | `npx playwright test --workers=1` | **6 passed, 0 failed** (`35.8 s`) | `playgrid2.spec.ts` (3/3), `smoke.spec.ts` (3/3). |
| **Mobile** | `flutter analyze` | **PASS** (`No issues found!`, `85.1 s`) | Zero analyzer errors or warnings. |
| **Mobile** | `flutter test` | **8 passed, 0 failed** (`4 s`) | Unit & widget rendering tests across 360px, light/dark, larger text, reduced motion. |
| **Mobile APK** | `flutter build apk --profile --target-platform android-arm64` | **PASS** (`151.8 s`) | `PlayGrid-v5-arm64-profile.apk` (`40,668,184` bytes / `38.8 MB`). |

## Live Service, Auth & Database Verification
- `GET http://127.0.0.1:8080/actuator/health` -> **`UP`**.
- `GET /api/v1/rewards/me` (unauthenticated) -> **`HTTP 401`**.
- `GET /api/v1/admin/rewards/analytics` (unauthenticated) -> **`HTTP 401`**.
- `GET /api/v1/rewards/profile-completion` (unauthenticated) -> **`HTTP 401`**.
- Live `playgrid` Flyway migrations: **`20/20` applied** (`MAX(CAST(version AS UNSIGNED)) = 20`).
- Live `playgrid` row counts: `users = 21`, `teams = 4`, `clubs = 1`, `venues = 2`, `posts = 242`, `reward_catalog = 18`, `cosmetic_items = 7`, `xp_level_thresholds = 10`, `open_contracts = 0`, `fixtures = 0`.
- Live `playgrid` integrity checks (`0` violations each): `neg_wallet = 0`, `neg_ledger_bal = 0`, `dup_claims = 0`, `dup_reminder_stage = 0`, `profile_max_coins_sum = 0`, `overlap_alloc = 0`.

## Defects Caught & Fixed During Regression
1. **MySQL `LocalDateTime` cast (`RewardService.processDueReminders`):** `queryForList` returned `LocalDateTime` instead of `Timestamp` — fixed via `toInstant(Object)`.
2. **MySQL InnoDB S→X upgrade deadlock (Scenario E):** `INSERT IGNORE` before `SELECT ... FOR UPDATE` deadlocked concurrent losing threads — replaced with `lockWallet(...)` (direct `FOR UPDATE` first).
3. **Invalid timezone handling:** wrapped `ZoneId.of` in `ApiException.badRequest("INVALID_TIMEZONE", ...)` (`400`).
4. **Fresh user default coins test expectation:** `AuthService.register` defaults district/sport/skill (`40` coins, `<100%`) — updated test assertion accordingly.
5. **Visual badges/wrapping on `/rewards`:** fixed `CLAIMED` badge label, `.pgStepItem` `"Add"` wrap, and quiet-hours horizontal alignment.
6. **Note on IDE JDK 21:** VS Code Java Language Server can overwrite `backend/target/classes` with class version `65.0`; command-line builds must pass `"-Dmaven.compiler.release=20"` and clean `target/classes, target/test-classes` before running Maven on JDK 20.
