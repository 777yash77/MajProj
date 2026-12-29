# PlayGrid — Final Web & Flutter Feature Parity Matrix

**Date:** 2026-12-29

| Capability | Backend (`Spring Boot + MySQL V17`) | Web (`Next.js 15`) | Flutter (`Android`) | Notes |
|---|---|---|---|---|
| 5-destination navigation (`Home`, `Explore`, `Play`, `Messages`, `Profile`) | N/A | **Complete** (`Nav.tsx` + 5-tab dock) | **Complete** (`shell_screen.dart`) | Contextual owner/security/admin links preserved |
| Clean sports catalog (incl. `Table Tennis`) | **Complete** | **Complete** | **Complete** | Internal format codes kept for historical compatibility |
| Auth (register, login, refresh, logout, recovery dev-adapter) | **Complete** | **Complete** (`/login`) | **Complete** (`login_screen.dart`) | Refresh cookie on web; secure storage Bearer on mobile |
| Player profile view | **Complete** | **Complete** (`/profile`) | **Complete** (`shell_screen.dart`) | Avatar, cover, stats, teams |
| Player profile edit (bio, avatar, cover, username, visibility, flags) | **Complete** | **Complete** (`/profile`) | **Partial** (sport preferences only) | Full mobile edit form recommended post-pilot |
| Player discovery (`lookingForTeam`, guest, search) | **Complete** | **Complete** (`/find`) | **Partial** (`explore.dart`) | N+1 fixed (`162ms → 9ms` p50) |
| Team creation & auto squad chat | **Complete** | **Complete** (`/teams`) | **Complete** (`club.dart`) | Auto `TEAM_GROUP` verified `4/4` live teams |
| Team leadership (`Admin` + `2 Co-admins` + `2 Captains`) | **Complete** | **Complete** (`/teams`) | **Complete** (`club.dart`) | Slot constraints enforced at DB level |
| Team branding edit (avatar/cover/bio/tagline/kit) | **Complete** | **Complete** (`/teams`) | **Partial** (read + role mgmt) | Restricted to `ADMIN`/`CO_ADMIN`/`CAPTAIN` |
| Club management (multi-team, announcements, distinct cap) | **Complete** | **Complete** (`/clubs`) | **Not Built** | Web-first for club admin |
| Open challenges & conflict guard | **Complete** | **Complete** (`/challenges`) | **Partial** | `OPPONENT_CONFLICT` guard enforced |
| Open Contracts Marketplace (7 types) | **Complete** | **Complete** (`/contracts`) | **Browse/Filter** (`contracts.dart`) | Mobile create/negotiate/accept deferred |
| Matchmaking (`Join alone`, `Bring a group`, `Full team` — no 1v1 football) | **Complete** | **Complete** (`/play`) | **Complete** (`games.dart`) | `RANKED` restricted to `Full team` |
| Venue discovery, calendar & double-booking triggers | **Complete** | **Complete** (`/discover`) | **Complete** (`explore.dart`) | Partial overlap & midnight crossing verified |
| Direct payment coordination (`₹1,600` vs `₹800`) | **Complete** | **Complete** (`/bookings`, `/owner`) | **Read** | Concurrent claim lock & overpayment fix verified |
| Dynamic match prep, explicit lineups & GPS Check-In | **Complete** | **Complete** (`/matches`) | **Complete** (`preparation.dart`) | Physical hardware GPS remains untested |
| Social feed (For You, Latest, Following, District, State, National, Saved) | **Complete** | **Complete** (`/community`) | **Complete** (`community.dart`) | Single JPEG photo; multi-image deferred |
| Messaging (DM, auto squad, `+ New group`, 8 wallpapers, official masking) | **Complete** | **Complete** (`/messages`) | **Complete** (`messages.dart`) | Wallpapers & custom group dialog live on web |
| Notifications + `Mark all read` | **Complete** | **Complete** (`/notifications`) | **Complete** (`notifications_screen.dart`) | Live SSE connected |
| VenueGuard CCTV monitoring (`SIMULATED`) | **Complete** | **Complete** (`/owner/monitoring`) | **Complete** (`owner_monitoring_screen.dart`) | Platform Admin raw CCTV access denied (`403`) |
| Android APK verification | N/A | N/A | **Debug APK built & launched** | Profile APK (`28.5 MB`) predates `V16`/`V17` |
