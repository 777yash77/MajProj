# PlayGrid — Final Test Report

**Date:** 2026-12-29  
**Environment:** Windows 11, JDK `20.0.1` (`-Dmaven.compiler.release=20`), Maven `3.9.9`, MySQL `9.7.1`, Node.js `v22.13.0`, Google Chrome (Playwright), Flutter `3.50.4` / Dart `3.14.4`, Android Emulator `Medium_Phone_API_37.0` (`emulator-5588`).

## 1. Automated Test Suite Summary

| Suite | Command | Total | Passed | Failed | Skipped | Duration |
|---|---|---:|---:|---:|---:|---|
| Backend (`backend/`) | `mvn -B -o compile test-compile surefire:test "-Dmaven.compiler.release=20"` (`task-1716`, `V18`) | **22** | **22** | **0** | **0** | `~01:20 min` (`playgrid_test`) |
| — `CoreDomainAlgorithmsTest` | (included) | 6 | 6 | 0 | 0 | `0.314s` |
| — `MatchmakingBenchmarkTest` | (included) | 1 | 1 | 0 | 0 | `0.112s` |
| — `TemporalRulesEngineTest` | (included) | 3 | 3 | 0 | 0 | `0.482s` |
| — `FeedRankerTest` | (included) | 1 | 1 | 0 | 0 | `0.011s` |
| — `PlayGridIntegrationTest` | (included, MySQL `9.7.1`) | 5 | 5 | 0 | 0 | `64.13s` |
| — `ReleaseCertificationIntegrationTest` | (included, MySQL `9.7.1`) | 6 | 6 | 0 | 0 | `4.094s` |
| — `AdversarialSimulationTest` (`PLAYGRID_RUN_SIM=true`) | Isolated `playgrid_sim_r2` (`1,203` players / `4,500` posts / `10k` msgs) | **1** | **1** | **0** | **0** | `38.95s` |
| VenueGuard edge agent (`monitoring-agent/`) | `mvn -B -o test "-Dmaven.compiler.release=20"` (unchanged) | **2** | **2** | **0** | **0** | `3.424s` |
| Web Playwright Chrome E2E (`web/`) | `npx playwright test --workers=1` (`task-1734`) | **6** | **6** | **0** | **0** | `43.5s` |
| Flutter mobile (`mobile/`) | `flutter analyze; flutter test` (`task-1696`) | **8** | **8** | **0** | **0** | `52.5s analyze / 2s test` |
| **Grand Total Automated Tests** | | **39** | **39** | **0** | **0** | |

## 2. Build & Runtime Packaging Checks

| Target | Result | Evidence |
|---|---|---|
| Next.js `15.5.31` production build (`typecheck`, `lint`, `build`) | **PASS** | `0` TS errors, `0` ESLint errors, `25/25` static pages (`task-1407`, `28.7s` compile) |
| Android debug APK (`flutter build apk --debug`) | **PASS** | `mobile/build/app/outputs/flutter-apk/app-debug.apk` (`197,827,325` bytes, `240.0s`) |
| Preserved Android profile APK | **INTACT** | `mobile/build/deliverables/PlayGrid-arm64-profile.apk` (`28,511,386` bytes, built `14:59:03`, predates `V16`/`V17` mobile updates) |
| Android emulator launch (`emulator-5588`) | **PASS (0 app crashes)** | Installed & launched `com.playgrid.playgrid_mobile/.MainActivity`; `0` `FATAL EXCEPTION` / `AndroidRuntime` errors; transient OS System UI ANR noted in `DEF-015` |
| OpenAPI live export | **PASS** | `docs/openapi.json` (`116,221` bytes, `167` paths, `196` operations) |
| Live DB integrity SQL checks (`playgrid` & `playgrid_test`) | **PASS (`0` violations)** | Verified `flyway_failed`, `dup_active_members`, `over_3_perm_teams`, `over_2_coadmins`, `over_2_captains`, `overlapping_allocs`, `dup_post_likes`, negative paise, missing squad chats, `self_blocks`, `orphan_contract_fixtures` |

## 3. Evidence Artifacts (`docs/release-evidence/`)
- `v17-explore.png`, `v17-contracts.png`, `v17-play.png`, `v17-profile.png`, `v17-messages.png`, `v17-360-contracts.png`
- `web-360-contracts-fixed.png` (`OVERFLOW_360_FIXED=0`, clean stacked filter dropdowns)
- `android-emulator-launch.png` (`432,632` bytes, real `emulator-5588` capture)

## 4. Not Tested / Blocked Tests
- **Physical Android hardware GPS** (`GPS-002`): **BLOCKED** — no physical Android device attached locally; backend Haversine geofence/accuracy/staleness validated with synthetic coordinates in `PlayGridIntegrationTest`.
- **Standalone legacy API scripts** (`web/tests/discovery.mjs`, `web/tests/court-booking.mjs`): Not re-run against live `playgrid` to avoid inserting synthetic users/bookings into preserved data (passed `8/8` assertions pre-`V11` on isolated MySQL).
- **Mutation testing / JaCoCo branch coverage**: Not configured in `pom.xml` (not run).
- **External payment gateway & closed-app FCM push**: Not provisioned (`TEST_MANUAL_DIRECT` mode active).
