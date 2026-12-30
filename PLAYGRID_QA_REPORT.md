# PlayGrid pilot QA · 30 December 2026

**Recommendation — continue supervised testing with synthetic accounts.** The booked challenge journey, mutually reported appearances and direct-payment accounting passed local regression checks. Before admitting real teams, prioritize field tests on physical phones, retry behavior with two devices, and a dedicated access and recovery review.

## Scope and baseline

Work stayed on local branch `qa/pilot-20261230`. Main started at `2e1a97b`. Existing uncommitted V21 beta work was preserved in `8906b3c`, with its fixed seed credential replaced by a random one before the checkpoint. The baseline ran on ports 3004 and 8084 against a separate development schema before the feed measurements. No push, deployment or production database change. The application uses **MySQL**, including MySQL-specific allocation triggers. No PostgreSQL conversion was attempted.

| Change | Where to review |
|---|---|
| `e5c072f` | Identity and messaging privacy, photo qualification, reward concurrency, dev-only beta controls |
| `7645f19` | V22, ParticipationService, MatchController, PreparationService, RankingService, web and Flutter reports |
| `80e14ab` | V23, ChallengeController, ContractController, FixtureSchedule, BookingService, PlayerController and integration scenarios |
| `35c59d3` | TeamService checks, revalidation on selection, viewer-scoped profile overview, Springdoc export |
| `f9a1f2f` | Flutter contracts, match preparation, profile, checklist and widget coverage |
| `504bab5` | Both teams required on legacy player reports and before verification |
| `2a67098` | Web feed, profile, challenges, bookings, home, matches, contracts, responsive styling and browser tests |

Use `git diff --stat 8906b3c..HEAD` for all files. The refreshed [OpenAPI export](docs/openapi.json) has 191 paths including development endpoints. The production profile excludes development-only routes.

## Requirement and risk matrix

Priority reflects the effect of a failure. **Pass** covers the cited checks only. **Partial** identifies a tested subset, a missing workflow or an unresolved condition. **Not tested** means there is no direct result from this pass. P denotes PlayGridIntegrationTest, C denotes ReleaseCertificationIntegrationTest, R denotes RewardsAndRemindersIntegrationTest, B denotes BetaCommunityIntegrationTest, S denotes AdversarialSimulationTest and W denotes the Chromium Playwright suites.

