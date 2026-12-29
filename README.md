# PlayGrid — Local Sports Ecosystem MVP & VenueGuard

PlayGrid is a modular-monolith sports ecosystem connecting adult players, teams, clubs, captains, and venue owners across **Coimbatore district and Pollachi, Tamil Nadu, India** (fictional synthetic seed data).

Start with the [PlayGrid 2.0 changes, migration notes and verification](docs/PLAYGRID_2_PROGRESS.md).

See the [code changelog](docs/CHANGELOG.md), [design system](docs/DESIGN_SYSTEM.md) and [UI verification report](docs/UI_REPORT.md) for the current delivery and outstanding work.

## Architecture Overview
- `backend/` — Java 21 (with automatic JDK 20 compatibility profile) + Spring Boot 3.5.16 + Maven + MySQL 8.4 / 9.x (InnoDB, `utf8mb4_0900_ai_ci`) + Flyway + Spring Security (JWT + HttpOnly refresh cookie) + OpenAPI/Swagger.
- `web/` — Next.js 15 (App Router) + TypeScript + Tailwind CSS with shared design tokens, local fonts, two themes and responsive navigation.
- `mobile/` — Flutter + Dart (Android-first, Material 3, Riverpod, `go_router`, Dio, `flutter_secure_storage`).
- `monitoring-agent/` — Optional Java edge worker for **PlayGrid VenueGuard** (strict scheme/host allowlist, truthful `DETECTOR_UNAVAILABLE`, synthetic replay CLI).
- `infra/` — Docker Compose (MySQL 8.4 with `utf8mb4_0900_ai_ci`, optional MinIO object storage profile).
- `docs/` — Architecture, ERD, state machines, permissions matrix, VenueGuard safety & limitations, demo script, implementation status, matchmaking benchmark, and Codex handoff.

## Prerequisites & Local Modes
- **Backend:** JDK 21 recommended (JDK 20.0.1 builds automatically via `jdk20-compat` Maven profile), Maven 3.9+.
- **Database:** Local MySQL 8.4 / 9.x (verified on MySQL `9.7.1`, InnoDB, `utf8mb4_0900_ai_ci`) **OR** Docker Compose (`infra/docker-compose.yml`). Store local credentials in gitignored `.env` and `backend/src/main/resources/application-local.yml` (never commit secrets).
- **Web:** Node.js 22+ and npm.
- **Mobile (optional):** Flutter 3.50.4 with Dart 3.14.4 was used for analysis and testing. APK packaging also requires the Android SDK and NDK.

## Quick Start (Windows PowerShell)

### 1. Start Database (Option A: Local MySQL or Docker)
If running MySQL locally, ensure `playgrid` and `playgrid_test` can be created/accessed and place credentials in `.env` (copy from `.env.example`) or `backend/src/main/resources/application-local.yml`. Or start MySQL 8.4 via Docker:
```powershell
docker compose -f infra/docker-compose.yml up -d
```

### 2. Start Backend (`dev` profile)
```powershell
./scripts/dev-start.ps1
```
(Or: `cd backend; mvn spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"`.)
Backend listens on `http://localhost:8080`. Swagger UI: `http://localhost:8080/swagger-ui.html`. OpenAPI JSON: `http://localhost:8080/api/v1/openapi`.

### 3. Start Next.js Web Client
```powershell
cd web
npm install
npm run dev
```
Open `http://localhost:3000`.

### 4. Run Flutter Mobile Client (requires Flutter SDK)
- **Android Emulator** (uses host alias `10.0.2.2`, NOT `localhost`):
  ```powershell
  cd mobile
  flutter pub get
  flutter run --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
  ```
- **Physical Android Device** (same LAN):
  ```powershell
  flutter run --dart-define=PLAYGRID_API_BASE_URL=http://<YOUR_PC_LAN_IP>:8080/api/v1
  ```

### 5. Run Tests
```powershell
# Backend unit + real MySQL integration & concurrency tests
cd backend; mvn test "-Dmaven.compiler.release=20"

# Optional VenueGuard edge agent unit tests
cd monitoring-agent; mvn test

# Web typecheck + production build + Playwright E2E (with backend + web running)
cd web; npm run typecheck; npm run build; npx playwright test

# Flutter (when SDK is installed)
cd mobile; flutter analyze; flutter test
```

### 6. Reset Dev Data
```powershell
./scripts/reset-dev.ps1
```
(Removes `.playgrid-data/` local storage and prints the MySQL command to reset `playgrid`; if using Docker Compose, run `docker compose -f infra/docker-compose.yml down -v`.)

## Important Safety & Pilot Disclaimers
- **Synthetic Data Only:** All seeded venues, accounts, teams, posts, and camera events are fictional.
- **Direct UPI / Test-Manual Payments Only:** PlayGrid holds **no funds**, debits **no bank accounts**, takes **no booking commission**, and executes **no automated refunds**.
- **VenueGuard Assistive Monitoring:** Demo mode uses clearly labelled `SIMULATED` events. No facial recognition, person re-ID, audio eavesdropping, public exposure, or automated emergency calls exist. See [docs/VENUEGUARD_SAFETY_AND_LIMITATIONS.md](docs/VENUEGUARD_SAFETY_AND_LIMITATIONS.md).
- **Demo Credentials (DEV ONLY, disabled in `prod`):** See [docs/DEMO_SCRIPT.md](docs/DEMO_SCRIPT.md).
- **Not Production Ready:** Requires security review, legal/privacy review, real payment gateway integration (if desired), and validated edge CV model testing before live commercial deployment.
