# PlayGrid — Post-Development Refinement, QA & Optimisation Report

**Date:** 2026-12-29  
**Scope:** Post-development audit, targeted bug/security/UX/reliability fixes, regression tests, and live verification across `backend/`, `web/`, `mobile/`, and `monitoring-agent/`.  
**Database Engine Note:** The prompt template references PostgreSQL; **this repository runs MySQL `9.7.1`** (`InnoDB`, `utf8mb4` / `utf8mb4_0900_ai_ci`, UTC JDBC/session timezone, `CHAR(36)` ASCII binary UUIDs) following the prior explicit MySQL migration and `AGENTS.md` / `docs/PLAYGRID_2_PROGRESS.md`. Per strict non-migration rules, MySQL was preserved and existing `playgrid` records were upgraded in place from `V1`–`V10` to **`V1`–`V15`** without dropping or wiping data.

---

## 1. Executive Summary

- **Backend (`backend/`):** Spring Boot `3.5.x` + MySQL `9.7.1` upgraded cleanly in place (`V1`–`V15`, all `15` Flyway migrations `success=1`, `current_chat_access` SQL `VIEW` verified live). **`15/15`** unit, benchmark, and real MySQL integration tests pass (`PlayGridIntegrationTest` `4/4`, `CoreDomainAlgorithmsTest` `6/6`, `TemporalRulesEngineTest` `3/3`, `MatchmakingBenchmarkTest` `1/1`, `FeedRankerTest` `1/1`).
- **Web (`web/`):** Next.js `15.5.31` App Router builds cleanly (**`23/23`** static pages, `0` TypeScript errors, `0` ESLint errors). **`6/6`** Playwright Chrome E2E tests pass in **`32.4s`** against the production web bundle on `:3000` and the live `V1`–`V15` MySQL backend on `:8080`.
- **Mobile (`mobile/`):** Flutter `3.50.4` / Dart `3.14.4` passes `flutter analyze` (**`No issues found!`**) and `flutter test` (**`8/8`** passed). Existing `mobile/build/deliverables/PlayGrid-arm64-profile.apk` (`28,511,386` bytes, built `2026-12-29 14:59:03`) was preserved untouched and **predates** the 3 small Dart fixes listed below.
- **VenueGuard Edge Agent (`monitoring-agent/`):** **`2/2`** unit tests pass (`SourceAllowlistValidatorTest`).
- **Runtime Logs & Hygiene:** **`0`** post-startup `ERROR` / `Exception:` lines on Spring Boot (`:8080`) or Next.js (`:3000`) during Playwright E2E. **`0`** leaked secrets, **`0`** `rs.getObject(..., UUID.class)` calls, **`0`** `href="#"` placeholders, **`0`** `TODO`/`FIXME`/`HACK`/`XXX` markers, **`0`** web `console.log`/`debug` calls, and **`0`** Dart `print()` calls.

---

## 2. Issues Discovered & Fixes Implemented

### Earlier Critical / High Issues Resolved During MySQL Migration & Pre-`V11` Audit
*(Included for completeness because they protect active `V1`–`V15` invariants.)*

| ID | Severity | Area | Summary & Reproduction | Fix Implemented |
|---|---|---|---|---|
| **M-01** | **Critical** | DB / Schema | `V2__clubs_teams_subscriptions.sql` failed with MySQL Error 1215 (`ON DELETE CASCADE` on `fk_tm_user` referenced by `STORED GENERATED` `active_member_guard`). | Removed `ON DELETE CASCADE` on `fk_tm_user` so generated column invariant holds on MySQL InnoDB. |
| **M-02** | **Critical** | Concurrency / Bookings & Teams | Under InnoDB `REPEATABLE READ`, plain `SELECT COUNT(*)` overlap/cap checks observed stale MVCC snapshots after acquiring `FOR UPDATE` row locks (`BookingService`, `VenueController`, `TeamService`). | Upgraded overlap and roster/permanent-team cap checks to locking current reads (`FOR UPDATE` / `FOR UPDATE OF m`) while keeping `trg_alloc_no_overlap_ins`/`upd` triggers as the hard DB guard. |
| **M-03** | **High** | Security / VenueGuard | `VenueGuardService.listIncidents` concatenated filter values into SQL rather than using `?` placeholders; `purgeExpiredEvidence()` lacked `@Scheduled` execution. | Parameterized `listIncidents` filters with `?` bindings and added `@Scheduled` `scheduledPurgeExpiredEvidence()`. |
| **M-04** | **High** | Rankings / Stats | `MatchController.verifyFixtureInternal` incrementally updated `verified_player_stats`, double-counting stats on result corrections and leaving `win_rate_pct` / `guest_appearances` at `0`. | Replaced incremental updates with deterministic recomputation from verified fixtures, attendance, and guest status. |