| Area and implementation | Priority | Evidence | Status and limits |
|---|---|---|---|
| Registration, sign-in, JWT, refresh, sign-out, onboarding and settings | High | P, W registration, interrupted setup, theme, captain and owner switch | Partial. Expired token races across tabs, recovery and all invalid-input cases remain untested |
| Profile identity, privacy, discovery, availability and media | High | PlayerController, MessagingController, P profile search/private reads, C customization, W profile and gallery | Partial. Current and former membership, pinned highlights and sport summaries are implemented. No full crop editor or independent player sportsmanship/reliability rating source |
| Profile progress, ledger, cosmetics, quiet hours, snooze and reminders | High | R four tests, W achievement count, Flutter profile reads server steps | Pass for grant, spending, persistence, concurrent evaluation, opt-out, completion and stage checks. Real push delivery untested |
| Community search, sport and geographic scope, post create/edit/delete, images, following, sharing, likes, comments, replies, bookmarks | High | P cricket/feed, FeedRankerTest, S, W community, photo removal and feed pagination, six replay trials | Partial. Like rollback measured. No exhaustive slow-network matrix for editing, nested replies, share targets or follows |
| Reports, blocks, muting and visibility | High | P blocked DM, hidden posts, profile access, SocialController filters | Partial. Full moderation queue, delayed cache invalidation and private attachment authorization across all roles untested |
| Synthetic activity and analytics boundaries | Critical | B creates 100 accounts, repeats the batch and checks cleanup. R synthetic isolation. Dev/test profiles exclude prod | Pass for tested local batch. No production execution |
| Personal, squad, group and official messages, identity and role loss | Critical | P group restrictions, blocked DM and official identity, W two-way delivery and anonymous actor display | Partial. Message attachments, multi-device unread race and every former role permutation need separate trials |
| Team roles, invitations, recruitment, transfers, three-team limit, plans and clubs | High | TeamService, P membership, invitations, cricket, clubs, C downgrade | Partial. Free downgrade preserves 12 roster members and blocks further adds. All club-cap and transfer races untested. Pricing unchanged |
| Sport flexibility and individual courts | High | P cricket 8 per side, football, badminton and court restrictions, Flutter sport picker | Partial. No end-to-end league per sport. Named team lineups use a configurable size. Individual scheduling remains separate |
| Challenge discovery, applications, eligibility, targeted invites and fallback | Critical | P filtered challenge, duplicate application and acceptance, outsider view, W IST date filter | Pass for booked journey. Unbooked listings need a separate venue arrangement |
| Versioned contracts, venue confirmation, expiry, contention and cancellation | Critical | P applications, revoked representative, v1 to v2 reapproval, linked game cancellation, C expiry, S competing applicants, Android application and acceptance | Partial. First team slot links automatically. Recurrence, replacement and all later series slots still need coordination |
| Lineup approval, substitutions, geofence, venue assistance and start | Critical | P stale/outside/inaccurate positions, independent assistance, duplicate and premature start, substitute | Partial. Real denied permissions, GPS drift, offline recovery and spoof resistance require physical-device testing |
| Result locking, actual players, disputes, corrections and one-time progression | Critical | P 8-a-side journey plus separate ranked dispute, C missing attendance and duplicate dispute | Pass for exercised paths. No goals or assists. Legacy aggregates are retained separately from mutually confirmed history |
| Elo, tiers, season, cancellations and administrative losses | Critical | CoreDomainAlgorithmsTest, P 1200 to 1212/1188 and unrelated season zero, two strikes and reversal, S repeated opponents | Partial. Tier thresholds covered. Exhaustive ties, every provisional/championship boundary, state/national promotion and anti-farming controls remain open |
| Discovery, calendar, capacity, holds, confirmation, staff, cancellations and collisions | Critical | P quote, hold, expiry, triggers and staff revocation. C overlap/midnight races. W owner review | Pass for exercised flows. Time-zone/device calendar permutations and comprehensive attribution analytics remain open |
| Contributions, manual claims, partial payments, overpayment and ledger | Critical | P separate venue and share receipts, C concurrent payments, W direct claim pending review | Pass for local accounting. No bank verification, automated refunds, platform fee or live payments |
| Owner, administrator and VenueGuard | Critical | P scoped devices, synthetic observations, deduplication, agent revocation, evidence access/expiry. W owner opens evidence. Temporal rules and edge tests | Partial. No real footage, detector validation, live camera setup or comprehensive workspace usability study |
| Design, accessibility and rendering | Medium | W responsive and theme flows, screenshots, nine Flutter tests and Android API 37 | Partial. Narrow layouts, larger type and reduced motion sampled. Existing typography, assets and icon library retained. No complete redesign of every screen, screen reader audit or tournament animation suite |
| Transactions, schema, endpoint performance and defensive verification | High | MySQL integration, Flyway V1–V23, object access, application locks and concurrent writes, timings below | Partial. SQL counts per route, full N+1 analysis, all upload attacks, injection, CSRF, XSS and secrets audit remain untested |
| Physical Android performance and sustained low-memory use | High | No physical 3–4 GB phone connected | Not tested. No profile-mode handset frame timings or long-session jank claim |

## Defects, reproduction and verification

