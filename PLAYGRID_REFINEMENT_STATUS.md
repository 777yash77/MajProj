# PlayGrid refinement status

Local review branch `qa/pilot-20261230`. No publication or production changes. See [the verification matrix](PLAYGRID_QA_REPORT.md). Prior pilot baseline `8906b3c`, later local team redesign `bd59631` and incoming source checkpoint `143c8ab` remain in history. The existing extra screenshots have been left in place.

## What changed

- Match Centre checks actual players separately from GPS presence, protects scores and disputed rosters, and syncs linked contract fixtures. Changes to a booked offer require fresh acceptance.
- Arena Signature uses plum, porcelain, coral and glacier accents. Tier medal polygons match between web and Flutter. The shared rank symbols have no animation loops.
- The server computes scope positions before search and paging. Every page can include the current member's eligible teams outside its rows. Provisional records have no position. District history begins with V25. Flutter uses a lazy sliver list. Individual court results stay separate.
- Web and Flutter users can choose one primary and two optional self-described playing styles. The reward ledger controls earned milestones. Demo voucher handling is restricted to dev/test, independent of monetary prices and competitive ranking.
- Team representatives can publish to player or members-only albums. The web uploader handles a batch in sequence, with pause and retry. Thumbnails are separate. Flutter supports browsing, swipe, zoom and featured and cover changes. The original social gallery remains available. Community drafts are separated by account and section.

## Recommended next work

1. Run two-device location, offline, session expiry, messaging retry and physical-device profile-mode frame tests. Verify on a 3–4 GB Android handset before launch.
2. Finish per-fixture scheduling after the first game of a series. Clarify individual standings and season equivalence when several parallel competitions use identical dates. Avoid inferring official promotion between geographic scopes.
3. Add server-backed multi-photo social posts, polls, quotes and reposts. Finish native album upload and deletion, rank history and promotion feedback. Check screen readers and large type in all owner and admin workspaces.
4. Profile the SQL cost of the full standings replay, the leaderboard window query and high-volume feed access under realistic load. Add enforceable performance budgets once field data exists.

## Working locally

Use Flyway through V26, JDK 20 compatibility or JDK 21, MySQL, Next.js and Flutter. The QA report contains the isolated test and development commands. Use only synthetic accounts in the test instances. Four development paths are especially useful for review — `/standings`, `/profile`, `/teams` and `/community`.

## Verification handoff

- Backend and OpenAPI changes are in `84cb03c`, Flutter in `699c75a`, and the Next.js client and browser tests in `4824293`.
- The MySQL run passed 31 tests and skipped the opt-in simulation. The long simulation was run separately before Arena. Flutter analysis and all 18 tests passed. All 10 Playwright tests passed together. The production Next.js build completed, as did standalone lint and TypeScript checks. Next.js reported that it could not detect its ESLint plugin.
- For a test reset, use a disposable schema instead of deleting a populated database. The [QA report](PLAYGRID_QA_REPORT.md) distinguishes pilot and Arena measurements. Current coverage is sufficient for further supervised testing with synthetic accounts. Additional evidence is needed before inviting real venues.
