# PlayGrid MVP — Implementation Status & Verification Report

> This file records the original MVP. For the subsequent web, Android and onboarding work, see [UI_REPORT.md](UI_REPORT.md). For the latest `V1`–`V15` post-development QA, security, and refinement audit, see [GEMINI_QA_REPORT.md](../GEMINI_QA_REPORT.md).

**Date:** 2026-12-29
**MySQL Migration Verification:** Migrated from PostgreSQL 17 to **MySQL 9.7.1** (InnoDB, `utf8mb4` / `utf8mb4_0900_ai_ci`, UTC JDBC/session timezone). Local credentials are stored only in gitignored `.env` and `backend/src/main/resources/application-local.yml`.

## MySQL Migration Verification Outcomes (2026-12-29)

| Component | Command | Result |
|---|---|---|
| Backend compile + unit + benchmark + real MySQL 9.7.1 integration | `cd backend; Remove-Item -Recurse -Force target; mvn -B -o test "-Dmaven.compiler.release=20"` | **PASS** — `13/13` tests (`CoreDomainAlgorithmsTest` 6/6, `MatchmakingBenchmarkTest` 1/1, `TemporalRulesEngineTest` 3/3, `PlayGridIntegrationTest` 3/3 including `section17SecurityCapsLifecycleEloAndRetentionMatrix`) |
| VenueGuard edge agent + live replay CLI | `cd monitoring-agent; mvn -B test "-Dmaven.compiler.release=20"` + `MonitoringAgentMain` | **PASS** — `2/2` unit tests + live heartbeat (`DETECTOR_UNAVAILABLE`), simulated event replay (`200`), and revoked token rejection (`401`) |
| Web typecheck, lint & Playwright Chrome E2E (against MySQL on `:8080`) | `cd web; npm run typecheck; npm run lint; npx playwright test --workers=1` | **PASS** — `0` TS/ESLint errors; `3/3` Playwright journeys passed (`16.0s`) on `localhost:3000` → MySQL `8080` |
| Live discovery & court-booking API scripts (against MySQL) | `node web/tests/discovery.mjs` & `node web/tests/court-booking.mjs` | **PASS** — all 8 script assertions passed (age, resume, gender privacy, doubles stale-seat/split, team cap 3 & Free 11, owner-only claim review, camera 403, invalid media, private post/squad chat) |
| Flutter mobile (`mobile/`) | `flutter analyze; flutter test` (`Flutter 3.50.4 / Dart 3.14.4`) | **PASS** — `No issues found!`, `8/8` tests passed; `PlayGrid-arm64-profile.apk` present (`28,511,386` bytes; physical Android device run not performed) |
| OpenAPI contract parity | Compare `GET /api/v1/openapi` vs `docs/openapi.json` | **PASS** — `126/126` paths match |
| MySQL schema audit (`playgrid_test`) | `information_schema` inspection via `mysql.exe` | **PASS** — `86` base tables (incl. `flyway_schema_history`), `232` explicit FK constraints, `3` triggers (`trg_alloc_no_overlap_ins`, `trg_alloc_no_overlap_upd`, `trg_user_blocks_no_self_ins`), `2` `STORED GENERATED` columns (`team_memberships.active_member_guard`, `court_games.active_booking_id`) |
| Live backend boot (`playgrid` DB, `dev` profile, port `8080`) | `mvn -B -o spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"` | **PASS** — old embedded-PG PID `29052` stopped; MySQL backend live on `:8080`, `GET /actuator/health` `200 {"status":"UP"}`, `DemoDataSeeder` complete, zero `ERROR`/exception lines during E2E |
| Live HTTP verification matrix (`127.0.0.1:8085/api/v1`) | PowerShell `Invoke-RestMethod` matrix | **PASS** — 4/4 `403` VenueGuard checks (other owner, desk staff, captain, platform admin), simulated after-hours alert -> outbox -> owner inbox (`simulated=true`), competing booking `409 SLOT_ALREADY_ALLOCATED`, ₹1,600 venue receipt vs ₹800 team share separation (zero double-counting), and `200` checks across `/me/preferences`, `/discovery/teams`, `/courts`, `/play-now/proposals/mine`, `/series`, `/standings`, `/posts`, `/admin/overview`, `/openapi` (`87,632` bytes) |