| Severity | How to reproduce on the earlier implementation | Change and evidence |
|---|---|---|
| Critical | Load the overview, direct photo or cover of a private player from a different account. Start a DM to that profile. | Central viewer checks, block checks, no-store media, private preference filtering and DM restrictions. P profile paths and C ownership |
| Critical | Check in, then move a starter to the bench and agree a score. Previously attendance alone could count as an appearance. | Store separate played lists, validate eligibility, require independent representatives and reject one-sided or empty reports. P cricket and ranked tests, C legacy fixture |
| Critical | Mark an unplayed contract fixture completed, attach a new slot after acceptance or submit on an old version. | Lock the agreement, require reapproval and take linked results from Match Centre. P and C state transitions |
| High | Reuse a team application after removing the representative or compete for the same opponent. | Require current permanent team rights, recheck shared membership, lock the selection, supersede competing applications. P and S |
| High | Schedule the same side twice using different pitches. Cancel a booking behind a linked game. | Ordered team locks, interval queries, booking checks, linked cancellation and synchronization. P, C and S. Existing resource triggers retained |
| High | Submit discrepant participants, then correct the score before resolving participation. | Moderator verification fails while participants differ. Captains reconcile attendance without rewriting submitted scores. P checks revision, dispute, correction and bench exclusion |
| High | Recompute two active seasons of one format after one ranked result. | Season/team aggregation isolates assigned results. P expects 1 game and 0 respectively. Serialized replay prevents concurrent global corrections |
| High | Set photo URL metadata without an upload, race four reward evaluations, then remove and restore fields. | Require stored images, serialize first reward creation, retain unique claims and ledger keys. R includes wallet, preference and duplicate reminder assertions |
| High | Use a known synthetic login, or try to manage beta data outside admin scope. | Randomized credentials, blocked beta login/refresh and restricted controller profiles. B verifies the seed and cleanup. A live prod environment was not used |
| Medium | Finish a profile and inspect the unearned Fair Play emblem. | Show server participation claims only, plus personal membership history and mutually confirmed game totals. P and W |
| Medium | Toggle a reaction ten stories down on a CPU-throttled phone viewport. | Memoized story rendering and stable callbacks. See matched trials |
| Low | View a full-height challenge filter stack on a 360 px phone. | Compact two-column phone grid, responsive terms and keyboard-accessible controls. W |
| High | Retry a test voucher key from another account. Check whether the same voucher is returned. | Scope retries to owner, reject a changed product, restrict simulated vouchers to dev/test outside prod. R uses the same key from two owners |
| High | Search for a team below 100, or use a current member outside page one. | Rank before filtering, page results and return remaining memberships separately. C creates 106 rows and checks place 105, provisional status and both broader scopes |

### Two-team acceptance

The cricket integration case begins with a confirmed synthetic reservation and a challenge. It checks filtered discovery, duplicate applications, a single selection, a locked team size, revised rules, stale approval, invalid starters and substitutes, confirmations, poor/stale/outside location, duplicate check-in and venue assistance. A promoted substitute needs their own check-in before start. Both managers submit matching 48–40 reports. The replaced player receives no appearance. The separate contract journey attaches a slot after v1, rejects stale approval, accepts v2, creates a linked match and cancels it. The ranked test uses an assigned fixture. The friendly journey cannot earn district points.

On the API 37 emulator a synthetic captain saw an empty market, refreshed and opened a football offer for five per side, applied, and accepted v1 after the organizer selected the team via API. The host read the pending application. The subsequent API read returned both approvals, `AWAITING_VENUE_CONFIRMATION` and no linked fixture. The emulator briefly showed an Android System UI unresponsive dialog during simultaneous builds. Waiting restored it. This was a debug run on the earlier pilot APK, before the Arena changes.

## Measurements

[Raw matched trials](docs/release-evidence/pilot-feed.json) use Chrome 159.0.8154.113 on the same Windows host, 360×800, fourfold CPU throttling, loopback, Captain A and the same 16 filtered synthetic posts. `web/tests/pilot-feed.cjs` clicks story 11, waits for the request and the enabled button, opens and closes replies inline, reloads, checks persistence, aborts the next Like and checks rollback. Each trial restores the original reaction. The measured interval includes browser automation and scheduling. The trial uses inline close, so browser-history Back is untested here.

| Sample | Settled ms | HTTP response start ms | Scroll shift px | Post-GC JS heap bytes |
|---|---|---|---|---|
| Baseline | 546 / 372 / 523 | 44 / 14 / 21 | 0 / 0 / 0 | 5326208 / 5310644 / 5177288 |
| Pilot feed change | 285 / 100 / 107 | 37 / 24 / 38 | 0 / 0 / 0 | 5260128 / 5285412 / 5063932 |

Median settled latency moved from 523 to 107 ms. HTTP response start moved from 21 to 37 ms. The browser change was faster in these trials. There is no basis for an API improvement claim or a real-device prediction. This comparison predates the additional clips and follow work. [Browser sampling](docs/release-evidence/pilot-browser.json) records DOM load and first contentful paint in ms, request counts and horizontal overflow. These single local samples are diagnostics only. No Core Web Vitals field study was run.

The 90-day S simulation used seed 20261229090. Reconciliation reported 1,041 total accounts including fixtures and test actors, 99 teams, 1,529 bookings, 4,500 posts, 9,059 reactions, 2,500 comments and 10,000 messages. Internal elapsed time was 145,210 ms. Feed p50/p95 in ms was 6/8 for personalized, 4/5 latest and 7/9 district. S found one simultaneous selection winner. Repeating eight assigned wins against one opponent gained 76 Elo. Schedule diversity remains important. This simulation ran before the final authority, QR and Arena changes. Some scenarios are informational, including absent account deletion.

