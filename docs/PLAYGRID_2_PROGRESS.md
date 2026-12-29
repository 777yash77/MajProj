# PlayGrid 2.0 engineering log

## 1 • Audit, 29 December 2026
Spring Boot / MySQL with UUID CHAR keys, V1–V10, Next App Router and Flutter. Retain the actual MySQL deployment and its allocation triggers. The PostgreSQL reference in the brief doesn't match this checkout. Retain internal format keys for historical standings and court singles/doubles. Existing onboarding stores six sport preferences, but booking and team pickers expose legacy sizes. Only demo seeding provisions most sports. Fixture lineups are unused. QR can lead directly to scores. Official chat trusts stale member rows and discloses actors. Feed is capped at 30 with unscoped audience selection and a toggle race. Web has local Manrope/Barlow, turf photography, themes and notification SSE. Flutter SDK located via android/local.properties.

Local production home baseline with existing servers on 3000/8080. Chrome, fresh context, no throttling, 800px tall, median of three runs via web/tests/measure.cjs. At width 360, LCP 144 ms, CLS 0.000098, subresources 260739 bytes. At 1366, LCP 112 ms, CLS 0.000205, subresources 310391 bytes. No horizontal overflow. These are local lab readings only.

## 2–4. Database, preparation and administration

Flyway runs V11–V15 on the existing MySQL schema. Back up and rehearse on a copy before upgrading a shared environment. Keep the old migration checksums. The isolated demonstration and integration schemas were used here.

| Migration | Changes |
| --- | --- |
| V11 | Request size, venue radius, fixture versions and conditions, attendance preparation states, starter/substitute and participation fields, overlap and scheduler indexes |
| V12 | Unique active administrator slots 2 and 3 alongside the primary captain, venue conversation FK, mute, private JPEG, retry key and history indexes |
| V13 | current_chat_access SQL view derives team and booking staff access from current roles and enforces personal blocks |
| V14 | Follows, bookmarks, reply parents and feed, comment and reaction indexes |
| V15 | Provision missing sports, internal format keys and plan catalog without depending on demo accounts. Tennis was provisioned by V9 |

**Upgrade decision.** For teams with over two active co-captains, V12 retains the two earliest memberships by joined_at then id. Other co-captains become ordinary members. No membership is deleted. Review affected teams with this preflight query before V12.

```sql
SELECT team_id, COUNT(*) AS active_deputies
FROM team_memberships
WHERE role='CO_CAPTAIN' AND status='ACTIVE'
GROUP BY team_id HAVING COUNT(*)>2;
```

- The players see Cricket, Football, Volleyball, Basketball, Tennis and Badminton. Internal format IDs preserve historical statistics and eligibility. Singles and temporary doubles use court invitations. Team sport organisers specify numbers, rules, scoring, instructions and competitive intent. Legacy format codes, old team names and free-text titles can still contain sizes.
- Use a confirmed future booking to define venue, start, duration and price. The server checks approval, resource, sport, booking owner or team, availability and capacity for both squads including substitutes. The agreement accepts 2–30 starters and 0–20 substitutes per side, subject to the roster, plan and venue limits. Competitive intent alone cannot issue ranked credit. Booking and payment remain separate.
- The home representative creates a draft via `POST /api/v1/preparation`. A changed version requires fresh opposing approval, new lineups and new attendance. The two teams select active permanent players and invitees respond individually. The service locks the fixture and player rows, checks overlaps with team and court games and counts confirmed active starters. A promoted substitute must be verified. See [states](STATE_MACHINES_AND_PERMISSIONS.md) and [OpenAPI](openapi.json).
- PlayGrid Check-In takes a one-time position. The default radius is 100 m. Venue owners can set 25–500 m. The backend accepts observations up to 45 seconds old, with 5 seconds of future clock tolerance. Accuracy must be positive and at most the smaller of 50 m or half the radius. Haversine distance plus accuracy must fit inside the radius. The window runs from 30 minutes before the booked start to 15 minutes after, capped by the end time. An administrator can start within that window once all required starters are verified. A scheduler checks transitions every 15 seconds. Verified matches use the existing result and dispute machinery.
- Coordinates are compared in memory. The attendance record captures method, time and verifier. Independent authorised venue staff can verify a confirmed player in person with an audited reason. GPS is spoofable. Venue approval is the trust boundary for the venue coordinates. Historical SCHEDULED and CHECK_IN_OPEN fixtures retain their QR path.
- The captain appoints and removes administrators. Official messages return team identity and keep the actor internally. Revocation affects subsequent authorisation checks. SSE tells clients to reload authorised data. It does not grant permission to the underlying object.

