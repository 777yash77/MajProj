# PlayGrid code changelog

## 2026-12-29

This is a file-level record of the work in the local project. The initial workspace was untracked. No Git commit or remote push was made.

### Web

- Rebuilt the responsive shell and all 18 product routes under `web/src/app`. Shared controls, cards, calendars, team crests, tier badges, status, feedback and booking actions live in `web/src/components`. The new themes and responsive styles are in `web/src/app/globals.css`. The licensed fonts and original WebP illustrations are in `web/public`.
- Added personalised multi-sport home, three-step onboarding, recruitment search, individual court play and player profiles. Linked Play Now, challenges, teams and clubs, matches, district rankings, community, messaging and notifications to server data.
- Added resource calendars with allocated time, booking quotes and holds, direct payment claims, recipient review, owner operations and VenueGuard incident review with authenticated event updates and on-demand evidence.
- Updated the shared HTTP, auth, refresh, request cancellation and stream lifecycle in `web/src/lib`. Prevented an aborted session restore signing a user out. Preserved open evidence across successful same-account alert refreshes.
- Reserved space for venue and standings results and reduced background link prefetching after measuring initial render costs.

### Backend

- Added Flyway V8 for Play Now group preferences and versioned proposal responses. Scoped proposal decisions to participants and payment references to recipients.
- Added Flyway V9 for private setup progress, per-sport choices, team recruitment, Tennis formats, court invitations and temporary partnerships.
- Added Flyway V10 for public JPEG photos, server-side size limits and metadata stripping. Added the web upload and gallery views, feed rendering on Android, deletion cleanup and audience checks on private post reactions and comments. Chat now returns the latest 100 messages in chronological order.
- Added `discovery` and `court` under `backend/src/main/java/com/playgrid`. Added duplicate application protection and captain notifications. Enforced adult eligibility, revision conflicts, opt-in discovery, participant checks, stale seat protection, equal paise shares and unanimous court results.
- Updated notification stream cleanup and handling of clients disconnecting after response headers. Kept direct payment accounting, booking exclusions, membership caps and team Elo on the server.
- Updated [API summary](API_CONTRACT.md) and [OpenAPI export](openapi.json).

### Android

- Added the Android runner and adaptive icon in `mobile/android`, local compressed artwork in `mobile/assets`, shared widgets and session handling in `mobile/lib/core`.
- Updated role-based navigation, themes, registration, resumable setup, sport switching, venue selection, reservations, direct claims, team creation and approvals, posts, comments, messages, court games, match proposals, profile, rankings, owner desk and VenueGuard in `mobile/lib/features`.
- Added district-based nearby booking shortcuts and an owner reservation and payment review screen. Added tests under `mobile/test` for dates, currency, permissions, wizard, sports picker and invitations.

### Verification

See [UI_REPORT.md](UI_REPORT.md) for measurements, test coverage and outstanding work. The [design guide](DESIGN_SYSTEM.md) explains the components. The web regression scripts are in `web/tests`.

[Desktop](screenshots/desktop.png) · [Mobile web](screenshots/mobile-web.png) · [Route overview](screenshots/routes.png)

[Flutter light](screenshots/sports-light.png) · [Flutter dark](screenshots/sports-dark.png)