> **Additional bugs caught & fixed during full requirements audit:**
> - `VenueGuardService.java`: converted `listIncidents` status/type filters from string concatenation to parameterized `?` arguments; added `@Scheduled` `scheduledPurgeExpiredEvidence()` wrapper around `purgeExpiredEvidence()` so 7-day evidence retention actually runs automatically.
> - `TeamService.java`: upgraded `addMemberInternal` roster cap count to a locking current read (`FOR UPDATE`) for InnoDB `REPEATABLE READ` safety.
> - `MatchController.java`: replaced incremental `verified_player_stats` updates (which double-counted on result corrections and left `win_rate_pct` at `0.0` and `guest_appearances` at `0`) with deterministic recomputation from verified fixtures + attendance + guest membership status.

> **InnoDB concurrency fix discovered during migration:** In `BookingService.java` and `VenueController.java`, plain `SELECT COUNT(*)` overlap checks inside `REPEATABLE READ` could observe a stale pre-commit snapshot after another request held the `resources ... FOR UPDATE` lock (the `trg_alloc_no_overlap_ins` trigger caught it). Both overlap checks and `TeamService.java` membership cap checks were upgraded to locking current reads (`FOR UPDATE`) so conflicts cleanly return `409 SLOT_ALREADY_ALLOCATED` before inserting a row while keeping the triggers as a hard DB invariant.

## Original PostgreSQL 17 Baseline (Historical)

**Local Environment (initial MVP build):** Windows 11, JDK `20.0.1` (target Java 21 with automatic `jdk20-compat` Maven profile), Maven `3.9.9`, Node.js `v22.13.0`, Google Chrome. Docker, system PostgreSQL, and Flutter/Dart/Android SDK were **not** installed locally. Real PostgreSQL `17.12.0` was executed locally via `io.zonky.test:embedded-postgres`.

## Verification Commands & Actual Outcomes

| Component | Command | Result |
|---|---|---|
| Backend compile + unit + benchmark + real PG 17 integration | `cd backend; mvn -B -o test "-Dmaven.compiler.release=20"` | **PASS** — `11/11` tests (`CoreDomainAlgorithmsTest` 6/6, `MatchmakingBenchmarkTest` 1/1, `TemporalRulesEngineTest` 3/3, `PlayGridIntegrationTest` 1/1) |
| VenueGuard edge agent | `cd monitoring-agent; mvn -B test` | **PASS** — `2/2` tests (`SourceAllowlistValidatorTest`) |
| Live backend boot + Flyway + DemoDataSeeder | `mvn -Pembedded-pg spring-boot:run` (`dev` profile) | **PASS** — `GET /actuator/health` `200 {"status":"UP"}`; `docs/openapi.json` exported (`76,380` bytes) |
| Live HTTP verification matrix | PowerShell `Invoke-RestMethod` against `localhost:8080/api/v1` | **PASS** — 4/4 `403` cross-tenant/role VenueGuard checks, `2.36s` outbox->inbox delivery (incl. 2s poll), `409` competing booking conflict, `160000` paise venue receipt vs `80000` paise team share (no double-counting) |
| Web typecheck & production build | `cd web; npm run typecheck; npm run build` | **PASS** — `0` TS errors, all `17` App Router pages built cleanly |
| Web E2E browser walkthrough | `cd web; npx playwright test` (system Chrome) | **PASS** — `1/1` passed (`25.1s`) covering `/`, Captain A login -> `/discover`, Owner CBE login -> `/owner` -> `/owner/monitoring` -> simulated after-hours incident |
| Flutter mobile (`mobile/`) | `flutter analyze; flutter test; flutter build apk` | **NOT RUN** — Flutter/Dart/Android SDK not installed locally |

## Bugs Found & Fixed During Real Testing
1. `BookingService.java`: `Map.of(...)` exceeded 10 key/value entries -> switched to `Map.ofEntries(...)`.
2. `AuthService.java`: `refresh(...)` rolled back `revokeFamily(...)` when throwing `ApiException` on token reuse -> added `@Transactional(noRollbackFor = ApiException.class)` and verified token-family revocation commits on real PostgreSQL 17.
3. `TeamService`, `BookingService`, `ClubAndSubscriptionController`, `VenueController`, `DemoDataSeeder`: Hibernate buffered `INSERT` before `JdbcTemplate` FK inserts -> added `saveAndFlush(...)` / `flush()`.
4. `backend/pom.xml`: Excluded unused macOS/Linux `embedded-postgres` native binaries via OS-activated Maven profiles (`pg-win-amd64`, `pg-linux-amd64`, `pg-mac`) to avoid downloading ~300 MB of unused binaries.