### Evidence

The earlier pilot screenshots cover [profile](docs/release-evidence/pilot-profile-360.png), [challenge filters](docs/release-evidence/pilot-challenges-360.png), [contracts](docs/release-evidence/pilot-contracts-768.png), [community](docs/release-evidence/pilot-community-1366.png) and [Android terms](docs/release-evidence/pilot-android-contract.png). The Android image shows a synthetic offer. The final presentation is recorded separately below.

## Reproduction and verification

Run locally from the repository root in PowerShell. Use throwaway MySQL schemas, loopback-only JDBC URLs with UTC and `createDatabaseIfNotExist=true`, and gitignored credentials as described in the README. The pilot used `playgrid_test` for the normal suite, `playgrid_sim_pilot30` for the simulation and `playgrid_qa_dev` for the UI. Arena used `playgrid_arena_test` and `playgrid_arena_dev`. Do not point these commands at an existing venue database. Both development profiles and browser tests write synthetic data.

The local Maven copy isolates Java 20 compilation from the IDE class directory. It changes only the build directory and is ignored by Git. A normal checkout may use `pom.xml`. Select the corresponding `TEST_DB_URL` in separate shells.

```powershell
Set-Location backend
$pom = (Get-Content -Raw pom.xml).Replace('<build>','<build><directory>${project.basedir}/target/qa</directory>')
[IO.File]::WriteAllText((Join-Path (Get-Location) 'target-qa.xml'),$pom)
mvn -f target-qa.xml test "-Dmaven.compiler.release=20"
# Separate simulation shell with a fresh TEST_DB_URL
$env:PLAYGRID_RUN_SIM='true'
mvn -f target-qa.xml test "-Dtest=AdversarialSimulationTest" "-Dmaven.compiler.release=20" "-Dspring-boot.run.jvmArguments=-Xmx320m"
# Separate dev shell with DB_URL pointing to the disposable UI schema
$env:SERVER_PORT='8084'
$env:PLAYGRID_ALLOWED_ORIGINS='http://localhost:3004,http://127.0.0.1:3004'
mvn -f target-qa.xml spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20" "-Dspring-boot.run.jvmArguments=-Xmx320m"
```

```powershell
Set-Location monitoring-agent
mvn test "-Dmaven.compiler.release=20"
Set-Location ../mobile
flutter.bat analyze --no-pub
flutter.bat test --no-pub -r expanded
flutter.bat build apk --debug --no-pub --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8084/api/v1
adb -s emulator-5588 install -r build/app/outputs/flutter-apk/app-debug.apk
Set-Location ../web
$env:PLAYGRID_BUILD_DIR='.next-qa'
$env:NEXT_PUBLIC_API_BASE_URL='http://localhost:8084/api/v1'
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run build
npm.cmd run start -- --hostname 127.0.0.1 --port 3004
# In another web shell
$env:PLAYGRID_WEB_URL='http://localhost:3004'
node tests/pilot-feed.cjs
npx.cmd playwright test --workers=1
node tests/pilot-screens.cjs
```

**Pilot results** — Spring Boot 3.5.16, JDK 20.0.1 and MySQL 9.7.1. 28 active backend tests passed and one simulation was gated by default. The isolated simulation passed separately. The monitoring agent passed both tests. Flutter analysis, nine Flutter tests and a debug APK build passed. Web lint, strict TypeScript, production build and 7 browser tests passed. Shared first-load JS was 103 kB. Next warned about its ESLint plugin. Logs were kept out of Git because local server output can include sensitive configuration.

The first browser pass failed on an exact label locator and the owner simulation timeout. A subsequent run exposed the omitted false duplicate field on successful simulation, plus a registration timeout. The tests now use the accessible combobox role, wait for actual HTTP responses, verify acceptance and event identity, reject an explicit duplicate and still inspect the rendered private evidence. An earlier run logged a Tomcat request recycling diagnostic. Sustained SSE connection churn has not been certified.

Local diagnostic files include `backend/target/qa-verify.log`, `backend/target/qa-sim.log`, `monitoring-agent/target/qa.log`, `web/before-qa.log`, `web/after-qa.log`, `web/build-qa.log`, `web/e2e-qa.log` and `mobile/build/*-pg2.log`. They are intentionally local. No raw device trace or continuous profiler was captured.

## Arena Signature follow-up

