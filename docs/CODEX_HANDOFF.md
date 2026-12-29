# CODEX_HANDOFF.md — Continuation Guide for ChatGPT Codex

Read [the PlayGrid 2.0 progress log](PLAYGRID_2_PROGRESS.md) first for the new workflows, verification results and open items. The earlier delivery notes below describe the original MVP.

## What Was Built
PlayGrid MVP is organized as a clean monorepo:
- `backend/`: Spring Boot 3.5.16 modular monolith (`com.playgrid.<feature>`), 10 immutable Flyway MySQL migrations (`V1`–`V10`), RFC 9457 `ProblemDetail` errors, JWT + HttpOnly refresh cookie rotation with reuse detection, booking overlap triggers + row locks, transactional outbox + SSE hub, VenueGuard monitoring, deterministic demo seed, unit + real MySQL integration tests.
- `web/`: Next.js 15 App Router + TypeScript strict mode + minimal Tailwind CSS covering all player, captain, owner, VenueGuard, and admin flows.
- `mobile/`: Flutter Android-first client (Riverpod, `go_router`, Dio, `flutter_secure_storage`) wired to the exact same `/api/v1` contract.
- `monitoring-agent/`: Optional Java edge worker with SSRF/scheme allowlist validator, truthful `DETECTOR_UNAVAILABLE` adapter, and synthetic replay CLI.

## Key Files to Know First
- Migrations: `backend/src/main/resources/db/migration/V1..V10__*.sql`
- MySQL JDBC helpers: `backend/src/main/java/com/playgrid/shared/db/DatabaseConfig.java` & `SqlUuid.java`
- Error contract: `backend/src/main/java/com/playgrid/shared/error/GlobalExceptionHandler.java`
- Security & routes: `backend/src/main/java/com/playgrid/shared/security/SecurityConfig.java`
- Venue / VenueGuard object-level auth: `backend/src/main/java/com/playgrid/venue/application/VenueAccessService.java`
- Booking concurrency: `backend/src/main/java/com/playgrid/booking/application/BookingService.java`
- Direct UPI ledger (no double-counting): `backend/src/main/java/com/playgrid/payment/application/PaymentService.java`
- Matchmaking engine: `backend/src/main/java/com/playgrid/matchmaking/domain/MatchmakingEngine.java`
- Elo & standings replay: `backend/src/main/java/com/playgrid/ranking/domain/EloCalculator.java` & `RankingService.java`
- VenueGuard engine & service: `backend/src/main/java/com/playgrid/monitoring/domain/TemporalRulesEngine.java` & `VenueGuardService.java`
- Web API client: `web/src/lib/api.ts`

## Invariants — DO NOT BREAK
1. Keep all business rules inside `backend/`. Do not re-implement booking checks, pricing, Elo, split rounding, or VenueGuard auth in web/mobile clients.
2. Never remove `trg_alloc_no_overlap_ins`/`trg_alloc_no_overlap_upd` on `booking_allocations` or `SELECT ... FOR UPDATE` on `resources`.
3. Never set `counts_as_venue_receipt = TRUE` on `MATCH_SHARE` obligations.
4. Keep `MAX_PERMANENT_TEAMS_PER_PLAYER = 3` and club aggregate distinct count (`120`) locked with `SELECT id FROM users/clubs WHERE id = ? FOR UPDATE`.
5. Never grant `PLATFORM_ADMIN` implicit access to VenueGuard raw CCTV media or incidents; never expose RTSP URLs/credentials in API DTOs; never enable `simulator-enabled` in `application-prod.yml`.
6. All money stays integer paise (`BIGINT`/`long`); all timestamps stored UTC (`DATETIME(6)`/`Instant` with UTC connection/session timezone), formatted IST (`Asia/Kolkata`) only at UI layer.
7. Always read `UUID` columns in `JdbcTemplate` RowMappers via `SqlUuid.get(...)` / `SqlUuid.from(...)` (never `rs.getObject(..., UUID.class)`).

## Where UI Redesign & Next Extensions Belong
- **UI Redesign:** Modify `web/src/app/globals.css`, `web/src/components/`, and page layouts under `web/src/app/` without altering `web/src/lib/api.ts` contracts or backend domain rules.
- **High-Value Next Tasks:**
  1. Generate TypeScript API types directly from `docs/openapi.json` (`openapi-typescript`).
  2. Expand web forms for challenge creation (linked to bookingId), multi-date series creation/revision/approval UI, staff permission management UI, and VenueGuard zone polygon drawing canvas.
  3. Complete Flutter mobile parity for booking creation, challenge acceptance, direct UPI evidence upload, and match score submission (and run `flutter analyze` / `flutter test` / `flutter build apk` once Flutter SDK is installed).
  4. Add multipart image upload endpoints wired to `LocalFilesystemStorageService` for avatars, gallery photos, and payment evidence screenshots (with private access control).
  5. Evaluate licensed edge ONNX person/object models in `monitoring-agent/` only after formal privacy/legal review and representative benchmark clips.
  6. Integrate a real authorised payment gateway behind a new `PaymentGatewayAdapter` implementation only for commercial launch (leaving direct UPI mode optional).
