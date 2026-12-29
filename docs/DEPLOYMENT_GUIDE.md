# PlayGrid Deployment & Maintenance Guide

> **Status Note:** PlayGrid is **not** deployed to a public production server yet. This guide distinguishes verified local/build procedures from operator production requirements.

## 1. Verified Build Commands
- **Backend JAR:** `cd backend; mvn -B -DskipTests package "-Dmaven.compiler.release=20"`
- **Web Production Bundle:** `cd web; npm run build; npx next start --port 3000`
- **Android Profile APK:** `cd mobile; flutter build apk --profile --target-platform android-arm64`
- **Database Engine:** MySQL `8.4` (`infra/docker-compose.yml`) or `9.x` (InnoDB, `utf8mb4_0900_ai_ci`, UTC session timezone).

## 2. Required Production Environment (`SPRING_PROFILES_ACTIVE=prod`)
`application-prod.yml` automatically enforces:
- `springdoc.api-docs.enabled: false` and `springdoc.swagger-ui.enabled: false`.
- `playgrid.monitoring.simulator-enabled: false`.
- `playgrid.recovery.dev-log-enabled: false`.
- `playgrid.cookie.secure: true` and `playgrid.cookie.same-site: Strict`.

Operator must supply outside source control:
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (least-privilege DB user, TLS enabled).
- `JWT_SECRET` (Base64-encoded >= 48 random bytes; backend fails fast if default/weak in `prod`).
- `PLAYGRID_ALLOWED_ORIGINS` (exact HTTPS web origin(s)).
- `PLAYGRID_STORAGE_ROOT` or encrypted object storage mount.

## 3. Migrations, Health Checks & Backups
- **Migrations:** Flyway runs automatically (`V1–V20`, `baseline-on-migrate: false`). Never edit already-applied migrations; add `V21+`.
- **Health Endpoint:** `GET /actuator/health` (`{"status":"UP"}`).
- **Backups:** Schedule `mysqldump --single-transaction --routines --triggers playgrid` and verify restoration into an isolated database. (Previously verified dump/restore with all `3` triggers intact on `playgrid_sim_r2`: `9.36 MB` restored in `15.96 s`.)
- **Logs & Monitoring:** Structured SLF4J logs without passwords, tokens, or raw camera URLs; correlation IDs stored in `audit_events`.
- **Rollback:** Roll back application binaries and restore verified DB backup if a schema-breaking issue occurs.
