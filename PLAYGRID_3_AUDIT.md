# PlayGrid 3.0 — Live Audit, Feature Matrix & Verification Report

**Date:** 2026-12-29  
**Branch:** `main` (local repo `c:\Users\yaswanth\Downloads\peekabuh`, remote `https://github.com/777yash77/MajProj.git`)  
**Stack Preserved:** Java 21 (JDK 20 compat) + Spring Boot `3.5.16` + **MySQL `9.7.1`** + Flyway (`V1`–`V17`, zero wiped data, zero rewritten migrations) + Next.js `15.5.31` / TypeScript / Tailwind CSS + Flutter `3.50.4` / Dart `3.14.4` / Riverpod / Dio.

> **Role Hierarchy Note:** Per the PlayGrid 3.0 rule *"unless existing approved product rules specify otherwise"*, this release preserves the user's explicit **`V16`** rule: **1 primary `Admin` + up to `2 Co-admins` (`admin_slot` 2..3) + up to `2 Captains` (`captain_slot` 1..2)**, enforced by MySQL UNIQUE/CHECK constraints and InnoDB `FOR UPDATE` guards.

---

## 1. Repository Audit Findings & Defects Fixed

| Finding | Severity | Status | Details & Fix |
|---|---|---|---|
| `SeriesController.listMine()` returned ALL series across the DB to any signed-in user (unused `me` variable). | **High (BOLA)** | **Fixed** | Scoped `GET /api/v1/series` strictly to series created by the user or involving their active teams (`SeriesController.java`). |
| `ChallengeController.acceptApplication()` did not check if the selected opponent already had an overlapping fixture; `listOpen()` lacked filters. | **High** | **Fixed** | Added active-fixture interval overlap check (`OPPONENT_CONFLICT`) and optional `sportFormatId`, `districtId`, `status`, `maxSharePaise` filters plus `hostReliability` (`ChallengeController.java`). |
| Primary sports showed format suffixes (`Box Cricket (6v6)`, `5v5 Football`, `Volleyball 6v6`, `Basketball 5v5`, `Turf Hockey 6v6`) and lacked `Table Tennis`. | **Medium** | **Fixed** | `V17` updated display names to `Cricket`, `Football`, `Volleyball`, `Basketball`, `Hockey` while preserving internal `code` FKs, and added `TABLE_TENNIS` (`Singles`/`Doubles`). |
| Web & Flutter navigation did not match the 5 PlayGrid 3.0 destinations (`Home`, `Explore`, `Play`, `Messages`, `Profile`). | **Medium** | **Fixed** | Unified both `web/src/components/Nav.tsx` and `mobile/lib/features/home/shell_screen.dart` to `Home`, `Explore`, `Play`, `Messages`, `Profile` with contextual owner/security/admin navigation. |
| No Open Contract Marketplace (only private pre-paired `series_agreements`). | **Major Feature** | **Implemented** | Added `V17` tables (`open_contracts`, `contract_versions`, `contract_applications`, `contract_acceptances`, `contract_fixtures`, `contract_no_show_records`), `ContractController`, `/contracts` web marketplace + detail/negotiation UI, and Flutter `ContractsScreen`. |
| Clubs lacked branding fields, member directory, combined match history, and club-wide announcements. | **Medium** | **Implemented** | Added `PUT /clubs/{id}`, `GET /clubs/{id}/details`, `POST /clubs/{id}/announcements`, and `/clubs` web workspace with distinct-player cap explanation (`1 player in 2 child teams counts once`). |
| Player profiles lacked unique usernames, cover photos, visibility settings, `Looking for Team` / guest flags, and activity tabs. | **Medium** | **Implemented** | Added `V17` columns, `GET`/`PUT`/`DELETE /me/profile/cover`, `GET /players/{id}/overview`, discovery filters, completion meter, share button, and tabbed `/profile` UI (`Overview`, `Posts`, `Teams`, `Match history`, `Edit & settings`). |
| Team & player upload labels stacked icons vertically (`label.attachBtn`) and raw file inputs showed on `/profile`. | **Low** | **Fixed** | Scoped `input[type="file"].srFile` globally and added explicit `flex-direction: row` on `label.attachBtn`. |
| Earlier `V16` improvements: "Solo" football wording, missing auto squad chat, missing standalone group creation & wallpapers, `ADMIN` + `2 CO_ADMIN` + `2 CAPTAIN`. | **Major Feature** | **Verified** | All `V16` changes remain intact and covered by both integration tests and Playwright visual captures. |

---

## 2. Feature Inventory Matrix