## 5–6. Messaging and community

- Dedicated Messages for player, permanent squad, official team and booking-related venue threads. Inbox search, unread counts, background updates, mute, personal blocking, private photos, retries, reports and a moderator review path. Web supports responsive panels, 40-message history pages and anchored scrolling. Personal and official conversations reuse existing history.
- Community supports personal, team and club posts, photographs, comments and replies, direct links, edits, deletion, reporting, following and bookmarks. Explicit desired-state APIs and uniqueness constraints guard against duplicate likes. Clients update individual stories without reloading the route. Public post photos and private conversation attachments have distinct access paths.
- For You ranks a keyset page of at most 20 permitted posts, newest first by creation time then ID. The cursor always points to the oldest chronological row in that page. The backend filters audience, blocks, removals and the viewer’s open reports before ranking. Latest gives chronological order. Other filters include Following, District, State, National, Saved, sport, author and text including hashtags.
- The eight defaults for `playgrid.feed.weights` are `12,18,8,3,4,6,24,9`. Add 12 for selected sport, 18 for follow, 8 for local district or 3 for the same state, 4 for team/club activity or invitation/result/highlight and 6 for previous likes in that sport. Add up to 24 points for recency, decaying one per elapsed hour. At each selection subtract 24 per already selected post by that author and 9 per post in that sport. Diversity operates within the current page. No inferred personality data is used. See FeedRankerTest and the tied-timestamp pagination case in PlayGridIntegrationTest.

## 7–9. Clients

- Next.js uses local fonts, responsive WebP sports photography, vector icons, light/dark styles, reduced-motion CSS, dedicated Match Centre and Messages, contextual navigation and VenueGuard severity cues. The compact sport tiles use a 192-pixel image candidate alongside the 384-pixel source. Venue discovery and team summaries use bounded queries and batch reads.
- Flutter has sport photography, themed onboarding, match agreement and lineup screens, native Android single-location and image pickers, messaging, paged community, live updates and bounded image caching. Sensitive tokens retain secure storage. The Android debug build targets the emulator host on port 8082.
- Captures include [desktop Home](screenshots/pg2-1366-home.png), [narrow Match Centre](screenshots/pg2-360-matches.png), [tablet Community](screenshots/pg2-768-community.png) [dark mode chat](screenshots/pg2-chat-dark.png) and [Flutter sport selection](screenshots/pg2-flutter-dark.png).

## 10. Verification on 29 December 2026

| Check | Result |
| --- | --- |
| Backend Maven, JDK 20 compatibility, local MySQL 9.7.1 | 15 tests passed including four integration scenarios |
| Monitoring agent | 2 tests passed |
| Next.js | TypeScript, ESLint and production build passed. 23 static pages |
| Chrome Playwright | 6 passed in 37.3 s. Checked horizontal overflow for 13 routes at 360, 768 and 1366 px |
| Flutter | Analyzer clean, 8 tests passed, Android debug APK assembled |

The eight-a-side cricket integration scenario creates synthetic accounts and a confirmed booking fixture. It exercises independent approval and revision, administrator limits, representation and revocation, private moderation, duplicate selection, invitations, notification recipients, out-of-range, stale and imprecise location, duplicate check-in, assisted verification, premature start rejection, replacement and successful start. It also checks idempotent reactions and 25 distinct results across recommendation pages. Other scenarios cover booking overlap triggers, payment coordination, rankings, court invitations and scoped VenueGuard operations.

Chrome exercises registration and resume, multisport preferences, theme persistence, cricket selection, captain matchmaking, hold, test claim and owner review, simulated incident evidence, gallery upload/removal, two live official chat sessions and 23 posts across cursor pages with an open discussion. Fixes during checks included a gallery hydration race and a conversation selection race when there was already history. The final chat test checks the chosen thread and sender delivery as well as the recipient preview and reply.

### Homepage performance

These are local production-build lab results. Chrome used fresh sessions at 800 px height with three samples per width. Resource Timing totals exclude the main document and any transfers the browser does not expose. The earlier and isolated preview servers have different synthetic databases. No horizontal overflow was measured.

