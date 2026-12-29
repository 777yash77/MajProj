# PlayGrid transformation and verification

29 December 2026 · Windows local development · Synthetic pilot data

[Code changelog](CHANGELOG.md) · [Design guide](DESIGN_SYSTEM.md) · [Desktop home](screenshots/desktop.png) · [Mobile web](screenshots/mobile-web.png) · [Route contact sheet](screenshots/routes.png) · [Dark mode](screenshots/routes-dark.png)

## Delivery

The Next.js application has a shared sports identity, local licensed fonts, original responsive illustrations, persistent light and dark themes, keyboard navigation, role-aware destinations and reusable state handling. Pages use live API responses. The development database contains fictional teams and venues. Venue illustrations are labelled. No production data or payments were used.

- **Setup and discovery** save private details, a playing area, travel radius and independent choices across six sports. Progress resumes at saved steps. A revision check prevents stale devices overwriting edits. Gender matching uses voluntary answers. Location is manually selected. Team and opponent distances approximate travel between district centres. Home recommendations and sport shortcuts change with the selected sport.
- **Team sports** include Play Now requests, team suggestions, versioned proposal responses, recruitment filters, captain decisions, roster limits, club navigation, player privacy settings, fixture information, medals and district tiers. Standings and verified statistics use server results.
- **Tennis and badminton** have individual discovery, proposals with or without a confirmed booking, temporary doubles sides, direct cost sharing, attendance, score agreement and individual history. A concurrent join requires reviewing the changed terms. An invitation can be closed independently of a booking. Consensus means the participants agree. It does not certify a district result.
- **Venue operations** combine calendar allocations, holds, quotes, booking status, recipient review, cancellation actions, walk-ins, staff and receipt reporting. Calendar duration includes holds and blocks. It measures allocated time over a 24-hour IST day. It cannot establish playing utilisation without opening hours and attendance. A UPI claim is unverified until acknowledged by its recipient. Team settlements stay separate.
- **Community and safety** include audience feeds, replies, public sport photos, team galleries, squad and official chats, notifications, camera health, event-stream refresh, optional sounds, incident filtering, on-demand evidence and human review. Simulated observations stay labelled. Media is requested on demand. No automatic accusation, penalty or live video decoder was added.
- **Flutter** has an Android runner, role-specific bottom navigation, stored theme, compressed artwork, keyboard-aware forms, resumable setup, matching and invitations, venue reservations, team requests and captain tools, community posts and messages, notifications, profiles and operational views. Android users can see public post photos. Upload and full gallery management are web features.

## Performance

These are lab observations on the local Windows machine with Chrome, production Next.js and local Spring Boot. They do not establish field performance or a launch SLA. The guest homepage was measured in three new browser contexts per condition. Desktop was 1440 × 900. The narrow run used a 360 × 900 viewport, 4× CPU slowdown, 120 ms latency, 1.6 Mbit/s down and 600 kbit/s up. The script records largest paint and sums shifts without recent input through the test interval. That sum can differ from field CLS session windows.

| Homepage metric | Original | After refinement |
|---|---:|---:|
| Desktop median LCP | 228 ms | 152 ms |
| Throttled median LCP | 716 ms | 668 ms |
| Desktop median layout shift | 0.01195 | 0.00017 |
| Throttled median layout shift | 0.01380 | 0.00008 |
| Encoded JS resource bodies observed | 124,806 B | 120,020 B |

Desktop LCP samples were 924, 228, 196 ms before and 260, 152, 152 ms after. Throttled samples were 688, 732, 716 ms before and 768, 668, 600 ms after. A first redesign pass moved lower content by up to 0.33 when the venue results replaced a short placeholder. Reserving the result geometry and reducing speculative link prefetching corrected the regression. WebP hero images weigh 25,822 and 75,474 bytes. Two local font files total 47,276 bytes.

Lighthouse 12.8.2, one local mobile homepage run after refinement and before adding photo posts, scored **98 performance** and **100 accessibility**, with 1.2 s first paint, 2.4 s LCP, 70 ms total blocking time and 0 reported CLS. Lighthouse and the custom script use different throttling and scoring methods. No comparable baseline Lighthouse or field INP was collected.

A reduced-motion keyboard exercise at 360 px and 4× CPU slowdown sampled a maximum interaction event duration of 72 ms. Snapshots after cycles 5 and 20 each recorded one document, 336 DOM nodes and 361 listeners after forced collection. These samples cover opening and closing the menu. They cannot rule out leaks elsewhere.

### Next.js first-load estimates

| Route | Before | After |
|---|---:|---:|
| Shared | 103 kB | 103 kB |
| Home | 109 kB | 114 kB |
| Venues | 109 kB | 114 kB |
| Play Now | 105 kB | 113 kB |
| Standings | 105 kB | 112 kB |
| Owner | 109 kB | 115 kB |
| VenueGuard | 107 kB | 113 kB |

