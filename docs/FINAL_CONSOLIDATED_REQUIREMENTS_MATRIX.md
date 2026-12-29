# PlayGrid Final Consolidated Requirements Matrix

**Date:** 2026-12-29

Status key: **VERIFIED** (implemented + executed/tested), **PARTIAL** (minor caveat documented), **MISSING** (external/source unavailable).

| Area | Requirement | Implementation (Backend / Web / Mobile) | Verification Evidence | Status |
|---|---|---|---|---|
| **Auth & Security** | JWT + refresh rotation, RBAC, rate limits, `prod` fail-fast secrets | `AuthService`, `SecurityConfig`, `RateLimitFilter`, `application-prod.yml` | `PlayGridIntegrationTest`, unauth `401` probes, secret scan `0` hits | **VERIFIED** |
| **Sports Model** | Real sport names (Cricket, Football, Tennis, Badminton, Table Tennis, etc.), configurable side sizes | `V17`, `SportFormatRepository`, `Play` flow | `playgrid2.spec.ts`, `setup_test.dart` | **VERIFIED** |
| **Teams & Roles** | Max `3` permanent teams/player; guest excluded; admin + 2 co-admins + 2 captains; auto squad chat | `V16`, `TeamService`, `teams/page.tsx`, `club.dart` | `PlayGridIntegrationTest`, `playgrid2.spec.ts` | **VERIFIED** |
| **Clubs & Subscriptions** | Free/Pro/Elite/Club (`11/16/25/120` unique players), downgrade never ejects | `ClubAndSubscriptionController`, `SubscriptionService`, `/clubs` | `PlayGridIntegrationTest`, `ReleaseCertificationIntegrationTest` | **VERIFIED** |
| **Venues & Bookings** | `[start, end)` half-open locking + MySQL overlap triggers; no double-booking | `BookingService`, triggers `trg_alloc_no_overlap_*` | `PlayGridIntegrationTest`, `overlap_alloc = 0` | **VERIFIED** |
| **Payments** | Direct UPI coordination, integer paise, no double counting (`₹1,600` vs `₹800`) | `PaymentService`, `/bookings` | `PlayGridIntegrationTest`, `smoke.spec.ts` | **VERIFIED** |
| **Open Contracts & Challenges** | Versioned negotiation, multi-match, recurring, no-show strikes distinct from played losses | `V17`, `ContractController`, `ChallengeController`, `/contracts`, `contracts.dart` | `ReleaseCertificationIntegrationTest`, `smoke.spec.ts` | **VERIFIED** |
| **Matchmaking & Matches** | Scored matchmaking (`Elo` + Haversine), QR check-in, independent captain scores, Elo replay | `MatchmakingController`, `MatchController`, `RankingService`, `/matches` | `MatchmakingBenchmarkTest`, `PlayGridIntegrationTest` | **VERIFIED** |
| **Social Engine** | `FOR_YOU/LATEST/FOLLOWING/SAVED/DISTRICT/STATE/NATIONAL/TEAM`, keyset pagination, blocks, EXIF-strip photos | `SocialController`, `FeedRanker`, `SportPhotos`, `/community` | `playgrid2.spec.ts`, `FeedRankerTest`, `417→8 ms` p50 | **VERIFIED** |
| **Messaging** | Direct, squad, group, official team chats (actor hidden), 8 wallpapers | `V16`, `MessagingController`, `/messages`, `messages.dart` | `playgrid2.spec.ts` | **VERIFIED** |
| **VenueGuard** | Venue-scoped RBAC, simulated labels, dedup/cooldown, `monitoring-agent` allowlist | `VenueGuardService`, `/owner/monitoring`, `monitoring-agent` | `TemporalRulesEngineTest` (3/3), `SourceAllowlistValidatorTest` (2/2) | **VERIFIED** |
| **UI/UX, Icons & Motion** | 5-dest nav, `76` SVG icons + `10` emblems, `<= 300ms` / `<= 340ms` motion, light/dark, `360px` | `Nav.tsx`, `icons.tsx`, `motion.tsx`, `motion.dart`, `globals.css` | `65` live usages across `15` files, `v5-*` screenshots, `0` overflow | **VERIFIED** |
| **Profile Customization** | 6 themes, 6 accents, 3 layouts, avatar/cover uploads, pinned post | `V19`, `PlayerController`, `/profile` | `v4-profile-*`, `v5-profile-completion-light.png` | **VERIFIED** |
| **Profile Completion Engine** | Backend-authoritative `10` fields = `100%`, max `200` coins, privacy-safe, deep links | `V20`, `RewardService`, `RewardController`, `/profile`, `/rewards`, `shell_screen.dart` | `RewardsAndRemindersIntegrationTest` (Scenarios A–J), `v5-*` screenshots | **VERIFIED** |
| **Completion Reminders** | `24h / 72h / 168h / 336h` max 4, stops post-100%, snooze/dismiss/disable/quiet hours/tz | `RewardService.processDueReminders`, `profile_reminder_log` | `reminderSchedule_*` controlled-clock test (MySQL) | **VERIFIED** |
| **Coins, XP & Cosmetics** | Non-monetary coins, XP levels `1–10`, `7` cosmetics, `FOR UPDATE` deadlock-free ledger, Elo isolated | `V20`, `RewardService`, `/rewards`, `shell_screen.dart` | `RewardsAndRemindersIntegrationTest` (5-way race: `1` ok, `4` `ALREADY_OWNED`), `0` violations | **VERIFIED** |
| **100 Beta Bot Seed** | Prompt referenced *"100 seeded beta bot accounts"* | Not present in repo (`DemoDataSeeder` creates `18` users; `AdversarialSimulationTest` uses `1,203` on `playgrid_sim_r2`) | Direct DB & repo audit | **MISSING SOURCE** (honestly documented) |
| **Physical Android Handset GPS** | Real-world satellite GPS geofence test on physical device | Emulator runs `x86_64`; `arm64` APK verified via build/size | Build PASS (`40,668,184` B) | **PARTIAL** (needs pilot device) |
