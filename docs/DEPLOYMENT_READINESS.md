# PlayGrid — Deployment & Recovery Readiness Report

**Date:** 2026-12-29

## 1. Clean-Environment Verification
- **Database Migration (`V1`–`V18`):** Verified against brand-new empty MySQL `9.7.1` schemas (`playgrid_sim_r2`, `playgrid_test`). `V18__catalog_districts_and_perf_indexes.sql` closes the clean-`prod` empty-districts gap (`ADV-001`) using idempotent `INSERT IGNORE`, and `DemoDataSeeder.mkTeam` fixes fresh-`dev` seeding (`ADV-002`).
- **Production Profile Hardening (`application-prod.yml`):**
  - `playgrid.jwt.secret: ${JWT_SECRET}` + startup guard in `JwtTokenService` refuses `DEV_ONLY`, blank, or `< 32`-char secrets in `prod` (`ADV-003`).
  - `playgrid.cookie.secure: true`, `same-site: Strict`.
  - `playgrid.monitoring.simulator-enabled: false`.
  - `playgrid.seed.demo-data: false`.
  - `playgrid.recovery.dev-log-enabled: false`.
  - `springdoc.api-docs.enabled: false`, `springdoc.swagger-ui.enabled: false`.
- **Backup & Restore Verified:** `mysqldump --single-transaction --routines --triggers` (`9,363,543` bytes) restored cleanly to `playgrid_restore_test` in **`15.96 s`** with exact row counts (`1,162` users, `1,557` bookings, `4,500` posts, `10,000` messages) and all **`3` InnoDB triggers** preserved.
- **Health & Error Endpoints (Live Verified on `:8080`):**
  - `GET /actuator/health` → `{"status":"UP"}`
  - Malformed JSON `POST /api/v1/auth/login` → `HTTP 400` RFC 9457 (`code: "INVALID_ARGUMENT"`)
  - Unknown route `GET /api/v1/sports/nope` → `HTTP 404` RFC 9457 (`code: "NOT_FOUND"`)
- **Documentation & Scripts Checked:**
  - Fixed duplicate `### 1.` numbering in [README.md](file:///c:/Users/yaswanth/Downloads/peekabuh/README.md).
  - Checked `.env.example`, `scripts/dev-start.ps1`, `scripts/reset-dev.ps1`, and `infra/docker-compose.yml` (`mysql:8.4` with `utf8mb4_0900_ai_ci`, UTC timezone, `--log-bin-trust-function-creators=1`, optional MinIO profile).
- **Android Packaging:**
  - Fresh arm64 profile APK: [PlayGrid-pilot-arm64-profile.apk](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/build/deliverables/PlayGrid-pilot-arm64-profile.apk) (`30,297,112` bytes / `28.9 MB`, verified containing `lib/arm64-v8a/libapp.so` `10.35 MB` + `lib/arm64-v8a/libflutter.so` `12.14 MB`).
  - Original [PlayGrid-arm64-profile.apk](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/build/deliverables/PlayGrid-arm64-profile.apk) (`28,511,386` bytes, `14:59:03`) preserved intact.
  - Debug APK (`x86_64` + `arm64`) re-installed on `emulator-5588`: `COLD` launch, `0` `FATAL`/`UnsatisfiedLink` errors.

## 2. Pre-Public Deployment Requirements Still Outstanding
1. **TLS / HTTPS reverse proxy** (Nginx / Caddy / Cloud Load Balancer) forwarding `X-Forwarded-For` cleanly for `RateLimitFilter` behind a proxy.
2. **Externalized secrets:** Strong 48-byte Base64 `JWT_SECRET`, managed MySQL credentials, `PLAYGRID_ALLOWED_ORIGINS` locked to the pilot domain.
3. **Production-signed Android release APK / AAB** (currently profile/debug signed; keystore not provisioned).
4. **Redis-backed rate limiting & SSE pub/sub** before scaling beyond a single backend node.
5. **Private object storage (S3 / MinIO / GCS)** replacing local `./.playgrid-data/storage` before multi-node or ephemeral container deployment.
6. **Externalized monitoring/alerting:** Log shipping, uptime probe on `/actuator/health`, automated nightly `mysqldump` backups with off-host retention, and restore drill cadence.
