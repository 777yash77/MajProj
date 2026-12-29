# PlayGrid — Known Limitations & Deferred Decisions

**Date:** 2026-12-29  
**Feature Freeze Status:** Active after final regression verification. Items below are intentionally documented rather than silently hacked during freeze.

## 1. Environmental & Hardware Limitations
- **No physical Android hardware GPS test:** Only `emulator-5588` (`Medium_Phone_API_37.0`, `x86_64`) was available locally. Server-side Haversine geofence, `<= 50m` accuracy, and `<= 45s` staleness rules are verified; real-handset GPS multipath, battery-saver, Doze mode, and low-RAM (3–4 GB) scroll performance remain **pre-pilot required QA**.
- **Emulator OS System UI ANR:** Cold boot of `Medium_Phone_API_37.0` intermittently shows `"System UI isn't responding"`. PlayGrid's debug APK launches cleanly (`0` app crashes).
- **No `x86_64` rebuild of the profile APK:** `PlayGrid-pilot-arm64-profile.apk` targets physical `arm64-v8a` phones (fails on `x86_64` emulator with `UnsatisfiedLinkError`, as expected). Use `app-debug.apk` or existing `PlayGrid-x64-profile.apk` for `x86_64` emulators.
- **No multi-hour production soak test or `10k`-player / `500k`-message staging DB:** Local pilot simulation covered `1,203` players / `1,560` bookings / `4,500` posts / `10,000` messages.
- **No mutation testing / JaCoCo branch coverage:** Not configured in `pom.xml`.

## 2. Business-Rule & Product Decisions Requiring Stakeholder Sign-Off
- **Pure Elo (`K=24`) same-opponent farming (`SCENARIO_15`):** Winning `8` consecutive ranked games against the same weaker rival increases Elo from `1200 → 1276` (`+76`). Natural diminishing returns apply, but there is no hard head-to-head cooldown cap or weekly point ceiling yet.
- **No self-service account deletion/anonymization (`AUTH-008`, `SCENARIO_20`):** Currently no delete endpoint exists (preventing orphaned disputes/FK errors), which must be addressed with a GDPR/DPDP-compliant soft-delete + anonymization workflow before public commercial launch.
- **No automated opponent replacement on last-minute withdrawal (`SCENARIO_02`):** Captains cancel manually and re-post/re-invite; booking itself is preserved cleanly.
- **Subscription plan labels (`PRO`/`ELITE` vs `Plus`/`Pro`):** Repository & `AGENTS.md` use `FREE` (`₹0/11`), `PRO` (`₹499/16`), `ELITE` (`₹1,499/25`), `CLUB` (`₹2,999/120` distinct). Preserved existing API codes to avoid breaking clients.
- **2-strike administrative series loss (`SERIES-001`):** Backend BOLA fixed; full UI walkthrough and dedicated IT remain partial.

## 3. Scope & Technical Debt (Non-Blocking for Controlled Local Pilot)
- **Mobile parity (`PARITY-001`):** Flutter supports browsing/filtering Open Contracts, but creation/negotiation/acceptance and Club management remain Web-first.
- **Multi-image posts (`SOC-002`):** Single sanitised JPEG implemented; multi-image carousel with reordering deferred.
- **Client-side image cropper & unsaved-changes route guard (`PROF-003`):** Partial (server-side EXIF strip & resize work).
- **CSRF `Origin`/`Referer` check on cookie `/refresh` & `/logout` (`DEF-014`):** Mitigated by `SameSite=Strict` in `prod`; add explicit header check before public launch.
- **Single-node rate limiting & SSE (`SCALE-001`):** Capped in-memory (`10,000` IP keys, `5` SSE emitters/user); move to Redis before horizontal scaling.
- **VenueGuard CV (`VG-002`):** Honestly reports `DETECTOR_UNAVAILABLE` + `SIMULATED` events; no unapproved model weights downloaded.
- **Payment gateway & FCM push:** Direct UPI / `TEST_MANUAL_DIRECT` mode only; PlayGrid holds zero funds and executes zero bank refunds. Closed-app FCM push is disabled until Firebase credentials are supplied.
- **MySQL `V11` duplicate `idx_recheck` warning (`DEF-013`) & Flyway `9.7` warning:** Non-blocking; immutable `V11` left untouched.
- **Playwright `playgrid` dev DB side effect:** Note E2E runs against `dev`; seed/clean pilot DB independently before onboarding real users.