### Post-Development (`V11`–`V15`) Refinement & QA Findings

| ID | Severity | Area | Reproduction / Root Cause | Fix Implemented | Files Modified |
|---|---|---|---|---|---|
| **Q-01** | **High** | Backend / Messaging | In `TEAM_OFFICIAL_DM`, co-captains on the *same* team saw unread badges for messages sent by their own teammates representing the same team. | Excluded same-team official messages (`AND (c.kind<>'TEAM_OFFICIAL_DM' OR m.representing_team_id IS NULL OR m.representing_team_id<>a.team_id)`) from unread counts in `myConversations()`. Added integration regression assertion. | [MessagingController.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/messaging/api/MessagingController.java), [PlayGridIntegrationTest.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/test/java/com/playgrid/PlayGridIntegrationTest.java) |
| **Q-02** | **High** | Backend / Match Prep | `PreparationService` cast `geofence_metres`, `latitude`, and `longitude` directly to `(int)`/`(double)`, risking `ClassCastException` on JDBC `BigDecimal`/`Long` or `NullPointerException`. | Switched to null-safe `((Number) ...).intValue()` / `.doubleValue()` conversions. | [PreparationService.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/match/application/PreparationService.java) |
| **Q-03** | **High** | Web / Match Centre | Creating a match draft used `window.history.replaceState(...)`, failing to trigger App Router navigation into the preparation room; changing selected team kept a stale cross-sport opponent selection; number inputs lacked HTML range bounds. | Replaced with `useRouter().replace("/matches?id=" + id)`; added `key={chosen}` on Opponent `<select>`; added `min={2} max={30}` (players) and `min={0} max={20}` (substitutes). | [matches/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/matches/page.tsx) |
| **Q-04** | **High** | Mobile / Match Prep | `preparation.dart` used raw `int.parse` on `size`, `subs`, `homeScore`, and `awayScore`, risking uncaught `FormatException` crashes on blank/invalid input; `booking`/`home`/`away` lacked null checks; `Verify in person` dialog lacked `Cancel` and blank-reason validation. | Replaced with validated `int.tryParse` + null guards; added `Cancel` button, blank-reason validation, and `FocusScope.of(context).unfocus()`. | [preparation.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/features/play/preparation.dart) |
| **Q-05** | **Medium** | Backend / Security & Memory | `RateLimitFilter` kept per-IP `ArrayDeque` buckets indefinitely in memory, creating unbounded growth under high unique-IP churn. | Added stale empty-bucket eviction when `buckets.size() > 1000` (see remaining multi-node note in §7). | [RateLimitFilter.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/shared/security/RateLimitFilter.java) |
| **Q-06** | **Medium** | Backend + Web / Notifications | Users had no one-action control to clear unread notifications. | Added `NotificationService.markAllRead(UUID)`, `POST /api/v1/notifications/read-all`, web `"Mark all read"` button, and integration regression assertion. | [NotificationService.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/notification/application/NotificationService.java), [NotificationController.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/notification/api/NotificationController.java), [notifications/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/notifications/page.tsx), [PlayGridIntegrationTest.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/test/java/com/playgrid/PlayGridIntegrationTest.java) |
| **Q-07** | **Medium** | Backend / Prod Hardening | `application-prod.yml` disabled demo seeding, dev recovery log, and monitoring simulator, but left SpringDoc `/api/v1/openapi` and `/swagger-ui.html` enabled by default (confirmed by startup `WARN`). | Added `springdoc.api-docs.enabled: false` and `springdoc.swagger-ui.enabled: false` to `application-prod.yml`. | [application-prod.yml](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/resources/application-prod.yml) |
| **Q-08** | **Medium** | Web / Navigation | `teams/page.tsx` linked `"Team conversations →"` to `/community` instead of `/messages`, and fixture deep links to `/matches` instead of `/matches?id=${f.id}`. | Corrected links to `/messages` and `/matches?id=${f.id}`. | [teams/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/teams/page.tsx) |
| **Q-09** | **Medium** | Web / Messaging | `"Load earlier messages"` in `/messages` could render duplicate messages if overlapping rows arrived with live updates. | Deduplicated merged message pages by `m.id` using a `Map`. | [messages/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/messages/page.tsx) |
| **Q-10** | **Medium** | Mobile / Messaging & Community | In `messages.dart`, clearing composer state after send happened outside `setState`, risking stuck attachment previews if `load()` coalesced. In `community.dart`, optimistic lock keyed on `id` blocked simultaneous like + bookmark toggles; `Discussion` lacked `setState` on clear and keyboard dismissal. | Wrapped clears in `setState(...)` + `FocusScope.of(context).unfocus()`; keyed optimistic lock on `'$id:$action'`. | [messages.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/features/home/messages.dart), [community.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/features/home/community.dart) |
| **Q-11** | **Low** | Web / Visual Polish (`360px`) | Visual screenshot inspection (`360-community.png` and `1366-community.png`) caught `"Every sport"` clipping to `"Every spor"` and placeholder clipping at `360px` due to `grid-template-columns: 1.4fr 1fr`, plus `"1 replies"` grammar error. | Stacked search + sport filter below `480px` (`grid-template-columns: minmax(0, 1fr)`) and pluralized `{p.comments} {p.comments === 1 ? "reply" : "replies"}`. Updated Playwright selector regex to `/repl(y|ies)/`. Re-verified visually in `360-community.png`. | [globals.css](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/globals.css), [community/page.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/community/page.tsx), [playgrid2.spec.ts](file:///c:/Users/yaswanth/Downloads/peekabuh/web/tests/e2e/playgrid2.spec.ts) |
| **Q-12** | **Low** | Dev Environment / Web Build | Three overlapping Next.js processes (`next dev --port 3000` and `next start --port 3002`) mutated `web/.next` simultaneously, causing `ENOENT` build failures and HTTP `500` on `:3000`. | Stopped conflicting processes, rebuilt cleanly (`4.2s` compile), and started a single `next start --port 3000` daemon. | Runtime environment only |

---

## 3. Verification Matrix & Actual Results

### Automated Suites (Current `V1`–`V15` Stack)

| Layer | Command | Result | Details |
|---|---|---|---|
| **Backend unit + benchmark + real MySQL `9.7.1` IT** | `Remove-Item -Recurse -Force backend/target; cd backend; mvn -B -o test "-Dmaven.compiler.release=20"` | **PASS (`15/15`)** | `CoreDomainAlgorithmsTest` `6/6`, `MatchmakingBenchmarkTest` `1/1`, `TemporalRulesEngineTest` `3/3`, `FeedRankerTest` `1/1`, `PlayGridIntegrationTest` `4/4` (incl. `cricketPreparationOfficialChatAndFeed` covering 3-admin cap, `TEAM_OFFICIAL_DM` masking, revoked admin access loss, dynamic 8v8 cricket + subs, GPS geofence/accuracy/staleness/staff-assist/premature-start, social likes/bookmarks/follows/25-row tied-timestamp keyset pagination, co-captain unread regression, and `markAllRead` regression). |
| **VenueGuard edge agent** | `cd monitoring-agent; mvn -B -o test "-Dmaven.compiler.release=20"` | **PASS (`2/2`)** | `SourceAllowlistValidatorTest` `2/2` (`3.236s`). *(Prior live `MonitoringAgentMain` replay CLI test against MySQL pre-`V11` confirmed `DETECTOR_UNAVAILABLE`, simulated event `200`, and revoked token `401`.)* |
| **Web typecheck, lint & production build** | `cd web; npm run typecheck; npm run lint; npm run build` | **PASS** | `0` TS errors, `0` ESLint errors (1 harmless Next.js plugin config warning), compiled in `4.2s`, `23/23` static pages generated. |
| **Web Playwright Chrome E2E (post-polish rebuild)** | `cd web; npx playwright test --workers=1` | **PASS (`6/6`, `32.4s`)** | `playgrid2.spec.ts`: official DM anonymity & two-way SSE (`3.7s`), cricket/community/360-768-1366 overflow sweep (`13.9s`), 23-post cursor pagination with open discussion (`2.8s`). `smoke.spec.ts`: home/matchmaking/hold/owner review (`5.4s`), mobile registration/onboarding/theme (`2.5s`), gallery upload/removal (`2.8s`). |
| **Flutter mobile** | `flutter analyze; flutter test` (`3.50.4` / Dart `3.14.4`) | **PASS (`8/8`)** | `No issues found!` (`7.1s`), `8/8` widget/unit tests passed. |
| **Live DB in-place upgrade** | Spring Boot `dev` profile startup on existing `playgrid` | **PASS** | Flyway `V1`–`V15` all `success=1`; `current_chat_access` `VIEW` present; existing records preserved (`users=10`, `teams=3`, `venues=2`, `bookings=1`, `posts=3`, `conversations=1`, `notifications=7`, `post_bookmarks=1`). |
| **OpenAPI export** | `GET http://127.0.0.1:8080/api/v1/openapi` | **PASS** | Exported to [docs/openapi.json](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/openapi.json) (`95,928` bytes). |

> **Note on standalone API scripts (`web/tests/discovery.mjs` and `web/tests/court-booking.mjs`):** Both scripts explicitly warn *"Run only against an isolated, seeded development database"* and hardcode `http://127.0.0.1:8080/api/v1`. They were **not** re-run against the live `playgrid` DB in this pass to avoid inserting synthetic accounts/bookings into existing data; all `8` assertions in those scripts previously passed on MySQL during the pre-`V11` audit.

### Visual Screenshot Verification (`web/test-results/`)
Inspected rendered PNG captures directly:
- `1366-home.png`: crisp typography, local photography, high contrast, balanced nav and sport tiles.
- `360-matches.png` & `768-matches.png`: clean form stacking, bottom tab bar clear of fields, no overflow.
- `360-messages.png`: `"Official · Pollachi Raiders 5s · PG-T-2002"` correctly masks actor identity; clean mobile inbox framing.
- `360-community.png` *(re-inspected after Q-11 fix)*: `"Search posts or #tags"` and `"Every sport"` now stack cleanly with zero truncation.
- `1366-community.png`: clean two-column layout; reply counter renders properly (`"2 replies"` after repeat E2E run; singular `"1 reply"` wired in `community/page.tsx:430`).

---

## 4. Measured Performance Summary (No Fabricated Metrics)

### Next.js Production Build Bundle Sizes (`next build`, `2026-12-29`)
Shared First Load JS across routes: **`103 kB`** (`493-bdd50bf0727fb464.js` `46.6 kB`, `4bd1b696-c023c6e3521b1417.js` `54.2 kB`, other shared chunks `1.99 kB`).

| Route | Page JS | First Load JS | Route | Page JS | First Load JS |
|---|---:|---:|---|---:|---:|
| `/` | `2.82 kB` | `114 kB` | `/matches` | `4.53 kB` | `116 kB` |
| `/admin` | `5.5 kB` | `112 kB` | `/messages` | `4 kB` | `116 kB` |
| `/bookings` | `635 B` | `113 kB` | `/notifications` | `5.5 kB` | `112 kB` |
| `/challenges` | `1.45 kB` | `114 kB` | `/onboarding` | `7.2 kB` | `113 kB` |
| `/community` | `3.88 kB` | `115 kB` | `/owner` | `3.51 kB` | `116 kB` |
| `/courts` | `6.75 kB` | `113 kB` | `/owner/monitoring` | `7.46 kB` | `114 kB` |
| `/discover` | `2.96 kB` | `115 kB` | `/play` | `7.55 kB` | `114 kB` |
| `/find` | `6.43 kB` | `113 kB` | `/profile` | `5.61 kB` | `112 kB` |
| `/login` | `3.26 kB` | `106 kB` | `/standings` | `875 B` | `113 kB` |
| `/teams` | `3.84 kB` | `115 kB` | `/_not-found` | `995 B` | `104 kB` |

### Recorded Lab Readings (Existing Baseline — `docs/pg2-lighthouse.json`, Not Re-run This Pass)
Simulated mobile Lighthouse `12.8.2` (`412 × 823`, localhost): Performance **`96`**, Accessibility **`100`**, TBT **`137 ms → 40.5 ms`**, CLS **`0.000081`**, total transfer weight **`272,313 → 326,166` bytes** (`inlineCss` enabled), LCP **`2.51 s → 2.73 s`** (slightly above `2.5 s` target; flagged below in §7). Field INP is unmeasured.

### Matchmaking Benchmark (`MatchmakingBenchmarkTest`, deterministic seed `20261229`)
- `40` synthetic Coimbatore/Pollachi teams (`40/40` matched): average Elo differential **`178.15 → 14.30`**, average Haversine distance **`20.04 km → 9.43 km`**.

---

## 5. Security & Hygiene Audit

| Check | Result | Notes |
|---|---|---|
| `.env` & `application-local.yml` gitignored | **PASS** | Verified via `git check-ignore -v` (`.gitignore:4` and `.gitignore:9`). |
| Secret / private-key / AWS key scan | **PASS (`0` hits)** | Scanned source, tests, docs, scripts, infra, and root config files. |
| `rs.getObject(..., UUID.class)` scan | **PASS (`0` hits)** | All UUID reads use `SqlUuid.get(...)` / `CHAR(36)` mapping. |
| Placeholder `href="#"` scan | **PASS (`0` hits)** | Zero dead anchor stubs in `web/src`. |
| `TODO` / `FIXME` / `HACK` / `XXX` scan | **PASS (`0` hits)** | Clean across Java, TS/TSX, and Dart sources. |
| Debug output scan | **PASS** | `0` web `console.log`/`debug`, `0` Dart `print()`, only `1` Java `System.out.printf` (`MatchmakingBenchmarkTest.java:68`). |
| HTTP security policy ([SecurityConfig.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/shared/security/SecurityConfig.java)) | **PASS** | Explicit permitAll allowlist, `/api/v1/admin/**` gated to `PLATFORM_ADMIN`/`MODERATOR`, `/api/v1/**` authenticated, `anyRequest().denyAll()`, `frameOptions().deny()`, config-driven CORS, short-lived HMAC signed evidence links. |
| Production profile ([application-prod.yml](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/resources/application-prod.yml)) | **PASS (Hardened)** | `cookie.secure: true`, `SameSite=Strict`, `simulator-enabled: false`, `demo-data: false`, `dev-log-enabled: false`, and newly added `springdoc.api-docs.enabled: false` + `springdoc.swagger-ui.enabled: false`. |

---

## 6. Low-Severity Non-Blocking Warnings Observed

1. **MySQL duplicate index warning on `V11` upgrade:** Flyway emitted `WARN: Duplicate index 'idx_recheck' defined on the table 'playgrid.fixtures'. (Error Code: 1831)`. Do **not** rewrite immutable applied migration `V11`; clean up in a future forward migration (`V16__drop_duplicate_fixture_index.sql`) once confirmed safe.
2. **MySQL `9.7` vs Flyway `11.7.2` warning:** Informational only; all `15` migrations executed cleanly.
3. **`V15` `INSERT IGNORE` duplicate-entry warnings:** Error `1062` warnings during upgrade simply confirmed existing `sports`/`sport_formats`/`subscription_plans` rows were preserved untouched.
4. **Spring Security default `UserDetailsServiceAutoConfiguration`:** Prints a generated dev password at startup because JWT auth doesn't register a `UserDetailsService` bean. Safe to silence via `@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)` in a future cleanup.
5. **ESLint Next.js plugin warning:** `The Next.js plugin was not detected in your ESLint configuration.` Non-blocking (`0` lint errors).
6. **Stale historical comments in [TeamService.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/main/java/com/playgrid/team/application/TeamService.java#L361-L366):** Inline comments still read *"replaces PostgreSQL pg_advisory_xact_lock"* (functional behavior is MySQL InnoDB `FOR UPDATE`).
7. **Theoretical tiny race in `RateLimitFilter.allow`:** Concurrent `removeIf` on empty deques above 1,000 unique IPs could allow one extra request in a burst.

---

## 7. Remaining Defects, Unverified Surfaces & Astra-Level Escalations

| Priority | Item | Category | Recommended Next Action |
|---|---|---|---|
| **Medium** | Mobile `PlayGrid-arm64-profile.apk` (`28,511,386` bytes, `14:59:03`) predates Q-04 / Q-10 Dart fixes. | Deliverable | Rebuild APK with `flutter build apk --profile` (preserving backup) and smoke-test on a physical 3–4 GB RAM Android device (GPS permission flows, TalkBack, low-end memory, offline reconnect). |
| **Medium** | CSRF defense-in-depth on cookie-authenticated `/api/v1/auth/refresh` and `/api/v1/auth/logout` (`csrf.disable()` relies on `SameSite=Strict` in `prod`). | Security | Add strict `Origin`/`Referer` validation against `playgrid.cors.allowed-origins` on refresh/logout endpoints. |
| **Medium** | Single-instance in-memory `RateLimitFilter` and `SseNotificationHub`. | Architecture | Move rate limiting and SSE pub/sub fan-out to Redis / API gateway before horizontal scaling. |
| **Medium** | Mobile Lighthouse LCP **`2.73 s`** (above `2.5 s` target) with `experimental.inlineCss`. | Performance | Benchmark LCP & repeat-navigation cache hit rate with and without `inlineCss`, and verify hero image priority/size hints. |
| **Low** | Community horizontal filter strip on `360px` viewport clips `"District"` at the right edge while horizontally scrolling (visible cue only). | UX Polish | Add subtle right-edge fade mask or compact chip padding so scrollability reads clearly. |
| **Low** | `match` creation form shows blank `Players per side` initially until a booking/sport is chosen (`360-matches.png`). | UX Polish | Show clear placeholder hint (e.g., `"e.g. 5 or 8"`) before sport/booking selection. |
| **Escalation** | Real RTSP decoding / approved ONNX action-recognition CV model for VenueGuard. | Architecture | Currently truthful `DETECTOR_UNAVAILABLE` + clearly labelled `SIMULATED` events; requires approved weights, GPU/edge sizing, and legal/privacy sign-off. |
| **Escalation** | Real payment gateway, recurring billing, closed-app FCM push, TLS termination, road-network travel times, and external pentest. | Production Readiness | Required before commercial pilot; MVP intentionally uses direct UPI / test-manual coordination and local Haversine distances. |
| **Escalation** | Dedicated integration test for 2-strike administrative series loss & reversal + MySQL-to-PostgreSQL decision. | QA / Architecture | Confirm MySQL `9.7.1` remains the canonical DB (do not migrate back to PG without explicit approval); add a targeted JUnit IT for 2-strike series reversal. |

---

## 8. Running Local Services (Post-QA State)

| Service | Endpoint | Status |
|---|---|---|
| MySQL `9.7.1` | `127.0.0.1:3306` (`playgrid` at `V1`–`V15`, `playgrid_test` at `V1`–`V15`) | Running |
| Spring Boot API (`dev` profile) | `http://localhost:8080` (`/actuator/health` → `UP`, `0` post-startup errors) | Running |
| Next.js Production Web App | `http://localhost:3000` (`23/23` static routes, `6/6` Playwright E2E green) | Running |
