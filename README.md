# PlayGrid — Local Sports Ecosystem, Digital Match Agreements & Venue Operations

> **PlayGrid** is a unified sports ecosystem connecting individual players, recreational and competitive teams, captains, sports clubs, venue owners, and local communities. It replaces fragmented chat threads and informal turf arrangements with structured player discovery, team management, explainable opponent matchmaking, versioned Open Contracts, conflict-free venue booking, direct UPI expense coordination, GPS/QR attendance verification, competitive rankings, a sports community feed, profile rewards, and VenueGuard assistive safety monitoring.

**Repository:** `https://github.com/777yash77/MajProj.git` · **Initial Pilot Region:** Coimbatore district & Pollachi, Tamil Nadu, India · **Time & Money:** UTC storage (`IST` display), integer paise (`₹` / `INR`).

> **Important Scope & Honesty Notice:** PlayGrid currently uses **direct UPI / manual payment coordination** — it holds **no funds**, debits **no bank accounts**, charges **no booking commission**, and executes **no automated bank refunds**. **PlayGrid Coins** are non-monetary, non-transferable cosmetic rewards and never affect competitive Elo. **VenueGuard** is an assistive human-in-the-loop monitoring module with no facial recognition, re-identification, audio eavesdropping, or automated emergency calls.

---

## Start with a game

[Arena Signature status](PLAYGRID_REFINEMENT_STATUS.md) · [Verification matrix and evidence](PLAYGRID_QA_REPORT.md)

Open **Leaderboard** to choose the sport, district and season. Team competition is separate from your individual court record. Results are ranked on the server before search or tier filters. The first page holds 100 teams. Jump to your team even outside that page, then open nearby positions. State and national comparisons align competition dates and format. The five static tier emblems work in both color schemes. District history begins with migration V25.

On web, choose **Edit playing style** to pick a primary label and up to two additional labels. Save an empty selection to clear them. These are self-descriptions. The server alone assigns competitive achievements.

Under **Teams → Gallery**, a current team representative can add several photos to a named album. Choose members only or all signed-in players before upload. A failed upload keeps the remaining selection for retry. Select a thumbnail for a larger view, use the arrows or swipe, and close with Escape. Existing public gallery posts stay available separately. The view groups 48 recent photos per page.


**As a player**, register as an adult and choose sports, district, positions and availability. In Profile, use Customize & settings to preview the theme, control visibility and review privacy. Profile photos and covers go through the upload flow. Use Matches to see your membership history and mutually confirmed games. Achievements reads participation awards from the ledger. The Rewards checklist lists missing steps, one-time coins and XP. You can turn off profile reminders. Repeating edits cannot earn a claimed reward again.

Find a team through Discover or follow a local team in Community. Filter by sport and scope, bookmark a post or open a discussion without leaving your place. Use Messages for personal, squad or official conversations. When selected for a game, confirm your place and check in at the venue. If location fails, ask independent venue staff to check your presence. A substitute who never enters play should stay off the final report.

**As a captain or administrator**, start from a confirmed booking to post a challenge, or negotiate first under Contracts. Filter challenges by sport, district, IST day, size and availability. Choose an opponent, agree the exact slot, cost and rules, then submit a named lineup. In Match Centre, review both lists and the score before submitting. A disagreement pauses verification. Only system-assigned eligible ranked fixtures affect competitive rating.

**As a club manager**, create child teams for different sports and manage permanent rosters within the shared plan. Club administration and a team representative's permission to speak for that team are separate.

**As a venue owner**, review the calendar, holds, external blocks and direct payment claims. Confirm the booking independently of any opponent contribution. Grant staff only the access they need. In VenueGuard, review simulated or uncertain observations before recording an outcome.

**As a moderator or platform administrator**, review reports and disputed results. Both teams must first agree who played. An administrator role alone grants no raw camera access. Use only synthetic test data for the local pilot.

See [the current QA report](PLAYGRID_QA_REPORT.md) for measured results, migration notes, device coverage and release blockers. Older certification results below describe their original versions. Web has the most complete editing workflows. Flutter supports contract review, applications, selection, booking attachment, acceptance and Match Centre. Use the web client for publishing and revising contracts.

## Table of Contents

