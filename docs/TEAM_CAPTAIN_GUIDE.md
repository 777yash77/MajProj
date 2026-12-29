# PlayGrid Team Captain & Administrator Guide

## 1. Team Creation & Role Structure (`V16`)
Creating a team (`POST /api/v1/teams`) assigns the creator as primary **Admin** and automatically creates a **team squad group chat**.
- **Leadership caps:** `1` primary `ADMIN`, up to **`2` `CO_ADMIN`**, and up to **`2` `CAPTAIN`** slots (all enforced by backend and DB check constraints).
- **Official representatives:** `ADMIN`, `CO_ADMIN`, and `CAPTAIN` share official team permissions (profile/logo/cover/bio editing, lineup selection, contract negotiation/acceptance, official team messaging, score submission). Removed administrators immediately lose privileged access.
- **Captain transfer:** `POST /api/v1/teams/{teamId}/transfer-captain` prevents leaving a team without a valid captain.

## 2. Branding, Recruitment & Roster Management
- Update team name, bio, logo, cover photo, visibility (`PUBLIC` / `MEMBERS_ONLY`), and discovery/recruitment settings via `/teams` (`PUT /api/v1/teams/{id}`, `/photo`, `/cover`, `/api/v1/discovery/teams/{id}`).
- Invite players (`POST /api/v1/teams/{id}/invitations`) or review incoming applications.
- **Subscription capacity:** Permanent roster capacity is enforced server-side (`FREE = 11`, `PRO = 16`, `ELITE = 25`, `CLUB = 120` unique permanent members across child teams). Downgrades block new additions without ejecting existing members.
- **Roster vs. lineup independence:** A single Cricket team with `16` permanent members can play an `8v8` match by explicitly selecting `8` starters and allowed substitutes on `/matches` — never create duplicate teams for different match sizes.

## 3. Finding Opponents & Open Contracts
- **Matchmaking (`/play`):** Create a play request and score compatible opponents via `MatchmakingEngine` (`0.50` rating similarity + `0.20` distance + `0.20` time overlap + `0.10` new-opponent diversity).
- **Open Challenges (`/challenges`):** Lightweight opponent discovery before binding agreement.
- **Open Contracts (`/contracts`):** Structured, versioned digital agreements supporting `SINGLE_MATCH`, `MULTI_MATCH`, `RECURRING_FRIENDLY`, `COMPETITIVE_SERIES`, `INDIVIDUAL_SPORT`, `VENUE_FIRST`, and `OPPONENT_FIRST`.
  - Material edits create a new `version_number` via `POST /api/v1/contracts/{id}/revise` and **invalidate prior acceptances**.
  - Both organizer and selected opponent must accept the exact same version before confirmation.
  - Multi-match fixtures track independent statuses (`SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `DISPUTED`) and evidence-backed no-show records.

## 4. Bookings, Direct UPI Coordination & Match Execution
- Hold a venue resource slot (`10`-minute TTL hold, protected by transactional row locks and MySQL overlap triggers).
- Coordinate direct UPI payments on `/bookings` (`₹1,600` venue receipt vs. `₹800` team-to-team reimbursement tracked separately without double counting).
- Prepare lineup (`PUT /api/v1/preparation/{id}/lineup`), verify every selected starter arrives inside the GPS window (`-30/+15 min`), start the match (`POST /api/v1/preparation/{id}/start`), and submit independent final scores (`POST /api/v1/fixtures/{id}/scores`). Matching scores verify once and trigger deterministic Elo replay; mismatches move to `DISPUTED` for moderator resolution.
- Official team messages (`/messages`) disclose only the **team identity** to recipients — never exposing which individual administrator sent the message.