| Feature Area | Backend | Web | Mobile | Status |
|---|---|---|---|---|
| 5-destination navigation (`Home`, `Explore`, `Play`, `Messages`, `Profile`) | N/A | Complete (`Nav.tsx` + 5-tab dock) | Complete (`shell_screen.dart`) | **Complete** |
| Clean sports catalog (Cricket, Football, Volleyball, Basketball, Hockey, Tennis, Badminton, Table Tennis) | `V15` + `V17` | Complete | Aligned (`contracts.dart`, `games.dart`) | **Complete** |
| Player profiles (avatar, cover, username, bio, visibility, tabs, completion, share, follow) | `PlayerController` | `/profile` | Profile view + preferences | **Complete (web) / Partial (mobile edit)** |
| Player discovery (`lookingForTeam`, `availableAsGuest`, sport, skill, text search) | `GET /players` | `/find` & `/discover` | `explore.dart` | **Complete (backend/web)** |
| Team management (`Admin` + `2 Co-admins` + `2 Captains`, avatar/cover/bio/tagline/kit/reliability, 3-team cap) | `TeamController` / `TeamService` | `/teams` | `club.dart` | **Complete** |
| Club management (multi-team, distinct player cap, announcements, combined match history) | `ClubAndSubscriptionController` | `/clubs` | Read via API | **Complete (backend/web)** |
| Open challenges (filters, conflict guard, rival reliability, private fallback) | `ChallengeController` | `/challenges` | Via Explore/Home | **Complete** |
| Open Contract Marketplace (7 types, counteroffers, immutable versions, dual acceptance, independent fixtures, no-show dispute) | `ContractController` | `/contracts` | `ContractsScreen` (browse/filter) | **Complete (backend/web) / Browse (mobile)** |
| Venue discovery, slot holds, double-booking triggers, direct UPI separation | `BookingService` / `PaymentService` | `/discover`, `/bookings` | `explore.dart` | **Complete** |
| Dynamic match prep, explicit lineups, GPS PlayGrid Check-In, staff assist | `PreparationController` / `PreparationService` | `/matches` | `preparation.dart` | **Complete** |
| Messaging (auto squad chat, standalone `+ New group`, 8 WhatsApp-style wallpapers, official DM masking, attachments) | `MessagingController` + `current_chat_access` | `/messages` | `messages.dart` | **Complete (web) / Core (mobile)** |
| VenueGuard CCTV monitoring (RBAC, cross-venue isolation, `SIMULATED` labels, edge allowlist) | `VenueGuardService` | `/owner/monitoring` | `owner_monitoring_screen.dart` | **Complete (simulated; CV deferred)** |

---

## 3. Verified Test & Build Results (`2026-12-29`)

| Check | Result | Notes |
|---|---|---|
| Backend compile + unit + benchmark + real MySQL `9.7.1` IT (`mvn -B -o test "-Dmaven.compiler.release=20"`) | **PASS (`16/16`)** | Includes `playGrid3ContractsProfilesClubsAndSports` (Table Tennis + clean sport names, username uniqueness, `lookingForTeam` search, Series BOLA guard, 5-match Cricket contract lifecycle with revision invalidation + independent fixture cancel, Club distinct member cap + announcement RBAC). |
| `V17` in-place upgrade on live `playgrid` DB | **PASS** | Flyway `V16` & `V17` `success=1`; all existing records preserved; `sport_formats` display names updated with historical codes retained. |
| Web `typecheck` / `lint` / `next build` | **PASS** | `0` TS errors, `0` ESLint errors, `25/25` static pages generated (shared First Load JS `103 kB`; `/contracts` `10 kB`, `/clubs` `6.28 kB`, `/profile` `4.14 kB`). |
| Playwright Chrome E2E (`npx playwright test --workers=1`) | **PASS (`6/6`, `42.9s`)** | Official DM anonymity + live SSE, cricket/community/responsive overflow sweep, 23-post pagination, matchmaking/hold/owner review/VenueGuard, onboarding/theme, gallery upload/removal. |
| Flutter `analyze` & `flutter test` | **PASS (`8/8`)** | `No issues found!` (`10.0s`); `8/8` tests passed (`11s`). |
| Visual screenshot inspection (`1440×900` & `360×800`) | **PASS (`errs=0`, `overflow360=0`)** | Verified `v17-explore.png`, `v17-contracts.png`, `v17-play.png`, `v17-profile.png`, `v17-messages.png`, and `v17-360-contracts.png`. |
| Runtime logs (`:8080` & `:3000`) | **PASS** | `0` post-startup `ERROR` / `Exception:` lines on `V17` backend; `GET /actuator/health` → `UP`; `GET /` → `200`. |
| OpenAPI export | **PASS** | Refreshed [docs/openapi.json](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/openapi.json) (`116,221` bytes). |

---

## 4. Known Polish Backlog & Deferred Items

1. **Mobile `360px` filter grid on `/contracts`:** The 4 filter `<select>` dropdowns in `.metrics` wrap `2×2`, slightly clipping `"All contract types"` / `"Any venue status"` — switch that container to `.tiles` or single-column below `480px`.
2. **Unsaved-changes navigation prompt & client-side image cropper** on `/profile` and `/teams` edit forms (server already validates, strips EXIF, and compresses JPEGs cleanly).
3. **Mobile write workflows for Open Contracts, Club admin, & Profile cover editing** (currently browse/filter on mobile, full create/negotiate/edit on web).
4. **Rebuild `PlayGrid-arm64-profile.apk`** after physical Android device QA (existing APK preserved untouched).
5. **Production-scale items (unchanged from `GEMINI_QA_REPORT.md`):** Redis-backed rate limiting & SSE pub/sub, `Origin`/`Referer` check on cookie refresh/logout, real RTSP/ONNX CV weights for VenueGuard, live payment gateway, and closed-app FCM push.
6. **Non-blocking warnings:** MySQL `9.7` vs Flyway `11.7.2` version notice, `V11` duplicate `idx_recheck` warning (future forward `V18`), ESLint Next.js plugin config warning, Spring Security default `UserDetailsServiceAutoConfiguration` dev password print.