## Feature Status Matrix

| Feature / Module | Status | Notes |
|---|---|---|
| Accounts, JWT, rotating refresh cookies, reuse detection, recovery adapter | **IMPLEMENTED & VERIFIED** | Verified on PG 17 + live HTTP. Dev recovery adapter disabled in `prod`. |
| Sports/formats (5v5 football operational + 6 formats configured) & Coimbatore/Pollachi catalog | **IMPLEMENTED & VERIFIED** | Seeded deterministically in `dev`. |
| Teams, clubs, 3-team permanent cap, guest rules, captain transfer, plan entitlements (Free/Pro/Elite/Club) | **IMPLEMENTED & VERIFIED** | Advisory xact locks + cap checks verified on PG 17. Test-mode subscriptions only. |
| Venue discovery (Haversine), owner onboarding/approval, staff permission matrix, maintenance blocks | **IMPLEMENTED & VERIFIED** | Verified via API + integration test. |
| Concurrent-safe bookings `[start, end)` (`btree_gist` exclusion + row locks + idempotency + hold expiry) | **IMPLEMENTED & VERIFIED** | 2-thread race test + live HTTP `409` conflict verified. |
| Direct UPI / test-manual ₹1,600 venue receipt vs ₹800 team share ledger | **IMPLEMENTED & VERIFIED** | Zero double-counting verified on PG 17 + live HTTP. |
| Play Now matchmaking (50/20/20/10 scorer, party-preserving balance, budget check, benchmark) | **IMPLEMENTED & VERIFIED** | Benchmark: Elo gap `178.15 -> 14.30`, distance `20.04 km -> 9.43 km`. |
| Open/direct challenges, rival selection, private fallback | **IMPLEMENTED & VERIFIED** | Verified live via HTTP split flow. |
| Multi-date series agreements (1–5 fixtures), versioned approvals, no-show strikes & reversal | **IMPLEMENTED (API compiled & migrated; dedicated IT pending)** | Add focused JUnit IT for 2-strike admin loss + reversal in next pass. |
| Fixture QR check-in, score submissions, disputes, Elo (`K=24`, seed `1200`), standings & badges | **IMPLEMENTED & VERIFIED (unit + API build)** | Pure Elo/tier math verified by unit tests; live standings served. |
| Community feed (District/State/National/Team), messaging, blocks/reports, SSE notifications | **IMPLEMENTED & VERIFIED** | Feed/inbox/SSE wired; live outbox delivery verified. |
| Owner dashboard (CSV export, walk-in, confirmed income) & Admin portal (aggregate camera health only) | **IMPLEMENTED & VERIFIED** | Verified live over HTTP. |
| VenueGuard backend (cameras, rotating agents, `[0,1]` zones, rules, dedup/cooldown, offline/restore, HMAC evidence + audit + retention) | **IMPLEMENTED & VERIFIED** | Full PG 17 + HTTP `403` isolation + Playwright E2E passed. |
| VenueGuard synthetic simulator & SVG frames | **DEMO ONLY** | Clearly labelled `SIMULATED`; disabled when `SPRING_PROFILES_ACTIVE=prod`. |
| `monitoring-agent/` allowlist validator & replay CLI | **IMPLEMENTED & VERIFIED** | Unit tests passed (`2/2`); reports `DETECTOR_UNAVAILABLE` truthfully. |
| `web/` Next.js 15 App Router UI (17 routes) | **IMPLEMENTED & VERIFIED** | Build + typecheck + Playwright E2E passed. |
| `mobile/` Flutter Android-first client | **IMPLEMENTED BUT UNVERIFIED** | Code + widget tests written; SDK not installed locally. |
| Live RTSP decoding / ONNX action-recognition CV model | **DEFERRED / UNAVAILABLE** | No unapproved model weights downloaded. |
| Real payment gateway, recurring billing, FCM closed-app push, tournaments/national leagues | **DEFERRED** | Architecture extension points documented. |
| Production readiness (TLS, external gateway rate limit, security/legal/privacy audit, CV validation) | **DEFERRED** | Required before commercial pilot. |

## Important Environment Note (JDK 20 vs IDE Java 21)
If an IDE Java extension (e.g., JDT) builds `backend/target/` with its bundled JDK 21, running tests on JDK 20 may print `class file version 65.0`. Clear `backend/target` and run `mvn -B -o test "-Dmaven.compiler.release=20"` to compile cleanly for JDK 20.
