# PlayGrid Complete Functional Requirements Summary

This document summarizes functional module coverage cross-referenced with [FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md](FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md) and [FINAL_REQUIREMENTS_TRACEABILITY_MATRIX.md](FINAL_REQUIREMENTS_TRACEABILITY_MATRIX.md).

| ID | Module | Roles | Backend | Web | Android | Status |
|---|---|---|---|---|---|---|
| `AUTH-01` | Registration (`18+`), login, refresh rotation, logout, recovery | All | `AuthController` | `/login` | `login_screen.dart` | Implemented & verified |
| `PROF-01` | Profile edit, avatar/cover upload, visibility, themes (`V19`), pins | Player | `PlayerController` | `/profile` | `shell_screen.dart` | Implemented & verified |
| `COMP-01` | Backend-authoritative `10`-step profile completion (`100%`, `200` coins) | Player | `RewardService` | `/profile`, `/rewards` | `shell_screen.dart` | Implemented & verified |
| `REM-01` | Respectful reminders (`24h/3d/7d/14d`), quiet hours, snooze/dismiss/disable | Player | `RewardService` | `/rewards` | — (web prefs) | Implemented & verified |
| `RWD-01` | PlayGrid Coins, XP L1–L10, `7` cosmetics, immutable ledger | Player, Admin | `RewardController` | `/rewards` | `shell_screen.dart` (summary) | Implemented & verified |
| `SPORT-01` | Clean sport names + configurable formats (incl. Table Tennis) | All | `SportCatalogController` | `/play`, `/onboarding` | `setup.dart`, `games.dart` | Implemented & verified |
| `TEAM-01` | Teams, `3`-team limit, `ADMIN`/`CO_ADMIN`/`CAPTAIN`, auto squad chat | Player, Official | `TeamController` | `/teams` | `club.dart` | Implemented & verified |
| `CLUB-01` | Umbrella clubs, announcements, `120` unique-member limit | Club Admin | `ClubAndSubscriptionController` | `/clubs` | — (web full) | Implemented & verified |
| `SUB-01` | `FREE/PRO/ELITE/CLUB` capacity guards (simulated/manual activation) | Official | `SubscriptionService` | `/teams`, `/clubs` | — (web full) | Implemented & verified |
| `VEN-01` | Venue discovery, resources, blocks, staff, owner dashboard | All, Owner | `VenueController` | `/discover`, `/owner` | `explore.dart`, `review.dart` | Implemented & verified |
| `BOOK-01` | Quotes, `10`-min holds, overlap triggers, walk-ins, cancellations | Player, Owner | `BookingController` | `/bookings`, `/owner` | `review.dart` | Implemented & verified |
| `PAY-01` | Direct UPI coordination, `₹1,600/₹800` separation, disputes | Player, Owner | `PaymentController` | `/bookings` | — (web full) | Implemented & verified |
| `MATCH-01` | Play requests, scored matchmaking, open challenges | Team Official | `MatchmakingController`, `ChallengeController` | `/play`, `/challenges` | `games.dart` | Implemented & verified |
| `CONT-01` | Open contracts (7 types, versions, multi-match, no-show records) | Team Official | `ContractController` | `/contracts` | `contracts.dart` | Implemented & verified |
| `COURT-01` | Individual 1v1 / 2v2 Badminton, Tennis, Table Tennis | Player | `CourtController` | `/courts` | `games.dart` | Implemented & verified |
| `PREP-01` | Explicit lineup selection, GPS check-in, staff assist, readiness gate | Player, Official, Staff | `PreparationController` | `/matches` | `preparation.dart` | Implemented & verified (emulator) |
| `RES-01` | QR check-in, independent scores, disputes, Elo replay | Official, Mod | `MatchController`, `RankingService` | `/matches`, `/standings` | `preparation.dart` | Implemented & verified |
| `SOC-01` | `FOR_YOU/LATEST/FOLLOWING/SAVED/DISTRICT/STATE/NATIONAL/TEAM`, photos | Player | `SocialController` | `/community` | `community.dart` | Implemented & verified |
| `MSG-01` | Direct, squad, group, official team (actor hidden), venue chats, 8 wallpapers | Player, Official | `MessagingController` | `/messages` | `messages.dart` | Implemented & verified |
| `NOTIF-01` | In-app notifications, read/read-all, SSE stream | All | `NotificationController` | `/notifications` | `notifications_screen.dart` | Implemented & verified |
| `VG-01` | VenueGuard cameras, zones, rules, incidents, signed evidence, edge agent | Owner, Security | `VenueGuardController` + `monitoring-agent` | `/owner/monitoring` | `owner_monitoring_screen.dart` | Implemented & verified (simulated events) |
| `ADM-01` | Venue approvals, reports, dispute resolve, reward adjust, audit log | Admin, Mod | `AdminAndOwnerController`, `RewardController` | `/admin` | — (web only) | Implemented & verified |
| `GPS-HW` | Physical `arm64-v8a` handset satellite GPS validation | Player | `PreparationService` | — | `preparation.dart` | Partially verified (pending device) |
| `CHAMP-01` | District / State / National championship tournaments | Future | — | — | — | **Planned** (not implemented) |
