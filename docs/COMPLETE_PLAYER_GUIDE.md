# PlayGrid Complete Player Guide

This guide covers every action available to an individual player across PlayGrid's web app (`http://localhost:3000`) and Android Flutter client, grounded in the current repository implementation (`V1–V20`).

## 1. Account Creation, Sign-In & Onboarding
- Register on `/login` (`POST /api/v1/auth/register`) with display name, email, password, district, and mandatory `18+` adult confirmation.
- Passwords are hashed server-side; sessions issue a `900s` (15-minute) JWT access token plus a rotating `604800s` (7-day) refresh token (`HttpOnly` cookie on web, `flutter_secure_storage` on Android).
- Complete sport preferences on `/onboarding` (`GET`/`PUT /api/v1/me/preferences`): choose preferred sports (Football, Cricket, Volleyball, Basketball, Hockey, Badminton, Tennis, Table Tennis), district/locality, discovery radius, and personal goal (join a team, create a team, find court partners).

## 2. Five Primary Destinations
1. **Home (`/`)** — Personalized greeting, upcoming fixtures, pending invitations, venue highlights, open contracts summary, and quick actions.
2. **Explore (`/discover`)** — Venues, players (`/find`), teams (`/teams`), clubs (`/clubs`), and rankings (`/standings`).
3. **Play (`/play`)** — Match requests, open challenges (`/challenges`), open contracts (`/contracts`), court sports 1v1/2v2 (`/courts`), match preparation & GPS check-in (`/matches`), and bookings/payments (`/bookings`).
4. **Messages (`/messages`)** — Direct player chats, auto-created squad group chats, custom group chats (`+ New group`), official team-to-team chats, and venue booking threads with 8 selectable wallpapers.
5. **Profile (`/profile`)** — Identity header, cover photo, completion progress, stats, posts, teams, match history, achievements, theme customization, privacy settings, notifications (`/notifications`), and Rewards & Coins (`/rewards`).

## 3. Customizing Your Sports Profile
Open `/profile` → **Customize & settings** (`PUT /api/v1/me/profile`):
- **Identity:** Display name, unique username (`^[a-z0-9_]{3,32}$`), biography (max `500` chars), jersey number (`0–99`), preferred foot/hand.
- **Media:** Avatar (`PUT /api/v1/me/profile/photo`) and cover banner (`PUT /api/v1/me/profile/cover`) — compressed and EXIF-stripped server-side.
- **Availability & Discovery:** Preferred sports, positions, skill band (`BEGINNER`, `INTERMEDIATE`, `COMPETITIVE`, `SEMI_PRO`), regular availability note, temporary status (e.g., *Available This Weekend*), *Looking for Team* badge, *Available as temporary guest* toggle, recruitment opt-in.
- **Appearance (`V19`):** Live preview across `6` themes (`CLASSIC`, `STADIUM`, `MIDNIGHT`, `MINIMAL`, `COMPETITIVE`, `COMMUNITY`), `6` contrast-safe accent presets (`PITCH_GREEN`, `ELECTRIC_LIME`, `ROYAL_BLUE`, `CRIMSON`, `AMBER`, `SLATE`), `3` layouts (`BALANCED`, `COMPACT`, `SHOWCASE`), and a pinned post.
- **Privacy:** Visibility (`PUBLIC`, `PLAYERS_ONLY`, `PRIVATE`), direct messages toggle, public stats toggle. Neither exact residential coordinates nor private contact details are required or exposed.

## 4. Profile Completion, Coins, XP & Reminders (`/rewards`)
- Backend computes weighted completion across **10 fields = 100%** (max **200 PlayGrid Coins** incl. `50` completion bonus + `100` XP / Level 2). See [PROFILE_COMPLETION_ENGINE.md](PROFILE_COMPLETION_ENGINE.md) and [PLAYGRID_REWARDS_AND_XP.md](PLAYGRID_REWARDS_AND_XP.md).
- One-time participation rewards include `FIRST_POST` (`10c / 20 XP`), `FIRST_TEAM` (`20c / 30 XP`), `FIRST_VERIFIED_MATCH` (`30c / 25 XP`), `FIVE_VERIFIED_MATCHES` (`50c / 50 XP`), and `TEN_VERIFIED_MATCHES` (`100c / 100 XP`).
- Coins are non-monetary, non-transferable, and redeemable only for `7` cosmetic items (`50–200` coins). They never affect competitive Elo.
- Respectful in-app completion reminders run at `24h`, `3d`, `7d`, and `14d` max, stop permanently once `100%` is reached (even if a field is later cleared), and support snooze, dismiss, disable, IANA timezone, and quiet hours (`22:00–07:00` default).

## 5. Finding Teams, Court Partners & Social Participation
- Apply to teams or respond to invitations under `/teams` (`POST /api/v1/teams/{id}/applications`, `POST /api/v1/teams/invitations/{id}/respond`).
- **3-team limit:** A player may belong to at most **3 active permanent teams** across all sports. Temporary guest appearances are excluded.
- **Court sports (`/courts`):** Individual Badminton, Tennis, and Table Tennis players can create or join Singles (`1v1`) and Doubles (`2v2`) games without forming a permanent team.
- **Community (`/community`):** Browse `For you`, `Latest`, `Following`, `District`, `State`, `National`, and private `Team` feeds; publish updates/recruitment/highlights/photos; like, comment, reply, bookmark, follow, block, or report.

## 6. Playing a Match & Checking In
- Confirm your lineup invitation on `/matches?id=<fixtureId>` (`POST /api/v1/preparation/{id}/confirm` or `decline`).
- Check-in opens **30 minutes before kickoff** and closes **15 minutes after kickoff** (and before `end_at`).
- **GPS check-in (`POST /api/v1/preparation/{id}/gps`):** Requires accurate (`<= min(50m, radius/2)`), fresh (`<= 45s` old) coordinates such that `distance + accuracy <= venue.geofence_metres` (`25–500m`).
- **Independent staff check-in:** If GPS fails indoors or near an edge, authorized venue staff (not a participating team admin) can manually record arrival (`POST /api/v1/preparation/{id}/assist`).
- **QR / Check-in code (`POST /api/v1/fixtures/{id}/check-in`):** Supported for fixtures opened with a short-lived hashed venue code.
