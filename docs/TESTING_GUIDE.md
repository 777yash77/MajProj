# PlayGrid Testing Guide

## 1. Backend Unit & Real MySQL Integration Tests (`playgrid_test`)
Ensure MySQL is running and `playgrid_test` is accessible via `.env` / `TEST_DB_URL` / `application-local.yml`.
```powershell
cd backend
# If an IDE compiled classes with JDK 21 while Maven uses JDK 20:
Remove-Item -Recurse -Force target\classes, target\test-classes -ErrorAction SilentlyContinue
mvn -B -o resources:resources resources:testResources compiler:compile compiler:testCompile surefire:test "-Dmaven.compiler.release=20" "-Dmaven.compiler.useIncrementalCompilation=false"
```
Suites executed:
- `CoreDomainAlgorithmsTest` (`6/6`) — Elo, Haversine, split rounding, matchmaking logic.
- `MatchmakingBenchmarkTest` (`1/1`) — deterministic `seed=20261229`, `40` teams.
- `TemporalRulesEngineTest` (`3/3`) — VenueGuard cooldown/dedup/rules.
- `FeedRankerTest` (`1/1`) — keyset-page ranking & diversity penalties.
- `PlayGridIntegrationTest` (`5/5`) — real MySQL auth rotation, 3-team cap, booking overlap concurrency & triggers, `₹1,600/₹800`, VenueGuard, court games, series strikes.
- `ReleaseCertificationIntegrationTest` (`7/7`) — BOLA, disputes, contract versioning, payment overpayment, latency probe.
- `RewardsAndRemindersIntegrationTest` (`3/3`) — Scenarios A–J (progressive completion = `200` coins, anti-dup, 5-way concurrent double-spend, insufficient balance, reversal, Elo isolation) + controlled-clock reminder scheduler (`0h/24h/72h/168h/336h/600h`, quiet hours, snooze, dismiss, disable, deactivated, post-100% edit).
- `AdversarialSimulationTest` (`skipped` by default; run explicitly on isolated DB when running large stress tests).

## 2. Optional VenueGuard Edge Agent
```powershell
cd monitoring-agent
mvn -B -o test "-Dmaven.compiler.release=20"
```

## 3. Next.js Typecheck, Lint, Build & Playwright E2E
With backend (`:8080`) and web (`:3000`) running:
```powershell
cd web
npm run typecheck
npm run lint
npm run build
npx playwright test --workers=1
```
Playwright runs against system Google Chrome (`channel: "chrome"`), covering `playgrid2.spec.ts` (`3` tests) and `smoke.spec.ts` (`3` tests).

## 4. Flutter Static Analysis & Tests
```powershell
cd mobile
flutter analyze
flutter test
flutter build apk --profile --target-platform android-arm64
```