First-load estimates increased as functional controls were added. Browser transfer went down on the guest homepage due to less prefetching. Proposed review budgets are 116 kB first-load JS per ordinary route and 120 kB for operations and monitoring. These are manual review thresholds. Measure again before adding a chart or video player.

## Verification

- Spring Boot passed 11/11 tests on the JDK 20 compatibility profile with real embedded PostgreSQL 17. Flyway applied all ten migrations. Includes exclusion constraint concurrency, team limits, direct payment accounting, ranking calculations and monitoring permissions. Edge agent allowlist suite passed 2/2.
- Next.js production build, strict TypeScript and ESLint with TypeScript and React Hooks rules. Next.js reports its optional ESLint plugin is absent.
- Playwright passed 3/3 production web journeys. These exercise captain matchmaking, holds, payment claims, owner review, simulated incident evidence, interrupted registration, editing preferences, theme persistence, public upload, captain gallery, removal and photo URL invalidation.
- Browser review of 19 page and role states at 360, 768 and 1440 px, including guest, captain, owner and platform admin. No horizontal overflow, page errors or failed responses were reported in the sweep. The automated axe checks ran at 768 px in light mode and 360 px in dark mode. They reported no violations in the selected WCAG A and AA rules, including the WCAG 2.2 AA tag. Keyboard focus return, 125% homepage font resizing and retry after a simulated venue connection failure passed. Manual assistive-technology review is still needed.
- Live local API exercises covered interrupted setup, invalid age, stale updates, voluntary gender matching and privacy, recruitment notifications, duplicate prevention, approval permissions, the fourth-team refusal, Free-plan member 12 refusal, exact splits, stale doubles seats, attendance and consensus. Additional checks confirmed recipient-only claim review, booking retention and denial of unauthorised camera status. Rejected invalid media, unauthorised gallery writes, access to another team’s private comments and reads of an unrelated squad chat.
- Flutter 3.50.4 and Dart 3.14.4 passed analysis and 8 tests. Narrow-screen widget tests include first welcome, reduced motion, resumed selection, court versus squad preferences and direct invitations. The picker was rendered at 360 px with 100% and 150% text in both themes. See the test renders for [light](screenshots/sports-light.png) and [dark](screenshots/sports-dark.png). ARM64 Flutter profile and release AOT compilation succeeded. The compiled app.so was 15,397,752 bytes in profile and 10,270,760 bytes in release. AOT compilation checks Dart compilation only. No physical Android phone, emulator, dedicated budget laptop or live camera was tested. Android frame timings, allocations, CPU usage, APK size and device sign-in remain unverified.

## Running the checks

Use a disposable seeded development database. These scripts create synthetic users, holds, invitations, photos and test alerts. Start the API at 127.0.0.1 port 8080 and the production web server at localhost port 3000. Supply the documented development password through the local PLAYGRID_DEMO_PASSWORD environment variable for the API and screenshot scripts. Never point these scripts at a production environment.

- Under `backend` and `monitoring-agent`, run `mvn test`. Use the embedded PG dev profile for local browser exercises.
- Under `web`, run `npm run typecheck`, `npm run lint`, `npm run build`, then `npm start`. Run `npx playwright test --workers=1`, `node tests/discovery.mjs`, `node tests/court-booking.mjs`, `node tests/measure.cjs` and `node tests/interactions.cjs` separately. The optional `node tests/review.cjs` requires Chrome, sharp and axe-core. Set PG_OUTPUT to an existing private local folder for captures. Keep screenshots with account data out of source control.
- Under `mobile`, run `flutter pub get`, `flutter analyze`, `flutter test` and `flutter build apk --profile`. Supply a reachable API URL by dart-define for device testing. Configure HTTPS and private release signing before distribution.

## Remaining work and recommendations

1. Complete real Android installation and profile a 3–4 GB phone on a constrained connection. Verify secure storage, deep links, TalkBack, keyboard behaviour and app lifecycle. The Android runner uses development signing. Flutter has fewer staff, club, search filter and evidence controls than web.
2. Test older physical laptops and field web vitals. Repeat the route audit at high zoom and with a screen reader. Add CI size and accessibility checks. Track the combined cost of the initial server requests and authenticated route transitions.
3. District centres are coarse. The free-text play area is private context. Budget and schedule preferences are stored, though some suggestions use only a subset. Invitations require explicit decisions. No autonomous court pairing, individual rating algorithm or external payment transfer was introduced. More court inventory is required for a realistic six-sport pilot.
4. Complete season-by-season progression, richer verified player history and positions, dedicated club management, team logo uploads and photo moderation and quotas. Initial crests stand in for logos. Extend cursor pagination and server-side filtering before scaling past pilot volumes.
5. VenueGuard remains limited by the installed edge adapters and permissions. Verify a real authorised camera, incident delivery, evidence expiry and re-authorisation in staging. Keep simulated events distinct. No production detector was installed.
