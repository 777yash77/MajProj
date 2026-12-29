# AGENTS.md — PlayGrid Engineering Conventions & Codex Guide

## Project Overview
PlayGrid is a modular-monolith sports ecosystem MVP targeting Coimbatore district, Tamil Nadu, India (pilot: adult 5v5 football, plus configurable sport formats). It consists of:
- `backend/` — Java 21 (JDK 20-compatible fallback profile) + Spring Boot 3.5.x + Maven + MySQL 8.4 / 9.x + Flyway + Spring Security (JWT + HttpOnly refresh cookie for web) + Springdoc OpenAPI.
- `web/` — Next.js App Router + TypeScript + minimal Tailwind CSS (plain, accessible, functional UI for later redesign).
- `mobile/` — Flutter + Dart (Android-first, Material 3, Riverpod, `go_router`, Dio, `flutter_secure_storage`).
- `monitoring-agent/` — Optional Java edge worker for VenueGuard (typed adapters, allowlisted File/RTSP configs, deterministic replay CLI; truthful `DETECTOR_UNAVAILABLE` without unapproved CV models).
- `infra/` — Docker Compose (MySQL 8.4 with `utf8mb4_0900_ai_ci`, optional MinIO profile).
- `docs/` — Architecture, ERD, OpenAPI export, state machines, benchmark output, VenueGuard safety limitations, demo script, status, and Codex handoff.

## Core Invariants (DO NOT BREAK)
1. **Single source of truth:** All business rules live in `backend/`. Never duplicate eligibility, pricing, booking conflicts, Elo, split rounding, or monitoring authorization in web or mobile clients.
2. **Time & money:** Store all instants in UTC (`DATETIME(6)` with UTC JDBC/session timezone / `java.time.Instant`). Default display timezone is `Asia/Kolkata`. Store all money in integer paise (`BIGINT` / `long`, e.g., `160000` = ₹1,600.00). Never use `float`/`double` for money.
3. **Half-open booking intervals `[start, end)`:** Active allocations (`HOLD`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `MANUAL_BLOCK`, `MAINTENANCE`) are protected by transactional row locking (`resources ... FOR UPDATE`), an explicit pre-insert overlap check, AND MySQL `BEFORE INSERT` / `BEFORE UPDATE` triggers (`trg_alloc_no_overlap_ins` / `trg_alloc_no_overlap_upd`) raising `ex_no_overlapping_active_allocation` on `booking_allocations`.
4. **Booking vs payment separation:** PlayGrid MVP is direct UPI / test-manual coordination. It does NOT hold funds, debit accounts, take booking commissions, or create real refunds. Venue receipts (`160000` paise) and team-to-team share settlements (`80000` paise) MUST NEVER be double-counted.
5. **Membership & subscription caps:** Max **3 active permanent teams per player across sports** (guests excluded). Plans: Free (₹0 / 11), Pro (₹499 / 16), Elite (₹1,499 / 25), Club (₹2,999 / 120 distinct active players across club child teams). Downgrades block new adds; never silently eject existing members. Paid plans NEVER affect Elo, standings, badges, or competitive eligibility.
6. **Versioned agreements & acceptances:** Any material change to date, venue, price, lineup split, or format invalidates prior approvals/acceptances and increments the version.
7. **Competitive integrity:** Seed Elo = `1200`, `K = 24`, updated once per eligible verified assigned ranked fixture using pre-match ratings. Friendlies, practice, guests, and self-reported games NEVER alter official district standings. Two unused verified no-show strikes in the same series cause one administrative team loss, distinct from played losses.
8. **VenueGuard safety & privacy:** AI/rule alerts are uncertain observations requiring human verification — NEVER accusations, facial recognition, re-identification, audio eavesdropping, public exposure, or automatic penalties/emergency calls. Every camera, incident, media object, and SSE subscription enforces strict venue-scoped ownership/staff permission. Even `PLATFORM_ADMIN` does NOT have implicit raw CCTV media access. Dev simulator endpoints MUST be disabled when `SPRING_PROFILES_ACTIVE=prod`.
9. **No fake capabilities or credentials:** Never commit secrets, RTSP passwords, or real venue/user data. Label all simulated monitoring events, mock notifications, and test-mode payments explicitly.

## Package & Layering Conventions (`backend/`)
Feature-first packaging under `com.playgrid.<feature>`:
- `api/` — REST controllers, request/response DTO records (Jakarta Bean Validation), mappers. Never expose JPA entities directly.
- `application/` — `@Service` classes with constructor injection and `@Transactional` boundaries around domain writes.
- `domain/` — Domain entities, enums, state transition guards, pure calculators (Elo, Haversine, split rounding, matchmaking scorer, temporal rules engine).
- `persistence/` — Spring Data JPA repositories and custom queries.

Shared errors use RFC 9457 `ProblemDetail` with a stable `code` field, `traceId`, and field errors map. All REST endpoints live under `/api/v1`.

## Naming, Formatting & Testing
- Java: standard 4-space indent, `record` DTOs, constructor injection (`private final`), SLF4J structured logging without passwords/tokens/raw video URLs.
- Database: immutable numbered Flyway migrations `V{n}__{description}.sql` under `backend/src/main/resources/db/migration/`. Never rewrite an applied migration.
- Tests: unit tests (`*Test.java`) + real MySQL integration tests (`*IT.java` or `*IntegrationTest.java`) running against `playgrid_test` (configured via gitignored `application-local.yml` / `.env` or `TEST_DB_URL` / `DB_USERNAME` / `DB_PASSWORD`).
- MySQL UUID convention: store UUIDs as `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` with Hibernate `preferred_uuid_jdbc_type: CHAR`, `@Primary JdbcTemplate` binding `UUID` as canonical strings, and `com.playgrid.shared.db.SqlUuid.get(...)` for all `ResultSet` UUID reads.
- Web: TypeScript strict mode, small reusable components in `web/src/components/`, API client in `web/src/lib/api.ts`, App Router pages under `web/src/app/`.
- Mobile: feature folders under `mobile/lib/features/`, API client under `mobile/lib/core/api/`.

## Useful Commands
- Backend compile & test: `cd backend && mvn test` (Windows PowerShell: `cd backend; mvn test "-Dmaven.compiler.release=20"`)
- Backend run (dev profile using local MySQL): `cd backend; mvn spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"`
- Web dev: `cd web; npm run dev`
- Web build check: `cd web; npm run build`
- Web E2E smoke test: `cd web; npx playwright test`
- Edge agent build & test: `cd monitoring-agent; mvn test`
- Mobile (requires Flutter SDK): `cd mobile; flutter analyze; flutter test`
