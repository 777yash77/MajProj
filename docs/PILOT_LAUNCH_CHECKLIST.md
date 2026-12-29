# PlayGrid — Controlled Pilot Launch Checklist

**Target:** Invite-only Coimbatore / Pollachi pilot (real adult players, controlled cohort, direct UPI coordination).

## A. Completed Engineering Gates
- [x] Flyway `V1`–`V18` verified on clean empty MySQL `9.7.1` schema (`districts` seeded in `V18`).
- [x] `DemoDataSeeder` `chk_captain_slot` & squad-chat backfill fixed on fresh `dev`.
- [x] `application-prod.yml` requires strong `JWT_SECRET` (fail-fast verified in `JwtTokenService`).
- [x] Half-open `[start, end)` booking trigger lock verified under concurrency, partial overlap, midnight crossing, and `200`-op fuzz.
- [x] Venue suspension between quote & hold blocked (`VENUE_UNAVAILABLE`).
- [x] Booking cancellation cancels unstarted linked fixtures & `OPEN` obligations and notifies team reps.
- [x] Rejected payment claim transitions to `DISPUTED`, decrements `claimed_paise`, notifies payer, and allows resubmission on web.
- [x] `5`-match contract trailing cancellation transitions cleanly to `COMPLETED` / `CANCELLED`.
- [x] Substitute removal no longer resets `READY_TO_START` matches; `conversation_members` cleaned.
- [x] `SocialController.feed()` optimized (`417 ms → 8 ms` p50 on `4.5k` posts).
- [x] `PlayerController.search()` N+1 fixed (`162 ms → 9–15 ms` p50).
- [x] `GlobalExceptionHandler` returns RFC 9457 `400` / `404` / `405` (no `500` leaks on malformed JSON / bad dates / unknown routes).
- [x] `RateLimitFilter` bounded (`10,000` keys) & `SseNotificationHub` bounded (`5` emitters/user).
- [x] `mysqldump` backup & restore verified (`15.96 s`, all `3` triggers intact).
- [x] Next.js `15.5.31` `typecheck`, `lint`, `build` clean (`25/25` static pages, `103 kB` shared First Load JS).
- [x] Fresh `PlayGrid-pilot-arm64-profile.apk` built (`30.3 MB`, verified `lib/arm64-v8a/libflutter.so`).
- [x] `0` hardcoded secrets in repo; `.env` and `application-local.yml` gitignored.

## B. Mandatory Operator Actions Before Real Pilot Users Sign Up
- [ ] Stand up a clean **pilot** MySQL database (`SPRING_PROFILES_ACTIVE=prod`, `demo-data=false`), apply `V1`–`V18`, verify `districts` = `6` rows and `users` = `0`.
- [ ] Generate & inject a fresh 48-byte Base64 `JWT_SECRET` and rotate DB credentials.
- [ ] Configure HTTPS/TLS termination, set `PLAYGRID_ALLOWED_ORIGINS` to exact pilot domain, verify `PLAYGRID_COOKIE_SECURE=true` and `SameSite=Strict`.
- [ ] Configure automated nightly `mysqldump --single-transaction --routines --triggers` off-host backup + test restore monthly.
- [ ] Verify VenueGuard stays in non-simulator mode (`PLAYGRID_MONITORING_SIMULATOR_ENABLED=false`) unless explicitly demonstrating labelled synthetic events.
- [ ] Sideload [PlayGrid-pilot-arm64-profile.apk](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/build/deliverables/PlayGrid-pilot-arm64-profile.apk) on **2+ physical Android phones** (incl. a 3–4 GB RAM handset) and verify real GPS check-in, permissions denial, background/foreground reconnect, and scrolling.
- [ ] Confirm DPDP/privacy policy, VenueGuard signage notice, and direct-UPI non-escrow terms with pilot venue owners before accepting real bookings.
- [ ] Add `Origin`/`Referer` verification on cookie `/auth/refresh` & `/logout` (`DEF-014`) before opening signup beyond the invite-only cohort.
- [ ] Confirm stakeholder sign-off on `AUTH-008` (account deletion), `SCENARIO_15` (same-opponent Elo cap), and mobile parity scope.