A later local commit `bd59631` and additional source changes appeared after the pilot runs. The existing changes were checkpointed separately in `143c8ab` before extending them. Existing V24 demo voucher tables remain intact. V25 adds player-selected styles and district standing change history. V26 adds team photo albums, their thumbnails and indexes. The data model preserves older public gallery posts. Membership controls private album access on every image request. Roll forward with Flyway and take a backup before using any non-disposable database. Older clients must supply playedUserIds to submit a team result.

| Requirement | Implementation and verification | Remaining scope |
|---|---|---|
| Arena Signature and rank symbols | Web and Flutter colors, original matching vector silhouettes for five tiers, static rank badges with no continuous animation, responsive team table and podium | No full tournament sequence or design audit for every role |
| Team board | SQL window order before filtering, top 100 plus memberships, pagination, district history, recent form, tier and search. C validates a 106-team fixture | State/national compare active district seasons with matching dates, country and format. One season per district. No separate promotion league or individual leaderboard |
| Player identity | Server allowlist, primary plus two secondary labels, editable and removable, no competitive effect. C covers persistence and invalid input | Style editors on web and Flutter. Broader public presentation remains incomplete |
| Team gallery | Web albums with captions, member visibility, feature and cover controls, sequential file upload, retry, thumbnail-first rendering, swipe and arrow keys. Server requires an authorized representative | 48-image pages, album grouping within page, native viewing, zoom, swipe, cover and featured controls only or fixture foreign key. Paused files stay in the current tab |
| Community and messaging | User-scoped drafts, preview and identity composer, ranked feed and reply controls, separate chat and official identity workflows | Full polls, multi-photo social posts, quote/repost, every chat retry and reconnection case remain incomplete |
| Pilot safety | Synthetic test vouchers are restricted to dev/test and excluded from prod. Test-mode prices do not alter a booking. Each retry is scoped to its owner | Vouchers have no bank or merchant integration |

### Results on the Arena changes

| Check | Result | Limits |
|---|---|---|
| Backend, real MySQL and Flyway V26 | 32 tests, 31 passed and one skipped. Includes ranking across pages, invalid styles, voucher retries, album visibility, original and thumbnail denial for outsiders, duplicate photo retries and deletion | Long simulation was opt-in and ran on the earlier version. No capacity guarantee |
| Chrome with the production Next build | All 10 tests passed in the final combined run (2.1 minutes). TypeScript and standalone ESLint passed. Next.js warned that its ESLint plugin was not detected. The first pass caught an account hydration race on Challenges. The form now waits for the session before accepting a day. The 2 January 2027 date filter sends midnight boundaries in IST. Updated stale test selectors for the Badminton tab, legacy gallery and Delete button | The 106-team UI fixture intercepts responses. Server positions were tested separately on MySQL. The private album and style tests use real loopback API calls |
| Flutter analysis and tests | Analysis clean. All 18 tests passed, including both themes with 1.35× text on the leaderboard, style ordering and removal, and album filtering, read-only and error states | Widget tests use synthetic inputs. The current native build was not reinstalled on hardware. No native upload or deletion, physical GPS trial, device frame-time trace or full screen-reader pass |
| Browser sampling | [Six viewports and routes](docs/release-evidence/arena-browser.json) across phone, landscape, tablet and desktop. No document overflow or HTTP error was observed in that capture | Snapshot only. No exhaustive keyboard, network loss, large type or contrast audit |

[Three Arena reaction trials](docs/release-evidence/arena-feed.json) recorded 247, 248 and 109 ms until the Like button settled, a median of 247 ms. HTTP response start was 44, 41 and 25 ms, median 41 ms. No scroll shift occurred. Other tests were running on this host. This is higher than the earlier 107 ms pilot median. Treat the numbers as diagnostics, with no isolated attribution to any one change. The MySQL suite recorded p50/p95 in milliseconds of 3/68 for contracts, 16/205 for player discovery and 9/88 for team discovery.

Web captures include the [leaderboard](docs/release-evidence/arena-standings-360.png), [profile](docs/release-evidence/arena-profile-360.png), [team](docs/release-evidence/arena-teams-768.png), [home](docs/release-evidence/arena-home-1366.png) and [community](docs/release-evidence/arena-community-1366.png). Flutter widget captures show the [team overview](docs/release-evidence/arena-mobile-team-overview.png), [dark tier marks](docs/release-evidence/arena-mobile-tiers-dark.png) and [light tier marks](docs/release-evidence/arena-mobile-tiers-light.png). They use synthetic fixtures.