- [Part I — Product Overview](#part-i--product-overview)
  - [1. What PlayGrid Is](#1-what-playgrid-is)
  - [2. Real-World Problems & Solutions](#2-real-world-problems--solutions)
  - [3. Supported Sports & Match Configurations](#3-supported-sports--match-configurations)
- [Part II — Complete Player Experience (Arun's Journey)](#part-ii--complete-player-experience-aruns-journey)
  - [4. Registration & Onboarding](#4-registration--onboarding)
  - [5. Player Profile & Customization](#5-player-profile--customization)
  - [6. Profile Completion Percentage](#6-profile-completion-percentage)
  - [7. Profile Completion Reminders](#7-profile-completion-reminders)
  - [8. PlayGrid Coins, XP & Cosmetic Progression](#8-playgrid-coins-xp--cosmetic-progression)
  - [9. Home Screen & Five-Destination Navigation](#9-home-screen--five-destination-navigation)
  - [10. Discovering Players, Joining Teams & Creating a Team](#10-discovering-players-joining-teams--creating-a-team)
  - [11. Social Community Experience, Posts & Interactions](#11-social-community-experience-posts--interactions)
  - [12. Messaging & Official Team Identity](#12-messaging--official-team-identity)
- [Part III — Match Organization & Other User Perspectives](#part-iii--match-organization--other-user-perspectives)
  - [13. Matchmaking & Open Challenges](#13-matchmaking--open-challenges)
  - [14. Open Contracts Marketplace](#14-open-contracts-marketplace)
  - [15. Multi-Match Contracts & No-Show Policies](#15-multi-match-contracts--no-show-policies)
  - [16. Venue Discovery, Booking, Venue-First & Opponent-First](#16-venue-discovery-booking-venue-first--opponent-first)
  - [17. Direct Payment Coordination (`₹1,600` / `₹800`)](#17-direct-payment-coordination-1600--800)
  - [18. Lineup Selection, GPS Attendance & Match Centre](#18-lineup-selection-gps-attendance--match-centre)
  - [19. Match Results, Disputes, Rankings & Reputation](#19-match-results-disputes-rankings--reputation)
  - [20. Role Perspectives (Captain, Club Admin, Venue Owner, Platform Admin)](#20-role-perspectives)
- [Part IV — Additional Systems & Business Model](#part-iv--additional-systems--business-model)
  - [21. Subscription Plans](#21-subscription-plans)
  - [22. Notification Engine](#22-notification-engine)
  - [23. VenueGuard Assistive Monitoring](#23-venueguard-assistive-monitoring)
  - [24. Commercial Model](#24-commercial-model)
- [Part V — Complete Real-World Scenarios (A–J)](#part-v--complete-real-world-scenarios-aj)
- [Part VI — Technical Implementation](#part-vi--technical-implementation)
  - [25. System Architecture & Verified Stack](#25-system-architecture--verified-stack)
  - [26. Repository Structure](#26-repository-structure)
  - [27. Backend Architecture & Database Schema](#27-backend-architecture--database-schema)
  - [28. API Reference & State Machines](#28-api-reference--state-machines)
  - [29. Algorithms & Business Logic](#29-algorithms--business-logic)
  - [30. Security, Privacy, Design System & Animations](#30-security-privacy-design-system--animations)
  - [31. Screenshots & Performance Measurements](#31-screenshots--performance-measurements)
- [Part VII — Installation, Configuration, Testing & Deployment](#part-vii--installation-configuration-testing--deployment)
  - [32. Installation Guide & Environment Variables](#32-installation-guide--environment-variables)
  - [33. Testing Guide](#33-testing-guide)
  - [34. Troubleshooting & Deployment](#34-troubleshooting--deployment)
- [Part VIII — Verification, Limitations, Roadmap & Glossary](#part-viii--verification-limitations-roadmap--glossary)
  - [35. Functional Coverage & Latest Test Results](#35-functional-coverage--latest-test-results)
  - [36. Known Limitations & Future Roadmap](#36-known-limitations--future-roadmap)
  - [37. Glossary](#37-glossary)
- [Supporting Documentation Index](#supporting-documentation-index)

---

## Part I — Product Overview

### 1. What PlayGrid Is

PlayGrid brings every layer of local sports participation into a single modular platform backed by one authoritative Java Spring Boot API and MySQL database, accessible from both a Next.js web client and an Android-first Flutter app:

- **Not just a turf-booking app:** Booking a slot is only one step. PlayGrid links venues directly to open challenges, versioned Open Contracts, lineup selection, attendance verification, and result records.
- **Not just a social media app:** Community posts, highlights, and recruitment threads connect directly to verified teams, matches, open opportunities, and real discovery filters.
- **Not an informal group chat:** Every match term (date, venue, players per side, price, split, rules) is versioned and mutually accepted so changing terms invalidates outdated approvals automatically.

```mermaid
flowchart LR
    P["Individual Players"] --> PG["PlayGrid Platform (/api/v1)"]
    T["Teams & Captains"] --> PG
    C["Sports Clubs"] --> PG
    V["Venue Owners & Staff"] --> PG
    M["Moderators & Admins"] --> PG
    PG --> D["Discovery & Social Feed"]
    PG --> K["Challenges & Open Contracts"]
    PG --> B["Bookings & Direct UPI Ledger"]
    PG --> G["Lineups, GPS/QR Check-In & Results"]
    PG --> R["Elo Rankings, Coins & XP"]
    PG --> VG["VenueGuard Safety (Venue-Scoped)"]
```

### 2. Real-World Problems & Solutions

| Existing Problem | Traditional Approach | PlayGrid Solution | Practical Benefit |
|---|---|---|---|
| Finding reliable teammates | Asking friends or spamming group chats | Player discovery by sport, locality, skill, availability, *Looking for Team* & guest badges | Faster squad assembly without spam |
| Finding suitable opponents | Calling captains individually | Explainable matchmaking (`MatchmakingEngine`), Open Challenges, and Open Contracts | Balanced, nearby opponents with visible reliability |
| Unorganized chat threads | Scrolling through hundreds of messages | Structured Match Centre, Contract cards, and dedicated squad/official team chats | Decisions never get buried |
| Unclear match agreements | Verbal promises or edited chat texts | Versioned Open Contracts requiring dual acceptance of the exact same version | Zero "we didn't agree to that" disputes |
| Last-minute cancellations | Informal blame with no history | Venue-first booking preservation, replacement flow, and evidence-backed no-show records | Venues stay booked; reliability is auditable |
| Venue expense disputes | Screenshots lost in chat | Integer-paise obligation tracking separating venue receipt (`₹1,600`) from team share (`₹800`) | Clear reconciliation without double counting |
| Double-booked turf slots | Paper registers or phone calls | Transactional row locking + MySQL half-open `[start, end)` overlap triggers | Mathematically impossible double-bookings |
| Players failing to arrive | Waiting blindly at the turf | Explicit starter lineups + GPS geofence/QR check-in gate (`READY_TO_START`) | Matches start only with verified presence |
| Unverified match histories | Self-claimed screenshots | Dual-captain independent score submission + moderator dispute resolution | Credible player/team stats & Elo |
| Multi-format team clutter | Creating separate groups for 6v6/8v8/11v11 | One permanent team roster; match size chosen per fixture | Keep one identity & history across formats |
| Lack of local exposure | Word of mouth only | District, State, and National sports community feeds + public sports profiles | Local athletes and clubs get discovered |

### 3. Supported Sports & Match Configurations

Primary sports appear by their **actual names** — Cricket is simply **Cricket**, never split into separate primary sports like "6v6 Cricket" or "Box Cricket". Internal format codes remain strictly for database foreign-key compatibility.

| Sport | Code | Mode | Internal Format Code(s) | Default Side / Duration | Scoring Type | Draws Allowed | Ranked Eligible |
|---|---|---|---|---|---|---|---|
| **Football** | `FOOTBALL` | Team | `FOOTBALL_5V5` | 5 / 60 min | Goals | Yes | Yes |
| **Cricket** | `CRICKET` | Team | `CRICKET_BOX` | Configurable (e.g., 6v6, 8v8, 11v11) / 60+ min | Runs & Wickets | Yes | Configurable |
| **Volleyball** | `VOLLEYBALL` | Team | `VOLLEYBALL_6V6` | Configurable / 60 min | Sets & Points | No | Configurable |
| **Basketball** | `BASKETBALL` | Team | `BASKETBALL_5V5` | Configurable / 60 min | Points | No | Configurable |
| **Hockey** | `HOCKEY` | Team | `HOCKEY_6V6` | Configurable / 60 min | Goals | Configurable | Configurable |
| **Badminton** | `BADMINTON` | Individual / Doubles | `BADMINTON_SINGLES`, `BADMINTON_DOUBLES` | 1v1 or 2v2 / 45 min | Sets & Points | No | Yes |
| **Tennis** | `TENNIS` | Individual / Doubles | Sport catalog entry | 1v1 or 2v2 | Sets & Points | No | Configurable |
| **Table Tennis** | `TABLE_TENNIS` | Individual / Doubles | `TABLE_TENNIS_SINGLES`, `TABLE_TENNIS_DOUBLES` | 1v1 or 2v2 / 45–60 min | Sets & Points | No | Yes |

- **Roster vs. match size independence:** A single Cricket team with `16` permanent members can schedule an `8v8` match on Sunday and a `6v6` match next week simply by selecting the agreed number of starters and substitutes per fixture.
- **Individual sports without teams:** Badminton, Tennis, and Table Tennis players create Singles (`1v1`) or Doubles (`2v2`) court games on `/courts` without joining or creating a permanent team.

---

## Part II — Complete Player Experience (Arun's Journey)

To make PlayGrid easy to follow for a first-time reader, imagine **Arun**, an athlete from **Pollachi** who plays Cricket, Football, and Badminton.

### 4. Registration & Onboarding

1. **What Arun sees:** Opening PlayGrid (`http://localhost:3000` or the Android app) displays the public home screen with featured sports, nearby venues, and **Sign in**.
2. **Creating an account (`/login`):** Arun enters display name, email, password, district (defaults to Coimbatore if omitted), and checks the mandatory **18+ adult confirmation**. Optionally he can register as a venue owner.
3. **Behind the scenes (`POST /api/v1/auth/register`):**
   - Validates `adultConfirmed == true` (rejects otherwise with `400 ADULT_REQUIRED`) and checks email uniqueness (`409 EMAIL_TAKEN`).
   - Inserts `users` (with hashed password and generated `PG-PXXXX` public player ID), `user_roles` (`PLAYER`), and `player_profiles` (default district, sport, and `INTERMEDIATE` experience band).
   - Records `USER_REGISTERED` in `audit_events`.
   - Issues a `15`-minute (`900s`) JWT access token and a `7`-day (`604800s`) rotating refresh token (`HttpOnly` cookie on web; `flutter_secure_storage` on Android).
4. **Personalizing preferences (`/onboarding`):** Arun selects Cricket, Football, and Badminton, chooses Pollachi as his district, sets his discovery radius, and picks his primary goal (join a team, create a team, or find court partners). Saved via `PUT /api/v1/me/preferences` into `player_preferences` and `sport_preferences`.
5. **Failure handling:** Duplicate email, weak/missing fields, or network failure shows a plain-language message without clearing valid form inputs. Returning users sign in via `POST /api/v1/auth/login` (rate-limited at `20/min`), or recover access via `/auth/recovery/request` and `/confirm`.

```mermaid
flowchart TD
    A["Open PlayGrid (Web / Android)"] --> B["Sign in or Register (18+)"]
    B --> C{"Valid & Unique Email?"}
    C -- No --> D["Inline Plain Error (400/409)"]
    D --> B
    C -- Yes --> E["Create users + user_roles + player_profiles"]
    E --> F["Issue 15m JWT + 7d Rotating Refresh Token"]
    F --> G["Onboarding: Sports, District, Radius, Goal"]
    G --> H["Save player_preferences + sport_preferences"]
    H --> I["Personalized Home Screen"]
```

### 5. Player Profile & Customization

Arun opens **Profile (`/profile`)** to build his sports identity (`PUT /api/v1/me/profile`). Six tabs organize his résumé: **Overview**, **Posts**, **Teams**, **Matches**, **Achievements**, and **Customize & settings**.

| Category | Implemented Fields | Storage / Validation |
|---|---|---|
| **Identity** | Display name, unique username (`^[a-z0-9_]{3,32}$`), bio (max `500` chars), jersey number (`0–99`), preferred foot/hand | `users`, `player_profiles` (`uq_player_username`) |
| **Images** | Avatar (`PUT/DELETE /me/profile/photo`), Cover banner (`PUT/DELETE /me/profile/cover`) | Compressed, **EXIF-stripped JPEG** server-side (`<= 10 MB`) |
| **Sports & Status** | Preferred sports, playing positions, skill band (`BEGINNER`, `INTERMEDIATE`, `COMPETITIVE`, `SEMI_PRO`), regular availability, temporary status (e.g., *Available This Weekend*), *Open to recruitment*, *Looking for Team* badge, *Available as temporary guest* | `player_profiles` |
| **Appearance (`V19`)** | **6 Themes:** `CLASSIC`, `STADIUM`, `MIDNIGHT`, `MINIMAL`, `COMPETITIVE`, `COMMUNITY` · **6 Accents:** `PITCH_GREEN`, `ELECTRIC_LIME`, `ROYAL_BLUE`, `CRIMSON`, `AMBER`, `SLATE` · **3 Layouts:** `BALANCED`, `COMPACT`, `SHOWCASE` · **Pinned Post** | Live preview before save; persisted in `player_profiles` |
| **Privacy** | Profile visibility (`PUBLIC`, `PLAYERS_ONLY`, `PRIVATE`), Allow direct messages, Show verified stats publicly | Never requires exact address, phone, gov ID, or social links |
| **Public Record** | Verified appearances, guest games, wins, draws, losses, win rate, earned emblems (`RankEmblem`) | Computed strictly from verified matches; never manually editable |

Changes save to MySQL and immediately reflect across both web and Android after refresh/reload. Unsaved edits show an **Unsaved changes** pill.

### 6. Profile Completion Percentage

Completion is calculated **solely on the backend** (`RewardService.evaluateProfileCompletion`). Frontend clients never calculate or submit authoritative percentages or coin awards.

| Profile Step | Code | Weight | Coin Reward | Eligibility Condition | Optional / Private OK? |
|---|---|---:|---:|---|---|
| Display name & username | `PROFILE_DISPLAY_USERNAME` | 10% | 10 | Non-blank `display_name` & `username` matching `^[a-z0-9_]{3,32}$` | Private profile OK |
| Profile photograph | `PROFILE_AVATAR` | 15% | 25 | Non-blank `avatar_url` | Optional, private OK |
| Player biography | `PROFILE_BIO` | 10% | 15 | `bio` length `>= 10` characters | Optional, private OK |
| Preferred sports | `PROFILE_SPORTS` | 15% | 20 | Non-blank `sports_csv` | Private profile OK |
| District or locality | `PROFILE_LOCALITY` | 10% | 10 | `district_id IS NOT NULL` or `search_opt_in_area` | Approximate only |
| Position or playing style | `PROFILE_POSITION` | 10% | 10 | `positions_csv` OR `preferred_hand_foot` (individual sports) | Optional, private OK |
| Skill level | `PROFILE_SKILL` | 10% | 10 | Non-blank `experience_band` | Private profile OK |
| Playing availability | `PROFILE_AVAILABILITY` | 10% | 20 | `availability_note` OR `temp_availability` | Optional, private OK |
| Cover photograph | `PROFILE_COVER` | 5% | 20 | Non-blank `cover_url` | Optional, private OK |
| Privacy preferences review | `PROFILE_PRIVACY_REVIEW` | 5% | 10 | `privacy_reviewed_at IS NOT NULL` | Encourages privacy |
| **100% Completion Bonus** | `PROFILE_COMPLETE_BONUS` | — | **50 (+100 XP)** | All 10 steps complete (`100%`) | Unlocks `PROFILE_COMPLETE` badge |
| **Total** | | **100%** | **200 coins** | **+100 XP (reaches Level 2)** | |

- **Note on registration defaults:** `AuthService.register` populates default district (`COIMBATORE`), default sport (`FOOTBALL`), and default skill band (`INTERMEDIATE`), so a fresh account begins below `100%` (around `35%`, with `40` coins worth of profile steps marked `Ready` until first profile evaluation awards them).
- **One-time guarantee:** Removing a field later lowers the displayed completion percentage, **never** takes back already-earned coins, and re-adding that field awards **0 extra coins** (`user_reward_claims` PK).
- **Direct deep-link actions:** Clicking **Complete profile** or any checklist row on `/rewards` jumps straight to `/profile?tab=EDIT&focus=<fieldAnchor>`. Reaching `100%` replaces the reminder card with a `100% Profile Complete` badge.

```mermaid
flowchart LR
    U["User Updates Profile / Uploads Photo / Reviews Privacy"] --> API["PUT /me/profile | /photo | /cover | POST /review-privacy"]
    API --> SVC["RewardService.evaluateProfileCompletion(userId, true)"]
    SVC --> CHK["Check 10 Weighted Fields = 100%"]
    CHK --> CLM{"Already in user_reward_claims?"}
    CLM -- Yes --> SKIP["0 Extra Coins Granted"]
    CLM -- No --> LOCK["lockWallet: SELECT ... FOR UPDATE"]
    LOCK --> PAY["Insert Claim + Append Ledger + Update Wallet"]
    PAY --> FULL{"Percentage == 100%?"}
    FULL -- Yes --> BON["Grant 50 Bonus Coins + 100 XP + Set completed_once = TRUE"]
    FULL -- No --> NXT["Return Next Missing Field Anchor"]
```

### 7. Profile Completion Reminders

Arun never gets daily spam. PlayGrid's scheduler (`RewardService.processDueReminders`) sends at most **4 respectful in-app reminders** (`notifications` category `PROFILE`) based on elapsed time since `users.created_at`:

- **Stage 1:** `24 hours` — suggests the next missing field and coins remaining.
- **Stage 2:** `72 hours` (`3 days`) — highlights completion percentage for local discovery.
- **Stage 3:** `168 hours` (`7 days`) — notes remaining PlayGrid Coins.
- **Stage 4:** `336 hours` (`14 days`) — final polite message; automatic reminders stop permanently.

```mermaid
flowchart TD
    S["Hourly Scheduler: processDueReminders(now)"] --> E["Enabled Account?"]
    E -- No --> X["Skip"]
    E -- Yes --> C["completed_once == FALSE & !dismissed & !disabled & sent < 4?"]
    C -- No --> X
    C -- Yes --> Z["Not Snoozed & Outside Quiet Hours (User Timezone)?"]
    Z -- No --> X
    Z -- Yes --> P{"Completion == 100%?"}
    P -- Yes --> STOP["Set completed_once = TRUE (Never Restarts)"]
    P -- No --> T{"Elapsed >= 24h / 72h / 168h / 336h?"}
    T -- No --> X
    T -- Yes --> L["INSERT IGNORE profile_reminder_log (UNIQUE user_id, stage)"]
    L --> N["Insert In-App Notification + Deep Link /profile?tab=EDIT&focus=..."]
```

- **User controls (`/rewards`):** **Remind me later (3d)** (snooze up to `336h`), **Dismiss**, **Disable all**, **IANA Timezone** (default `Asia/Kolkata`, invalid zones return HTTP `400 INVALID_TIMEZONE`), and **Quiet hours** (default `22:00–07:00`).
- **Push notifications:** Not active in the MVP (`PLAYGRID_FCM_ENABLED=false`). Delivery is in-app only.

### 8. PlayGrid Coins, XP & Cosmetic Progression

Three progression systems are kept **strictly independent**:
1. **PlayGrid Coins (`coin_balance`)** — non-monetary, non-transferable, cosmetic-only rewards.
2. **Experience Points (`xp_total` / `level`)** — account participation level (`1–10`).
3. **Competitive Rating (`teams.elo_rating`)** — derived solely from verified assigned ranked matches.

| Reward Event | Code | Category | Coins | XP | Repeatable? | Abuse Prevention |
|---|---|---|---:|---:|:---:|---|
| 10 Profile Steps (see §6) | `PROFILE_*` | PROFILE | 150 | 0 | No (1×) | `user_reward_claims` PK |
| 100% Profile Bonus | `PROFILE_COMPLETE_BONUS` | PROFILE | 50 | 100 | No (1×) | `user_reward_claims` PK |
| First Community Post | `FIRST_POST` | PARTICIPATION | 10 | 20 | No (1×) | `SocialController` + PK |
| First Permanent Team | `FIRST_TEAM` | PARTICIPATION | 20 | 30 | No (1×) | `TeamService` + PK |
| First Verified Match | `FIRST_VERIFIED_MATCH` | PARTICIPATION | 30 | 25 | No (1×) | Permanent non-guest only |
| Five Verified Matches | `FIVE_VERIFIED_MATCHES` | PARTICIPATION | 50 | 50 | No (1×) | `appearances >= 5` + PK |
| Ten Verified Matches | `TEN_VERIFIED_MATCHES` | PARTICIPATION | 100 | 100 | No (1×) | `appearances >= 10` + PK |
| First Sportsmanship Badge | `FIRST_SPORTSMANSHIP` | ACHIEVEMENT | 25 | 40 | No (1×) | Catalog seeded (`V20`) |
| First Individual Match | `FIRST_INDIVIDUAL_MATCH` | PARTICIPATION | 30 | 25 | No (1×) | Catalog seeded (`V20`) |

**XP Level Thresholds (`xp_level_thresholds`):** `L1: 0`, `L2: 100`, `L3: 250`, `L4: 500`, `L5: 850`, `L6: 1300`, `L7: 1900`, `L8: 2650`, `L9: 3550`, `L10: 4600`.

**Cosmetic Personalization Shop (`cosmetic_items`):**

| Item Code | Name | Type | Cost (Coins) |
|---|---|---|---:|
| `ACCENT_CLASSIC` | Classic profile accent | `ACCENT` | 50 |
| `THEME_STADIUM` | Stadium profile theme | `THEME` | 75 |
| `THEME_MIDNIGHT` | Midnight profile theme | `THEME` | 100 |
| `FRAME_AVATAR` | Custom avatar frame | `AVATAR_FRAME` | 100 |
| `FRAME_ACHIEVEMENT` | Animated achievement frame | `ACHIEVEMENT_FRAME` | 150 |
| `COVER_COLLECTION` | Sports cover collection | `COVER_COLLECTION` | 150 |
| `HEADER_SPECIAL` | Special profile header style | `HEADER_STYLE` | 200 |

```mermaid
sequenceDiagram
    actor Arun
    participant UI as "/rewards UI"
    participant API as "RewardController"
    participant DB as "MySQL (InnoDB)"
    Arun->>UI: Click Unlock -> Confirm unlock
    UI->>API: POST /rewards/cosmetics/{code}/redeem (idempotencyKey)
    API->>DB: lockWallet: SELECT coin_balance FROM user_reward_wallets FOR UPDATE
    alt Already owned
        DB-->>API: Row exists in user_cosmetics
        API-->>UI: 409 ALREADY_OWNED
    else Balance < Cost
        API-->>UI: 409 INSUFFICIENT_COINS
    else Sufficient balance
        API->>DB: UPDATE wallet (-cost), INSERT user_cosmetics, INSERT reward_transactions (REDEEM)
        DB-->>API: Committed (CHECK balance >= 0)
        API-->>UI: 200 OK (equipped: true, coinBalance)
    end
```

```mermaid
flowchart LR
    EV["Domain Event (Profile / Post / Team / Match)"] --> LW["lockWallet (Direct FOR UPDATE)"]
    LW --> IDEM{"idempotency_key or claim PK exists?"}
    IDEM -- Yes --> NOOP["Skip (Zero Duplicate Grant)"]
    IDEM -- No --> INS["INSERT user_reward_claims + UPDATE wallet + INSERT reward_transactions"]
    INS --> AUD["Immutable Append-Only Ledger (Reversals use REVERSAL/ADJUST)"]
```

### 9. Home Screen & Five-Destination Navigation

PlayGrid uses a unified **5-destination navigation** on both desktop header/mobile dock (web) and bottom `NavigationBar` (Android):

| Destination | Route (Web) | Connected Pages & Actions |
|---|---|---|
| **Home** | `/` | Personalized greeting, sports highlights, venue preview, open contracts summary, quick actions, community shortcut |
| **Explore** | `/discover` | Venues, Find Players (`/find`), Teams (`/teams`), Clubs (`/clubs`), Rankings (`/standings`) |
| **Play** | `/play` | Match requests, Open Challenges (`/challenges`), Open Contracts (`/contracts`), Court Sports (`/courts`), Matches & Check-In (`/matches`), Bookings & Payments (`/bookings`) |
| **Messages** | `/messages` | Direct chats, auto squad chats, custom groups, official team chats, venue booking threads |
| **Profile** | `/profile` | Sports résumé, customization, Rewards & Coins (`/rewards`), Notifications (`/notifications`), Sport Preferences (`/onboarding`) |

Contextual role links (`/owner`, `/owner/monitoring`, `/admin`) appear only to authorized venue owners, staff, security, moderators, or platform admins.

### 10. Discovering Players, Joining Teams & Creating a Team

- **Finding players (`/find`, `GET /api/v1/players`):** Filter by sport, search text, *Looking for Team*, temporary guest availability, and recruitment opt-in. Privacy settings (`PRIVATE` / `PLAYERS_ONLY`) and bidirectional blocks (`user_blocks`) are enforced server-side.
- **Joining a team (`/teams`):** Browse recruiting teams (`GET /api/v1/discovery/teams`), inspect team profile/reliability/roster, submit an application (`POST /api/v1/teams/{id}/applications`), or accept an invitation (`POST /api/v1/teams/invitations/{id}/respond`).
  - **3-Team Limit:** A player can hold at most **3 active permanent teams** across all sports. **Temporary guest** appearances do **not** count toward this limit.
  - **Subscription Cap Check:** Accepting an invite verifies the team/club still has available roster slots (`FREE: 11`, `PRO: 16`, `ELITE: 25`, `CLUB: 120` unique club members).
- **Creating a team (`POST /api/v1/teams`):** Choose name, sport, bio, logo/cover, and visibility. Creator becomes primary **Admin** (`ADMIN`), and PlayGrid **automatically creates a team squad group chat**. Leadership allows `1` `ADMIN`, up to **`2` `CO_ADMIN`**, and up to **`2` `CAPTAIN`** slots.

```mermaid
flowchart TD
    A["Arun Explores /find or /teams"] --> B["Filter: Sport, District, Looking For Team, Recruiting"]
    B --> C["Open Team Profile & Check Reliability / Open Slots"]
    C --> D["Apply to Team (or Receive Invite)"]
    D --> E{"Team Admin/Captain Approves?"}
    E -- No --> F["Application Rejected / Withdrawn"]
    E -- Yes --> G{"Permanent Teams < 3 & Plan Cap OK?"}
    G -- No --> H["409 Conflict (Cap Reached — Guest Optional)"]
    G -- Yes --> I["Create ACTIVE team_memberships"]
    I --> J["Auto-Join Squad Chat + Grant FIRST_TEAM (+20c / +30 XP)"]
```

### 11. Social Community Experience, Posts & Interactions

Community (`/community`) provides **7 public/personal feeds** plus a private **Team** feed:

| Feed | Selection Rule | Ordering |
|---|---|---|
| **For you** | Public posts filtered by blocks/reports | Single `<= 20`-row keyset page reordered by `FeedRanker` (sport interest, following, district/state, activity, prior engagement, diversity penalties) |
| **Latest** | All visible `DISTRICT`, `STATE`, `NATIONAL` posts | Strict reverse chronological (`created_at DESC, id DESC`) |
| **Following** | Posts from followed players, teams, or clubs (`social_follows`) | Reverse chronological |
| **District** | `audience = 'DISTRICT'` matching viewer's district | Reverse chronological |
| **State** | `audience = 'STATE'` matching viewer's state (`TN`) | Reverse chronological |
| **National** | `audience = 'NATIONAL'` | Reverse chronological |
| **Saved** | Bookmarked posts (`post_bookmarks`) | Reverse chronological |
| **Team** *(private)* | `audience = 'TEAM'` (`teamService.isPermanentActiveMember` enforced) | Reverse chronological |

- **Post types:** Updates, recruitment listings, highlights, invitations, results, announcements (with optional **EXIF-stripped JPEG photo** uploaded to `public_sport_photos`). Author can be personal, team (officials only), or club (club admins only).
- **Interactions:** Like/unlike (`post_reactions`, deduped by PK), comment/reply (`post_comments`), bookmark (`post_bookmarks`), follow/unfollow (`social_follows`), share link, report (`content_reports`), and bidirectional block (`user_blocks`).
- **UX polish:** Optimistic heart-burst (`180ms`) and bookmark-pop (`160ms`), keyset cursor pagination prevents duplicate posts while scrolling, and inline composer retains draft text safely.

```mermaid
flowchart LR
    C["Compose Post (Text, Audience, Sport, Optional Photo)"] --> V{"Audience Check (TEAM / Official / Club)"}
    V -- Denied --> E["403 Forbidden"]
    V -- OK --> P["Insert posts Row + Compress/Strip EXIF Photo"]
    P --> R["Trigger FIRST_POST (+10c / +20 XP once)"]
    R --> F["Visible in Matching Feeds"]
```

```mermaid
flowchart TD
    Q["GET /api/v1/posts?audience=FOR_YOU&before=cursor"] --> I["Inner Subquery: Filter Blocks/Reports/Audience"]
    I --> L["ORDER BY created_at DESC, id DESC LIMIT 20"]
    L --> E["Enrich ONLY <= 20 Rows (Likes, Comments, Saved, Follows, Photo)"]
    E --> K{"audience == FOR_YOU?"}
    K -- Yes --> RK["FeedRanker Scores & Penalizes Repeated Author/Sport"]
    K -- No --> OUT["Return Page + Next Keyset Cursor"]
    RK --> OUT
```

### 12. Messaging & Official Team Identity

Messaging (`/messages`, `MessagingController`) supports:
- **Player-to-player direct chats** (respects `allowDirectChat` and blocks).
- **Team squad group chats** (auto-created when a team is created; membership stays synced).
- **Custom group chats** (`+ New group` dialog, member management, preferences).
- **Official team-to-team chats** — messages sent in official mode show **only the team identity** to recipients; individual administrator names stay protected. Removed admins **immediately lose** official messaging access.
- **Venue booking threads** (`/conversations/venue/{booking}`, deduplicated per booking).
- **Experience:** `8` chat wallpapers, image attachments (server-verified JPEG), mute/unmute, search conversations, read state, and live updates.

```mermaid
flowchart LR
    A["Sender (Player / Team Official)"] --> M{"Official Team Mode?"}
    M -- Yes --> AUTH{"Current ADMIN / CO_ADMIN / CAPTAIN?"}
    AUTH -- No --> DENY["403 Forbidden (Revoked Immediately)"]
    AUTH -- Yes --> MASK["Store sender_user_id Internally; Expose ONLY Team Identity"]
    M -- No --> NORM["Show Personal Display Name"]
    MASK --> CH["Deliver to conversation_members + Notification"]
    NORM --> CH
```

---

## Part III — Match Organization & Other User Perspectives

### 13. Matchmaking & Open Challenges

- **Play requests (`/play`):** Players/captains submit sport, players per side, time window, and style. `MatchmakingEngine` scores eligible teams deterministically (`0.50` Elo similarity + `0.20` distance + `0.20` time overlap + `0.10` new-opponent diversity) with transparent labels.
- **Open Challenges (`/challenges`):** Lightweight discovery before binding agreement — publish a challenge, collect applications (`challenge_applications`), accept one opponent (`POST /challenges/{id}/applications/{appId}/accept` with conflict checks), or fall back to private practice (`private-fallback`).

```mermaid
stateDiagram-v2
    [*] --> OPEN: Captain publishes challenge
    OPEN --> MATCHED: Select one compatible opponent
    OPEN --> PRIVATE_FALLBACK: No opponent found (keep venue)
    OPEN --> EXPIRED: Time window passed
    MATCHED --> [*]
    PRIVATE_FALLBACK --> [*]
    EXPIRED --> [*]
```

A booked challenge creates a draft match on selection. The host must keep the agreed size and send rules for opponent approval before selecting lineups. A listing without a booking cannot immediately open Match Centre. Challenge applications are visible to the host and their submitter. The API accepts sportFormatId, districtId, players, status, after, before and maxSharePaise. The web date filter uses midnight-to-midnight IST with an exclusive upper bound.

### 14. Open Contracts Marketplace

An **Open Contract** (`/contracts`, `ContractController`) is a versioned sports agreement between two sides. **Both parties must accept the exact same version number**. Acceptance records product acknowledgments only.

**7 Implemented Contract Types:** `SINGLE_MATCH`, `MULTI_MATCH`, `RECURRING_FRIENDLY`, `COMPETITIVE_SERIES`, `INDIVIDUAL_SPORT`, `VENUE_FIRST`, `OPPONENT_FIRST`.

**Detailed Cricket `8v8` Negotiation Example:**
1. Team A (Pollachi Strikers, `16` roster members) publishes a `SINGLE_MATCH` Cricket contract: `8` players/side, Sunday `07:00–09:00 IST`, `₹1,600` venue budget, `50/50` split (`version 1`).
2. Team B (Kovai Challengers) applies; Team A selects Team B (`POST /contracts/{id}/applications/{appId}/select`).
3. Team B accepts? No — Team B asks to shift to `08:00–10:00 IST`. Team A calls `POST /contracts/{id}/revise`, creating **`version 2`**.
4. **Any acceptance of `version 1` is automatically invalidated** — Team A and Team B must both explicitly call `POST /contracts/{id}/accept` on `version 2`.
5. If Team C tried accepting the same contract simultaneously, row locking guarantees only one selected opponent proceeds.
6. Linking a new confirmed booking with `POST /contracts/{id}/confirm-venue` creates another version. Each side must accept it again. A team contract then links its first scheduled game to Match Centre. Later series slots and individual court games need separate coordination.

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Save draft
    DRAFT --> OPEN: Publish
    [*] --> OPEN: Publish immediately
    OPEN --> NEGOTIATING: Counteroffer submitted
    OPEN --> AWAITING_ACCEPTANCE: Select opponent
    NEGOTIATING --> AWAITING_ACCEPTANCE: Select opponent
    AWAITING_ACCEPTANCE --> AWAITING_ACCEPTANCE: Revise or attach slot and reset approvals
    AWAITING_ACCEPTANCE --> AWAITING_VENUE_CONFIRMATION: Both accept without a slot
    AWAITING_VENUE_CONFIRMATION --> AWAITING_ACCEPTANCE: Attach booking and increment version
    AWAITING_ACCEPTANCE --> CONFIRMED: Both accept same booked version
    CONFIRMED --> ACTIVE: Linked match starts
    ACTIVE --> DISPUTED: Reports disagree
    ACTIVE --> COMPLETED: All fixtures resolved
    OPEN --> CANCELLED: Organizer cancels
    NEGOTIATING --> CANCELLED: Party withdraws
    CONFIRMED --> CANCELLED: Cancelled before completion
    OPEN --> EXPIRED: Expiry date elapsed
```

### 15. Multi-Match Contracts & No-Show Policies

A **5-match contract** (`MULTI_MATCH` / `COMPETITIVE_SERIES`) creates `5` independent `contract_fixtures` rows (`SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `DISPUTED`).

- Cancelling, rescheduling, or disputing **Fixture #3** leaves Fixtures #1, #2, #4, and #5 untouched.
- **No-show records:** Reported per fixture (`POST /contracts/{id}/fixtures/{cfId}/no-show`) and reviewed/resolved explicitly (`POST /contracts/{id}/no-show/{nsId}/resolve`).
- **Series administrative loss (`SeriesController`):** In a versioned series agreement, `2` unreversed verified no-show strikes trigger `1` `administrative_losses` row — stored **separately** from played losses (`verified_team_stats.admin_losses`). Disputed absences require moderator/admin resolution; nothing silently manipulates Elo.

```mermaid
flowchart LR
    C["5-Match Contract (ACTIVE)"] --> F1["Fixture 1: COMPLETED"]
    C --> F2["Fixture 2: COMPLETED"]
    C --> F3["Fixture 3: CANCELLED (Independent)"]
    C --> F4["Fixture 4: RESCHEDULED"]
    C --> F5["Fixture 5: SCHEDULED / No-Show Review"]
```

### 16. Venue Discovery, Booking, Venue-First & Opponent-First

A **Venue** contains one or more individually bookable **Resources** (turfs, pitches, courts), each with supported sport formats, player capacity, operating hours, and price rules.

- **Booking holds:** `POST /bookings/quotes` computes integer-paise price quotes; `POST /bookings/holds` reserves `[start, end)` for **`10` minutes** (`expiry-check-interval-ms: 15000`).
- **Double-booking prevention (3 layers):** Transactional `resources ... FOR UPDATE` row lock + explicit pre-insert overlap query + MySQL `BEFORE INSERT` / `BEFORE UPDATE` triggers (`trg_alloc_no_overlap_ins`, `trg_alloc_no_overlap_upd`) covering `HOLD`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `MANUAL_BLOCK`, and `MAINTENANCE`.

```mermaid
stateDiagram-v2
    [*] --> HOLD: Hold slot (10 min TTL)
    HOLD --> EXPIRED: Hold TTL elapsed
    HOLD --> AWAITING_CONFIRMATION: Direct UPI payment claim submitted
    AWAITING_CONFIRMATION --> CONFIRMED: Owner/staff confirms
    HOLD --> CONFIRMED: Owner walk-in / direct confirm
    CONFIRMED --> CANCELLED: Authorized cancellation (releases slot)
    HOLD --> CANCELLED: Released early
```

```mermaid
flowchart LR
    V1["1. Discover Venue & Resource"] --> V2["2. Confirm Slot Booking"]
    V2 --> V3["3. Publish VENUE_FIRST Contract / Challenge"]
    V3 --> V4{"Opponent Found?"}
    V4 -- Yes --> V5["4. Agree Split, Lineup & Play"]
    V4 -- No / Withdrew --> V6["Booking Preserved (Practice or Find Replacement)"]
```

```mermaid
flowchart LR
    O1["1. Discover Opponent / Open Challenge"] --> O2["2. Negotiate OPPONENT_FIRST Contract"]
    O2 --> O3["3. Search Available Venues & Book Slot"]
    O3 --> O4["4. Link Confirmed Booking -> Lineup & Play"]
```

### 17. Direct Payment Coordination (`₹1,600` / `₹800`)

Example: A 2-hour turf slot costs **`₹1,600`** (`160000` paise). Team A pays the venue `₹1,600`, and Team B agrees to reimburse Team A **`₹800`** (`80000` paise).

```mermaid
sequenceDiagram
    actor TeamA
    actor TeamB
    actor VenueOwner
    participant API as "PaymentService"
    Note over API: Separate Obligations: Venue ₹1,600 (160000p) & Team Share ₹800 (80000p)
    TeamA->>VenueOwner: Pays ₹1,600 directly via UPI (outside PlayGrid)
    TeamA->>API: Submit Payment Claim (UPI ref) -> CLAIMED
    VenueOwner->>API: Acknowledge Receipt -> ACKNOWLEDGED
    TeamB->>TeamA: Reimburses ₹800 directly via UPI
    TeamB->>API: Submit Share Claim -> CLAIMED
    alt Team A confirms
        TeamA->>API: Acknowledge -> ACKNOWLEDGED (Zero double counting!)
    else Team A denies
        TeamA->>API: Reject -> DISPUTED (claimed_paise decremented; resubmission allowed)
    end
```

PlayGrid clearly distinguishes a **payment claim**, a **recipient acknowledgment**, and **manual refund notes** — it never acts as a bank, escrow, or payment gateway.

### 18. Lineup Selection, GPS Attendance & Match Centre

- **Lineup selection (`PUT /preparation/{id}/lineup`):** Both captains explicitly pick the agreed `players_per_side` starters (plus allowed substitutes) from their larger permanent rosters — e.g., `8` from a `16`-player squad and `8` from a `14`-player squad. Sorted `users FOR UPDATE` locks prevent a player from being double-booked into overlapping fixtures or court games.
- **GPS Attendance (`POST /preparation/{id}/gps` — exact thresholds from `PreparationService.java`):**
  - Check-in window: **`30 min` before kickoff to `15 min` after kickoff** (and before `end_at`).
  - Geofence radius (`venues.geofence_metres`): **`25–500 m`** (venue-owner configurable).
  - Accuracy threshold: `0 < accuracy <= min(50 m, radius / 2)`.
  - Freshness window: `observedAt` must be within `[now - 45s, now + 5s]`.
  - Containment: `Haversine(player, venue) + accuracy <= radius`.
  - **Example (`7/8` checked in):** If Team A has `7` of `8` starters checked in and Team B has `8/8`, the match stays `AWAITING_CHECK_IN` and **cannot start**. Once the 8th starter checks in (or independent venue staff verifies via `POST /preparation/{id}/assist`), status advances to `READY_TO_START`.
  - *Honesty note:* Device GPS alone can be spoofed on rooted phones; PlayGrid combines freshness, accuracy bounds, geofencing, and independent staff verification (never allowing a team's own admin to self-verify!).

```mermaid
flowchart LR
    R1["Roster (e.g., 16 Members)"] --> L1["Select Exact Starters (8) + Allowed Subs"]
    L1 --> V1{"Active Permanent Member & No Conflict?"}
    V1 -- No --> ERR["409 Conflict (Overlap / Duplicate / Unavailable)"]
    V1 -- Yes --> S1["Save fixture_lineups + Notify Players"]
    S1 --> C1["Players Confirm Availability (CONFIRMED)"]
```

```mermaid
flowchart TD
    G1["Player Taps Check In ([-30m, +15m] Window)"] --> G2["Read Device GPS (lat, lon, accuracy, observedAt)"]
    G2 --> G3{"accuracy <= min(50, r/2) & fresh <= 45s?"}
    G3 -- No --> F["Reject: Stale/Inaccurate -> Retry Outdoors or Staff Assist"]
    G3 -- Yes --> G4{"distance + accuracy <= geofence_metres?"}
    G4 -- No --> F
    G4 -- Yes --> OK["Insert fixture_attendance (GPS)"]
    OK --> RDY{"All Starters on BOTH Teams Verified?"}
    RDY -- No --> WAIT["Stay AWAITING_CHECK_IN (e.g. 7/8)"]
    RDY -- Yes --> GO["Transition READY_TO_START"]
```

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Home configures match
    DRAFT --> OPPONENT_CONFIRMED: Independent away admin approves
    OPPONENT_CONFIRMED --> LINEUPS_CONFIRMED: Both lineups confirmed
    LINEUPS_CONFIRMED --> AWAITING_CHECK_IN: Check-in window opens (-30m)
    AWAITING_CHECK_IN --> READY_TO_START: All starters verified (both teams)
    READY_TO_START --> IN_PROGRESS: Admin starts match
    IN_PROGRESS --> RESULT_PENDING: First score submitted
    RESULT_PENDING --> VERIFIED: Same result and actual players
    RESULT_PENDING --> DISPUTED: Scores or player lists differ
    DISPUTED --> VERIFIED: Teams agree participants then moderator resolves
    DRAFT --> CANCELLED: Admin cancels
    AWAITING_CHECK_IN --> EXPIRED: Window closed (+15m)
```

### 19. Match Results, Disputes, Rankings & Reputation

Use the actual UUIDs returned by the preparation endpoint under eligible. Send playedUserIds as an array with each player once. The server compares the sets independent of order. A repeated identical pending submission is safe. After verification, captains cannot submit again. Older QR fixtures also require attendance from both sides. Pre-V22 results already verified keep their historical basis.

A private profile is owner-only. A players-only profile requires authentication. Block checks apply to signed-in viewers, and hidden stats stay visible to their owner. Past team and club membership is owner-only. Public posts keep their own audience. Review the audience before sharing a public photograph.

Development operators can POST to /api/v1/dev/beta-community/seed using an administrator session in dev or test. Repeat the same batch to avoid duplicates. The production profile excludes this controller and the activity simulator. Synthetic accounts carry the Beta Bot User label. They cannot sign in or refresh a session.

- **Result submission (`POST /fixtures/{id}/scores`):** Each independent representative submits home and away scores plus `playedUserIds` for both teams. Include actual substitutes, omit unused bench players. Duplicate, absent or ineligible IDs fail. Matching reports verify once (`VERIFIED`), insert `result_revisions`, update `verified_player_stats`, grant eligible verified-match coins (`FIRST_VERIFIED_MATCH`, etc.), and trigger deterministic Elo replay for eligible ranked assigned games.
- **Disputes:** Different participant lists or scores move the fixture to `DISPUTED`, open a `result_disputes` row, and **block Elo updates** until teams reconcile any player-list differences with their original scores locked and a moderator resolves (`POST /fixtures/{id}/resolve`), creating a new revision and replaying Elo from seed `1200`.

```mermaid
flowchart LR
    S1["Captain A Submits Score"] --> RP["RESULT_PENDING"]
    S2["Captain B Submits Score"] --> CMP{"Scores and players identical?"}
    CMP -- Yes --> VER["VERIFIED -> Update Stats + Reward Hooks + Elo Replay"]
    CMP -- No --> DIS["DISPUTED -> Open result_disputes (Halt Elo)"]
    DIS --> MOD["Reconcile participants then moderator resolves"]
```

- **Competitive Elo & Leaderboards (`EloCalculator.java`, `RankingService.java`):**
  - Seed rating **`1200`**, `K = 24`, full chronological replay per rebuild.
  - `leaderboardScore = 0.60 × adjustedRecord + 0.20 × opponentStrengthPct + 0.10 × recentFiveScore + 0.10 × min(100, activityCoveragePct)`.
  - **Tiers (unrounded score):** **Bronze** `[0, 40)`, **Silver** `[40, 55)`, **Gold** `[55, 70)`, **Platinum** `[70, 85)`, **Diamond** `[85, 100]`.
  - Provisional below `5` verified assigned ranked games; championship eligibility threshold = `25` (district/state/national knockout championships are **planned future roadmap**).
  - **Friendlies, guest appearances, and self-reported games never alter Elo or official standings.**
- **Reputation & Badges:** Team badges (`ACTIVE_TEAM`: `>=4` verified games in 30 days; `HIGHLY_ACTIVE`: `>=8`; `RISING_FAST`: `+50` Elo over last 5 events), sportsmanship reviews (`POST /standings/reviews`), and reliability scores (`teams.reliability_score`).

### 20. Role Perspectives

| Role | Primary Workspace | Key Responsibilities | Dedicated Guide |
|---|---|---|---|
| **Team Admin / Co-Admin / Captain** | `/teams`, `/contracts`, `/matches`, `/messages` | `1` Admin, `<=2` Co-Admins, `<=2` Captains; branding, roster, recruitment, challenges/contracts, bookings, direct UPI claims, lineups, scores, official team chat | [TEAM_CAPTAIN_GUIDE.md](docs/TEAM_CAPTAIN_GUIDE.md) |
| **Club Administrator** | `/clubs` | Umbrella organization across multiple sports teams, club branding, shared announcements, unique `120`-member cap | [CLUB_ADMINISTRATOR_GUIDE.md](docs/CLUB_ADMINISTRATOR_GUIDE.md) |
| **Venue Owner & Staff** | `/owner`, `/owner/monitoring` | Venue/resource setup, pricing, maintenance blocks, booking confirm/walk-in, direct UPI verification, staff permissions, `25–500 m` geofence, independent assisted check-in, VenueGuard | [VENUE_OWNER_GUIDE.md](docs/VENUE_OWNER_GUIDE.md) |
| **Platform Admin & Moderator** | `/admin` | Venue approvals, report moderation, dispute resolution, ranking rebuilds, append-only reward adjustments, audit logs (**no** implicit raw CCTV access) | [PLATFORM_ADMINISTRATOR_GUIDE.md](docs/PLATFORM_ADMINISTRATOR_GUIDE.md) |

---

## Part IV — Additional Systems & Business Model

### 21. Subscription Plans

Verified directly from `V15__sport_catalog.sql` (`subscription_plans`):

| Plan Code | Name | Monthly Price | Capacity | Scope |
|---|---|---:|---:|---|
| `FREE` | Free Team | `₹0` (`0` paise) | `11` | Permanent members per team |
| `PRO` | Pro Team | `₹499` (`49900` paise) | `16` | Permanent members per team |
| `ELITE` | Elite Team | `₹1,499` (`149900` paise) | `25` | Permanent members per team |
| `CLUB` | Club Organisation | `₹2,999` (`299900` paise) | `120` | **Unique** active permanent members across child teams |

- Downgrades block new additions when over capacity; **never** silently eject existing members.
- Paid plans **never** influence Elo, standings, verification, or badges.
- Subscription plan changes in MVP are simulated/manual activations — no live payment gateway debit occurs.

### 22. Notification Engine

In-app notifications (`notifications`, `outbox_events`, SSE stream via `SseNotificationHub` capped at `5` connections/user) cover team invitations, recruitment, contract proposals/revisions/acceptance, bookings, payment acknowledgments, upcoming fixtures, lineup invitations, GPS check-in, results/disputes, messages, mentions, comments, and `PROFILE` completion reminders. Duplicate reminders are prevented by `UNIQUE(user_id, stage)`. External FCM push is disabled by default (`PLAYGRID_FCM_ENABLED=false`).

### 23. VenueGuard Assistive Monitoring

VenueGuard (`/owner/monitoring` + optional `monitoring-agent/`) provides venue-scoped camera registration, heartbeat tracking (`90s` offline threshold), configurable temporal rules (`60s` cooldown), incident acknowledgment/resolution, and short-lived signed evidence links (`300s` TTL).
- **Privacy & limitations:** Even `PLATFORM_ADMIN` cannot access raw CCTV media. `monitoring-agent` validates strict source allowlists and truthfully reports `DETECTOR_UNAVAILABLE` without unapproved CV models. Dev simulator endpoints are disabled in `prod`. See [VENUEGUARD_SAFETY_AND_LIMITATIONS.md](docs/VENUEGUARD_SAFETY_AND_LIMITATIONS.md).

### 24. Commercial Model

- **Current MVP model:** Direct UPI coordination (`0%` booking commission), configurable team/club SaaS plan tiers (`FREE`, `PRO`, `ELITE`, `CLUB` — simulated activation in MVP).
- **Future monetization possibilities (not yet live):** Venue management subscriptions, verified sponsor placements, local promotion, and organized district/state/national championships. No projected revenue is presented as earned revenue.

---

## Part V — Complete Real-World Scenarios (A–J)

| Scenario | User Experience & Backend Flow |
|---|---|
| **A. Player without a team** | Arun registers → completes profile (`200` coins, `100` XP / L2) → filters `/teams` → applies → Admin accepts (`<3` teams & cap OK) → auto-joins squad chat + `FIRST_TEAM` (`+20c / +30 XP`). |
| **B. Cricket captain `8v8`** | Publishes `SINGLE_MATCH` contract → rival applies → negotiates `v2` → both accept `v2` → links confirmed booking → both accept the new version → tracks `₹1,600/₹800` → selects `8/16` starters → `8/8` GPS check-in → match verified. |
| **C. Venue-first** | Books & confirms slot first → attaches to `VENUE_FIRST` contract → opponent fails to join → booking remains valid for practice or replacement. |
| **D. Five-match contract** | Creates `5` independent `contract_fixtures` → reschedules Fixture #4, cancels Fixture #3 → disputes no-show on Fixture #5 → Fixtures #1 & #2 stay `COMPLETED`. |
| **E. Individual Badminton** | Discovers partner via `/courts/players?sport=BADMINTON` → creates `1v1` game (no team needed) → checks in → records scores & verified court stats. |
| **F. Social community** | Follows Pollachi captains → publishes recruitment post (`FIRST_POST`, `+10c / +20 XP`) → replies to comments → bookmarks venue post. |
| **G. Club administrator** | Creates club → owns Cricket, Football & Volleyball teams → sends club announcement → unique members counted once toward `120` limit. |
| **H. Venue owner** | Registers turf → adds resources/blocks → receives hold → confirms booking → acknowledges UPI claim → reviews occupancy dashboard. |
| **I. Reward progression** | Completes profile (`200c`, `100 XP`, L2) → redeems `THEME_STADIUM` (`75c`, balance `125c`) → equips theme (`user_cosmetics`) → Elo unchanged (`0` impact). |
| **J. Unexpected cancellation** | Opponent withdraws pre-match → contract cancelled cleanly → confirmed venue booking preserved → host publishes replacement challenge. |

Detailed step-by-step backend traces live in [COMPLETE_WORKFLOW_REFERENCE.md](docs/COMPLETE_WORKFLOW_REFERENCE.md).

---

## Part VI — Technical Implementation

### 25. System Architecture & Verified Stack

All versions verified directly from `backend/pom.xml`, `web/package.json`, `mobile/pubspec.yaml`, and test runs:

| Layer | Technology & Verified Version |
|---|---|
| **Backend** | Java 21 target (`jdk20-compat` fallback verified on JDK `20.0.1`), Spring Boot **`3.5.16`**, Spring Security, Spring Data JPA, Flyway, Springdoc OpenAPI **`2.8.15`**, JJWT **`0.13.0`** |
| **Database** | MySQL `8.4` (`infra/docker-compose.yml`) / verified live on MySQL **`9.7.1`** (`InnoDB`, `utf8mb4_0900_ai_ci`, UTC session) |
| **Web Client** | Next.js **`15.5.31`** (App Router), React **`19.2.9`**, TypeScript **`5.8.3`**, Tailwind CSS **`4.3.5`**, Playwright **`1.66.1`** |
| **Mobile Client** | Flutter (`Dart >=3.3.0 <4.0.0`, tested with `3.50.4` / `3.14.4`), Riverpod **`^2.6.1`**, `go_router` **`^14.6.2`**, Dio **`^5.7.0`**, `flutter_secure_storage` **`^9.2.2`** |
| **Edge Worker** | `monitoring-agent/` (Java Maven worker, allowlist validator, truthful `DETECTOR_UNAVAILABLE`) |

```mermaid
flowchart TB
    WEB["Next.js 15 Web (:3000)"] --> API["Spring Boot 3.5.16 Modular Monolith (:8080 /api/v1)"]
    MOB["Flutter Android App (Riverpod + Dio)"] --> API
    AGENT["VenueGuard monitoring-agent"] --> API
    API --> SEC["JWT + Refresh Rotation + RateLimitFilter"]
    API --> DB[("MySQL 8.4 / 9.7.1 (V1–V26, Triggers)")]
    API --> FS["Local / Private Object Storage (EXIF-stripped Media)"]
    API --> SSE["SSE Notification Hub (Max 5/user)"]
    API --> JOBS["Scheduled Jobs (Hold Expiry, Check-In Advance, Outbox, Reminders)"]
```

### 26. Repository Structure

```text
MajProj/
├── backend/                  # Spring Boot modular monolith (com.playgrid.<feature>)
│   ├── src/main/java/com/playgrid/
│   │   ├── admin/ booking/ challenge/ club/ contract/ court/ discovery/
│   │   ├── identity/ match/ matchmaking/ messaging/ monitoring/ notification/
│   │   ├── payment/ ranking/ rewards/ series/ shared/ social/ sport/
│   │   ├── subscription/ team/ venue/
│   ├── src/main/resources/db/migration/   # Immutable Flyway V1–V26
│   └── src/test/java/com/playgrid/        # Unit + MySQL integration suites
├── web/                      # Next.js 15 App Router client
│   ├── src/app/              # 22 page routes (/, /discover, /play, /contracts, /rewards, ...)
│   ├── src/components/       # Nav, ui, icons.tsx (76 SVG), motion.tsx, Sports, Reservations
│   ├── src/lib/              # api.ts, auth.tsx, data.ts, plain.ts
│   └── tests/e2e/            # Playwright specs (playgrid2.spec.ts, smoke.spec.ts)
├── mobile/                   # Flutter Android-first client
│   ├── lib/core/             # api_client.dart, config.dart, live.dart, motion.dart, widgets.dart
│   └── lib/features/         # auth, home, notifications, onboarding, owner, play
├── monitoring-agent/         # Optional VenueGuard edge worker + allowlist tests
├── infra/                    # docker-compose.yml (MySQL 8.4 + optional MinIO)
├── scripts/                  # dev-start.ps1, reset-dev.ps1, api-examples.http
└── docs/                     # Complete technical specs, audits & release-evidence PNGs
```

### 27. Backend Architecture & Database Schema

Every backend feature separates `api/` (REST controllers & record DTOs), `application/` (`@Transactional` services), `domain/` (pure rules & calculators), and `persistence/` (Spring Data JPA repositories). Shared errors return RFC 9457 `ProblemDetail`.

[DATABASE_REFERENCE.md](docs/DATABASE_REFERENCE.md) describes the earlier schema. Apply Flyway through V26. V24 adds test vouchers, V25 adds style labels and rank history, and V26 stores team album images with separate thumbnails. Only dev or test outside prod may use simulated vouchers. No code changes a real price. V21 introduces development community markers, V22 records actual players and serializes ranking replay, and V23 adds challenge terms and fixture lookup indexes. V22 preserves prior appearances under the LEGACY source. Those records remain in historical aggregates and are excluded from mutually confirmed history. Fresh installs run all migrations in order. Never rerun modified old migrations.

Core entity relationships

```mermaid
erDiagram
    USERS ||--o| PLAYER_PROFILES : "has profile"
    USERS ||--o{ TEAM_MEMBERSHIPS : "joins (max 3 perm)"
    USERS ||--o| USER_REWARD_WALLETS : "owns wallet"
    USERS ||--o{ REWARD_TRANSACTIONS : "ledger"
    USERS ||--o{ USER_COSMETICS : "owns cosmetics"
    USERS ||--o| PROFILE_REMINDER_STATE : "reminder prefs"
    CLUBS ||--o{ TEAMS : "groups"
    TEAMS ||--o{ TEAM_MEMBERSHIPS : "has roster"
    TEAMS ||--o{ OPEN_CONTRACTS : "organizes"
    OPEN_CONTRACTS ||--o{ CONTRACT_VERSIONS : "versions"
    OPEN_CONTRACTS ||--o{ CONTRACT_FIXTURES : "schedules"
    VENUES ||--o{ RESOURCES : "contains"
    RESOURCES ||--o{ BOOKING_ALLOCATIONS : "protects [start,end)"
    BOOKINGS ||--o{ PAYMENT_OBLIGATIONS : "tracks direct UPI"
    BOOKINGS ||--o{ FIXTURES : "hosts"
    FIXTURES ||--o{ FIXTURE_LINEUPS : "explicit starters"
    FIXTURES ||--o{ FIXTURE_ATTENDANCE : "GPS / QR"
    FIXTURES ||--o{ SCORE_SUBMISSIONS : "independent"
    USERS ||--o{ POSTS : "authors"
    POSTS ||--o{ POST_COMMENTS : "comments"
    POSTS ||--o{ POST_REACTIONS : "likes"
```

### 28. API Reference & State Machines

Full endpoint documentation with auth, parameters, payloads, and errors lives in [API_REFERENCE.md](docs/API_REFERENCE.md) and [openapi.json](docs/openapi.json). Key controllers include `AuthController`, `PlayerController`, `TeamController`, `ClubAndSubscriptionController`, `VenueController`, `BookingController`, `PaymentController`, `ChallengeController`, `ContractController`, `SeriesController`, `MatchmakingController`, `CourtController`, `PreparationController`, `MatchController`, `StandingsController`, `SocialController`, `MessagingController`, `NotificationController`, `RewardController`, `VenueGuardController`, and `AdminAndOwnerController`.

### 29. Algorithms & Business Logic

Exact formulas live in [ALGORITHM_REFERENCE.md](docs/ALGORITHM_REFERENCE.md) and [BUSINESS_LOGIC_REFERENCE.md](docs/BUSINESS_LOGIC_REFERENCE.md):
- **Matchmaking:** `0.50 ratingSim + 0.20 distance + 0.20 timeCompat + 0.10 newOpponent` (`MatchmakingEngine.java`).
- **Elo & Standings:** Seed `1200`, `K = 24`, full deterministic replay; `0.60 adjRecord + 0.20 oppStrength + 0.10 recent5 + 0.10 activity` (`EloCalculator.java`, `RankingService.java`).
- **Feed Ranking:** Keyset-page-only `FeedRanker` with repeated-author (`-24`) & repeated-sport (`-9`) diversity penalties.
- **Geofence:** Haversine great-circle (`EARTH_RADIUS_KM = 6371.0088`) with `metres + accuracy <= radius`.
- **Reward Locking:** Direct `SELECT ... FOR UPDATE` (`lockWallet`) prevents MySQL InnoDB S→X upgrade deadlocks.

### 30. Security, Privacy, Design System & Animations

```mermaid
flowchart LR
    REQ["Client Request"] --> RL["RateLimitFilter (20 login/m, 120 write/m)"]
    RL --> JWT["JWT Validation (900s TTL)"]
    JWT --> RBAC["Role & Object-Level Authorization"]
    RBAC --> BIZ["Domain Checks (Owner / Team Official / Venue-Scoped CCTV)"]
    BIZ --> AUD["AuditService -> audit_events"]
```

- Full RBAC matrix & security controls: [SECURITY_AND_PRIVACY.md](docs/SECURITY_AND_PRIVACY.md) and [REWARD_LEDGER_SECURITY.md](docs/REWARD_LEDGER_SECURITY.md).
- **Custom Icon Library ([icons.tsx](web/src/components/icons.tsx)):** `76` inline SVG icons on a unified `24×24` optical grid + `10` `RankEmblem` shields (`65` live usages across `15` web files).
- **Motion Design System ([globals.css](web/src/app/globals.css), [motion.tsx](web/src/components/motion.tsx), [motion.dart](mobile/lib/core/motion.dart)):**

| Token | Duration | Usage | Reduced Motion |
|---|---:|---|---|
| `--dur-instant` / `PgMotion.instant` | `60 ms` | Immediate ticks | Disabled |
| `--dur-press` / `PgMotion.press` | `100 ms` | Button tap scaling | Disabled |
| `--dur-fast` / `PgMotion.fast` | `130 ms` | Hover/border states | Disabled |
| `--dur-toggle` / `PgMotion.toggle` | `160 ms` | Switches, chips, bookmark pop | Disabled |
| `--dur-base` / `PgMotion.base` | `200 ms` | Enter/fade/progress bars | Disabled |
| `--dur-page` / `PgMotion.page` | `240 ms` | Panel reveals | Disabled |
| `--dur-celebrate` / `PgMotion.celebrate` | `340 ms` | Verification/achievement pop | Disabled |

Zero artificial delays exist in backend or client actions. Ambient non-blocking loops (`.pgRadar` `1.6s`, `.pgSkeleton` `1.3s`) appear only while loading/searching.

### 31. Screenshots & Performance Measurements

Actual rendered screenshots (committed in `docs/release-evidence/`):

| Web Home (Light) | Web Home (Dark) | Profile & Completion Card |
|---|---|---|
| ![Home Light](docs/release-evidence/v4-home-light.png) | ![Home Dark](docs/release-evidence/v4-home-dark.png) | ![Profile Completion](docs/release-evidence/v5-profile-completion-light.png) |

| Rewards Centre (Light) | Rewards Centre (Dark) | Mobile 360px Rewards |
|---|---|---|
| ![Rewards Light](docs/release-evidence/v5-rewards-light.png) | ![Rewards Dark](docs/release-evidence/v5-rewards-dark.png) | ![Rewards 360px](docs/release-evidence/v5-rewards-360.png) |

| Android Launch | Profile Customization (Stadium) | Contracts 360px |
|---|---|---|
| ![Android Launch](docs/release-evidence/android-pilot-profile-launch.png) | ![Profile Stadium](docs/release-evidence/v4-profile-customize-stadium.png) | ![Contracts 360px](docs/release-evidence/web-360-contracts-fixed.png) |

**Measured Performance (`MySQL 9.7.1`, `Next.js 15.5.31`, Windows 11 — see [FINAL_PERFORMANCE_REPORT.md](docs/FINAL_PERFORMANCE_REPORT.md)):**
- Open contracts API: **`2 ms` p50 / `3 ms` p95** · Teams: **`4 ms` p50 / `5 ms` p95** · Player search: **`23 ms` p50 / `28 ms` p95**.
- Feed pagination optimization (`V18` covering indexes + inner `LIMIT 20`): `DISTRICT` `417 → 8 ms`, `FOR_YOU` `408 → 11 ms`, `STATE` `185 → 9 ms` (benchmarked on `4,500`-post isolated stress DB).
- Matchmaking benchmark (`seed=20261229`, `40` teams): `naiveAvgEloDiff = 178.15 → 14.30`, `naiveAvgDistKm = 20.04 → 9.43`.
- The pilot web build has **103 kB** of shared first-load JavaScript. Profile adds 7.05 kB and Rewards adds 3.06 kB.
- Flutter APK: `MaterialIcons` tree-shaken `99.6%` (`1.64 MB → 6.76 kB`); `PlayGrid-v5-arm64-profile.apk` = **`40,668,184` B (`38.8 MB`)**.

---

## Part VII — Installation, Configuration, Testing & Deployment

### 32. Installation Guide & Environment Variables

```mermaid
flowchart LR
    DEV["Developer Workstation"] --> DB["MySQL 8.4/9.x (:3306)"]
    DEV --> BE["Spring Boot (:8080, Flyway V1–V26)"]
    DEV --> FE["Next.js (:3000)"]
    DEV --> AND["Flutter Android (10.0.2.2:8080 or LAN IP)"]
    BE --> PROD["Prod Profile (No Swagger, Strict Cookies, Fail-Fast JWT)"]
```

Full step-by-step instructions: [DEVELOPMENT_SETUP.md](docs/DEVELOPMENT_SETUP.md). Quick start:

```powershell
# 1. Start MySQL (Docker option) or use local MySQL service
docker compose -f infra/docker-compose.yml up -d

# 2. Copy env template and set your local DB password (NEVER commit .env)
Copy-Item .env.example .env

# 3. Start backend (applies Flyway V1–V26 automatically)
cd backend; mvn -B -o spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"

# 4. Start web client
cd web; npm install; npm run dev

# 5. Run Flutter client (Android emulator uses 10.0.2.2)
cd mobile; flutter pub get
flutter run --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
```

Key environment variables (from `.env.example` — placeholders only):

| Variable | Required | Dev Example | Production Guidance |
|---|:---:|---|---|
| `SPRING_PROFILES_ACTIVE` | Yes | `dev` | Must be `prod` |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | Yes | `jdbc:mysql://127.0.0.1:3306/playgrid?...` | TLS, least-privilege DB user |
| `TEST_DB_URL` | Tests | `jdbc:mysql://127.0.0.1:3306/playgrid_test?...` | Isolated test database |
| `JWT_SECRET` | Yes | Base64 dev secret | Fresh 48+ random bytes (fails fast if weak in `prod`) |
| `PLAYGRID_ALLOWED_ORIGINS` | Yes | `http://localhost:3000,http://127.0.0.1:3000` | Exact HTTPS origins |
| `PLAYGRID_COOKIE_SECURE` / `SAMESITE` | Yes | `false` / `Lax` | `true` / `Strict` |
| `PLAYGRID_STORAGE_ROOT` | Opt | `./.playgrid-data/storage` | Encrypted private object store |
| `PLAYGRID_MONITORING_SIMULATOR_ENABLED` | Opt | `true` | Must be `false` in `prod` |
| `PLAYGRID_FCM_ENABLED` | Opt | `false` | Leave `false` unless FCM configured |
| `NEXT_PUBLIC_API_BASE_URL` | Web | `http://localhost:8080/api/v1` | Public HTTPS API URL |

### 33. Testing Guide

Complete commands and suite breakdown: [TESTING_GUIDE.md](docs/TESTING_GUIDE.md).

```powershell
# Backend unit + real MySQL integration tests
cd backend
Remove-Item -Recurse -Force target\classes, target\test-classes -ErrorAction SilentlyContinue
mvn -B -o resources:resources resources:testResources compiler:compile compiler:testCompile surefire:test "-Dmaven.compiler.release=20" "-Dmaven.compiler.useIncrementalCompilation=false"

# Optional VenueGuard edge agent tests
cd monitoring-agent; mvn -B -o test "-Dmaven.compiler.release=20"

# Web checks & Playwright E2E (with :8080 and :3000 running)
cd web; npm run typecheck; npm run lint; npm run build; npx playwright test --workers=1

# Flutter analyze, test & arm64 profile APK
cd mobile; flutter analyze; flutter test; flutter build apk --profile --target-platform android-arm64
```

### 34. Troubleshooting & Deployment

- **IDE JDK 21 `class file version 65.0` error:** Clean `backend/target/classes` and `target/test-classes` before running Maven with `"-Dmaven.compiler.release=20"`.
- **Datasource URL missing:** Activate `dev` profile (`-Dspring-boot.run.profiles=dev`) and verify `.env` or `application-local.yml`.
- **Port `3000` / `8080` in use:** Stop the existing server process before rebuilding `.next` or restarting.
- **Android emulator cannot reach `localhost:8080`:** Always pass `--dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1` (or your PC's LAN IP on a physical device).
- **Production deployment & backups:** See [DEPLOYMENT_GUIDE.md](docs/DEPLOYMENT_GUIDE.md) (PlayGrid is **not** deployed publicly yet).

---

## Part VIII — Verification, Limitations, Roadmap & Glossary

### 35. Functional Coverage & Latest Test Results

The [Arena status](PLAYGRID_REFINEMENT_STATUS.md) covers the later interface and ranking changes. The [pilot QA report](PLAYGRID_QA_REPORT.md) records the 30 December 2026 run. All 28 active backend tests passed with MySQL. The opt-in simulation ran separately. The agent passed 2 tests and Flutter passed 9. Review the report before scheduling field trials.

#### Historical certification

**Tested Commit:** `7ec1b087d0a277ba62c6c4a879340e7a35c2f43d` (`main`, `2026-12-29`) · **Decision at the time** was conditional readiness for a controlled pilot.

| Suite | Result | Notes |
|---|---|---|
| Backend (`MySQL 9.7.1`, JDK 20) | **27 total: 26 passed, 0 failed, 0 errors, 1 skipped** | `RewardsAndRemindersIntegrationTest` (3/3), `ReleaseCertificationIntegrationTest` (7/7), `PlayGridIntegrationTest` (5/5), `CoreDomainAlgorithmsTest` (6/6), `TemporalRulesEngineTest` (3/3), `MatchmakingBenchmarkTest` (1/1), `FeedRankerTest` (1/1). |
| `monitoring-agent` | **2/2 passed** | `SourceAllowlistValidatorTest` |
| Web (`typecheck`, `lint`, `build`) | **PASS** (`26/26` routes) | `0` TS/ESLint errors |
| Playwright E2E (`chrome`) | **6/6 passed** (`35.8 s`) | `0` overflow (`1280px` & `360px`), `0` console errors |
| Flutter | **PASS** | `analyze` clean, `8/8` tests, `PlayGrid-v5-arm64-profile.apk` (`38.8 MB`) |
| Live DB Invariants (`playgrid` `V20`) | **0 violations** | `neg_wallet`, `neg_ledger_bal`, `dup_claims`, `dup_reminder_stage`, `profile_max_coins_sum`, `overlap_alloc` all `0` |

Full matrix: [COMPLETE_FUNCTIONAL_REQUIREMENTS.md](docs/COMPLETE_FUNCTIONAL_REQUIREMENTS.md) & [FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md](docs/FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md).

### 36. Known Limitations & Future Roadmap

**Known Limitations (see [KNOWN_LIMITATIONS.md](docs/KNOWN_LIMITATIONS.md)):**
- **Physical Android GPS:** Emulator is `x86_64`; real satellite geofence accuracy on an `arm64-v8a` handset must be verified during pilot onboarding.
- **No live payment gateway:** Direct UPI coordination & manual/simulated subscription plan changes only.
- **No push/SMS/email providers:** Reminders and alerts are in-app only (`PLAYGRID_FCM_ENABLED=false`).
- **VenueGuard detector:** Ships without an unapproved CV model (`DETECTOR_UNAVAILABLE` until a validated model is configured).
- **Applied `V18` duplicate index `WARN` (`DEF-013`):** Non-blocking; immutable applied migration is intentionally left intact.
- **Operator production setup:** TLS, strong `JWT_SECRET`, restricted DB credentials, CORS, encrypted object storage, and backups remain operator tasks.

**Planned Future Roadmap (NOT yet implemented):**
- District, State, and National knockout championship tournaments.
- Optional real payment-gateway / live subscription billing integration.
- Push notification provider integration (FCM) with user opt-in.
- Full Android-native parity for club admin, reward redemption UI, and admin console.
- Validated edge CV detection pipeline for VenueGuard.

### 37. Glossary

- **Player:** Individual athlete account (`18+`) participating in team or court sports.
- **Team:** Permanent squad for one sport; supports flexible match sizes without recreating the team.
- **Admin / Co-Admin / Captain:** Team leadership roles (`1` Admin, up to `2` Co-Admins, up to `2` Captains) authorized for official team actions.
- **Club:** Organization managing multiple teams with a shared `120`-unique-member `CLUB` plan cap.
- **Venue / Resource:** Physical facility (Venue) containing bookable pitches/turfs/courts (Resources).
- **Open Challenge:** Lightweight opponent-discovery listing before binding agreement.
- **Open Contract:** Versioned digital match agreement requiring dual acceptance of identical terms.
- **Fixture:** Concrete scheduled match instance linked to a venue booking, lineups, attendance, and scores.
- **Guest Player:** Temporary participant excluded from permanent `3`-team membership and ranked Elo rules.
- **Geofence:** Venue owner-configured circular check-in area (`25–500 m`) used for GPS attendance.
- **Competitive Rating (Elo):** Sport-specific skill rating (`1200` seed, `K = 24`) derived solely from verified ranked fixtures.
- **PlayGrid Coins / XP:** Non-monetary cosmetic rewards and account progression levels (`1–10`), isolated from Elo.

---

## Supporting Documentation Index

- **Role Guides:** [COMPLETE_PLAYER_GUIDE.md](docs/COMPLETE_PLAYER_GUIDE.md) · [TEAM_CAPTAIN_GUIDE.md](docs/TEAM_CAPTAIN_GUIDE.md) · [CLUB_ADMINISTRATOR_GUIDE.md](docs/CLUB_ADMINISTRATOR_GUIDE.md) · [VENUE_OWNER_GUIDE.md](docs/VENUE_OWNER_GUIDE.md) · [PLATFORM_ADMINISTRATOR_GUIDE.md](docs/PLATFORM_ADMINISTRATOR_GUIDE.md)
- **Technical References:** [API_REFERENCE.md](docs/API_REFERENCE.md) · [DATABASE_REFERENCE.md](docs/DATABASE_REFERENCE.md) · [BUSINESS_LOGIC_REFERENCE.md](docs/BUSINESS_LOGIC_REFERENCE.md) · [ALGORITHM_REFERENCE.md](docs/ALGORITHM_REFERENCE.md) · [COMPLETE_WORKFLOW_REFERENCE.md](docs/COMPLETE_WORKFLOW_REFERENCE.md) · [SECURITY_AND_PRIVACY.md](docs/SECURITY_AND_PRIVACY.md) · [openapi.json](docs/openapi.json)
- **Engagement, Rewards & Motion:** [PROFILE_COMPLETION_ENGINE.md](docs/PROFILE_COMPLETION_ENGINE.md) · [PROFILE_REMINDER_SYSTEM.md](docs/PROFILE_REMINDER_SYSTEM.md) · [PLAYGRID_REWARDS_AND_XP.md](docs/PLAYGRID_REWARDS_AND_XP.md) · [REWARD_LEDGER_SECURITY.md](docs/REWARD_LEDGER_SECURITY.md) · [ANIMATION_DURATION_AUDIT.md](docs/ANIMATION_DURATION_AUDIT.md)
- **Operations:** [DEVELOPMENT_SETUP.md](docs/DEVELOPMENT_SETUP.md) · [TESTING_GUIDE.md](docs/TESTING_GUIDE.md) · [DEPLOYMENT_GUIDE.md](docs/DEPLOYMENT_GUIDE.md) · [KNOWN_LIMITATIONS.md](docs/KNOWN_LIMITATIONS.md) · [VENUEGUARD_SAFETY_AND_LIMITATIONS.md](docs/VENUEGUARD_SAFETY_AND_LIMITATIONS.md)
- **Verification & Audits:** [COMPLETE_FUNCTIONAL_REQUIREMENTS.md](docs/COMPLETE_FUNCTIONAL_REQUIREMENTS.md) · [FINAL_INTEGRATION_AUDIT.md](docs/FINAL_INTEGRATION_AUDIT.md) · [FINAL_REGRESSION_REPORT.md](docs/FINAL_REGRESSION_REPORT.md) · [FINAL_PERFORMANCE_REPORT.md](docs/FINAL_PERFORMANCE_REPORT.md) · [FINAL_UI_UX_VERIFICATION.md](docs/FINAL_UI_UX_VERIFICATION.md) · [FINAL_SOCIAL_ENGINE_VERIFICATION.md](docs/FINAL_SOCIAL_ENGINE_VERIFICATION.md) · [FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md](docs/FINAL_CONSOLIDATED_REQUIREMENTS_MATRIX.md) · [FINAL_RELEASE_READINESS.md](docs/FINAL_RELEASE_READINESS.md)