| Width | Median LCP before → after | CLS before → after | Subresources in bytes before → after |
| --- | --- | --- | --- |
| 360 px | 144 → 108 ms | 0.000098 → 0.000098 | 260,739 → 298,747 |
| 1366 px | 112 → 128 ms | 0.000205 → 0.000192 | 310,391 → 348,399 |

[Mobile Lighthouse 12.8.2](pg2-lighthouse.json) ran once per build with simulated throttling on localhost at 412 × 823. Performance stayed at 96 and automated accessibility at 100. Total blocking time decreased from 137 to 40.5 ms. LCP rose from 2.51 to 2.73 s and missed the 2.5 s goal. CLS stayed at 0.000081. Full transfer weight increased from 272,313 to 326,166 bytes. The first version of the new page transferred 412,862 bytes. Limiting the small-screen thumbnails and enabling Next's experimental inlineCss reduced transfer weight in that test, with no measurable LCP benefit. The stylesheet now adds to the HTML document. Recheck this tradeoff on repeated navigation before rollout.

Reproduce using npx.cmd lighthouse@12.8.2 with the local homepage, --chrome-flags="--headless=new" and --only-categories=performance,accessibility. The reported total blocking time is a lab measurement. Field INP is unmeasured. A single audit cannot establish a speedup or accessibility compliance across the application.

## Launch and repeat verification

Use the local MySQL configuration in the [README](../README.md) with an isolated development database and a separate playgrid_test database. Do not put credentials in source control. Run each block from the repository root in a separate PowerShell terminal. Maven applies migrations on application startup. Omit the release override on Java 21.

```powershell
Set-Location backend
mvn spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"
```

```powershell
Set-Location web
npm.cmd ci
npm.cmd run dev
```

```powershell
Set-Location mobile
flutter pub get
flutter run --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
```

The defaults are localhost ports 3000 and 8080. This run left the existing processes on those ports untouched. The separate local preview uses localhost ports 3002 and 8082 and a synthetic playgrid_pg2_dev schema. Set SERVER_PORT, DB_URL and PLAYGRID_ALLOWED_ORIGINS on the backend and NEXT_PUBLIC_API_BASE_URL before building the web client for alternate ports. Set PLAYGRID_BUILD_DIR to .next-pg2 for both build and start to isolate the web output. The temporary Maven build descriptor used the same pom with output redirected to target/pg2 to avoid the IDE's concurrent JDK 21 output. Neither the descriptor nor the alternate build directory is needed for normal development.

At the preview, visit [Login](http://localhost:3002/login) and use the development accounts selector. Open separate browser profiles for Captain A and Captain B to exchange official messages. Use a confirmed slot and independent teams of the same sport to prepare a match. The debug APK uses Android emulator host 10.0.2.2 and port 8082. For a different backend rebuild using the corresponding API base URL. Mobile devices require a reachable endpoint.

For regression checks, run `mvn test` in backend and monitoring-agent with the same release override on JDK 20. Run `npm.cmd run typecheck`, `npm.cmd run lint`, `npm.cmd run build`, then with the web and API servers running, `npx.cmd playwright test --workers=1` and `node tests/measure.cjs` from web. PLAYGRID_WEB_URL selects the URL. Browser tests use synthetic development records and must only run against a disposable development instance. In mobile run `flutter analyze`, `flutter test` and `flutter build apk --debug`.

## Remaining work

- Run the mobile workflows on real Android hardware, including permission denial, accuracy, device back behaviour, intermittent networks, large text, screen readers and long sessions. The native platform channel is Android-specific. Neither physical GPS nor long-session frame rate, memory and field INP are verified here.
- Bring remaining Flutter authoring, edit and moderation controls to web parity. Extend secondary owner, club, subscription, admin and settings workflows and visual coverage. Conversation mute is available. Cross-channel notification preferences and comprehensive workspace settings are incomplete.
- Exercise all participant roles through devices for the entire booking, check-in, start and score flow. The automated match scenario uses the services with synthetic positions. Stress simultaneous substitutions and bookings, legacy migration on a representative snapshot and multiple backend instances before a commercial rollout.
- Add long-session feed eviction and deeper history. The current feed uses progressive rendering with retained loaded pages. Inbox listing and comment threads have 100-item caps. Search and diversity operate on bounded results. No shared cache of personalised data. Public photo requests recheck access and removal.
- Do not infer live incident detection from the development simulator. VenueGuard evidence remains private and requires human review. No unapproved CV model, real transfer of funds, real payment processing or emergency dispatch was introduced.
