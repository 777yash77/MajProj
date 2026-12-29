# PlayGrid — 90-Virtual-Day Real-World Community Simulation Report

**Date:** 2026-12-29  
**Environment:** Isolated clean MySQL `9.7.1` schema `playgrid_sim_r2` (Flyway `V1`–`V18` from zero; live `playgrid` untouched), Spring Boot `3.5.16`, JDK `20.0.1` (`-Dmaven.compiler.release=20`).  
**Reproducible Seeds:** Community simulation `20261229090L`; Randomized property-based fuzz `2026122999L`.  
**Harness:** [AdversarialSimulationTest.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/test/java/com/playgrid/AdversarialSimulationTest.java) (gated behind `PLAYGRID_RUN_SIM=true`).

## 1. Simulated Population Scale (`playgrid_sim_r2`)

| Entity | Initial Seeded Target | Final Count (incl. 20 Scenarios & Fuzz) | Coverage |
|---|---:|---:|---|
| Fictional players (`Coimbatore` / `Pollachi`) | `1,000` | **`1,203`** | 12 areas, 8 sports, 4 skill bands |
| Teams (`Football`, `Cricket`, `Volleyball`) | `90` | **`122`** | Independent + club child teams, auto squad chats |
| Multi-team Clubs | `6` | **`6`** | Shared distinct-player cap (`<= 120`) |
| Venues (`15` seeded + scenario arenas) | `15` | **`20`** | `30+` independent resources |
| Bookings (`90` virtual days = **`500`/month**) | `1,500` | **`1,560`** | Confirmed, cancelled, expired, overlapping fuzz attempts |
| Community posts (`DISTRICT`/`STATE`/`NATIONAL`) | `4,500` | **`4,500`** | Across 8 sports & 4 post types |
| Post reactions (`LIKE`) | `9,000` | **`9,059`** | Idempotent duplicate protection |
| Post comments | `2,500` | **`2,500`** | Soft-delete aware |
| Chat messages | `10,000` | **`10,000`** | Squad groups across 90 teams |
| Notifications | `3,000` | **`3,151`** | Incl. newly generated cancel/rejection warnings |
| Fixtures (ranked/friendly/cancelled/disputed) | `120` | **`148`** | Full chronological Elo replay |

*Note on simulation duration:* Wall-clock execution of the final full post-fix verification run (`AdversarialSimulationTest`) was **`38.95 s`** (`SIM_DONE elapsed_ms=13578` excluding Spring Boot startup). The initial seeding run (`task-1609`) took `176.3 s` to populate all `1,000` players / `1,500` bookings / `4,500` posts / `10,000` messages / `3,000` notifications and run benchmarks.

## 2. Pilot-Scale Real MySQL Latency Benchmarks (`25` samples each, warmup excluded)

| Operation | Before Optimization (`V17`) | After `V18` Indexes Only | After `SocialController` Inner `LIMIT 20` Rewrite | Improvement |
|---|---:|---:|---:|---:|
| `players_1k` (`p50` / `p95`) | **`24 ms` / `31 ms`** | — | — | Batched `LEFT JOIN` healthy at `1k` |
| `venues_15` (`p50` / `p95`) | **`17 ms` / `24 ms`** | — | — | Healthy |
| `contracts_sim` (`p50` / `p95`) | **`1 ms` / `1 ms`** | — | — | Healthy |
| `msgs_10k` (`p50` / `p95`) | **`6 ms` / `7 ms`** | — | — | Keyset indexed scan |
| `convs_10k` (`p50` / `p95`) | **`52 ms` / `60 ms`** | — | — | Acceptable; watch at `100k+` |
| `feed_latest_4.5k` (`p50` / `p95`) | `417 ms` / `449 ms` | `391 ms` / `464 ms` | **`8 ms` / `11 ms`** | **`52×` faster (`-98.1%`)** |
| `feed_for_you_4.5k` (`p50` / `p95`) | `408 ms` / `444 ms` | `400 ms` / `447 ms` | **`11 ms` / `32 ms`** | **`37×` faster (`-97.3%`)** |
| `feed_district_4.5k` (`p50` / `p95`) | `185 ms` / `204 ms` | `183 ms` / `227 ms` | **`9 ms` / `12 ms`** | **`21×` faster (`-95.1%`)** |

**Root cause:** `EXPLAIN ANALYZE` showed MySQL was evaluating `user_blocks` antijoin + `8` `LEFT JOIN`s + correlated `COUNT(*)` / `EXISTS` subqueries across all `4,500` rows before `LIMIT 20`. Moving pagination inside a derived `SELECT p.* ... ORDER BY p.created_at DESC, p.id DESC LIMIT 20` subquery dropped p50 latency from `~400 ms` to **`8–11 ms`**.

## 3. Clean-Database Discovery During Simulation
Migrating an empty `playgrid_sim` database from scratch (`V1`–`V17`) revealed **`districtRepo.count() == 0`** (`CLEAN_DB_GAP districts=0_on_fresh_flyway_schema`), proving fresh `prod` databases had zero districts because `DemoDataSeeder` was gated by `playgrid.seed.demo-data=true`. Fixed via idempotent `V18__catalog_districts_and_perf_indexes.sql`.

## 4. Long-Duration Stability & Resource Notes
- Sustained single-JVM simulation executed sequentially across `playgrid_sim_r2` with Hikari pool size `10` (`test` profile) — zero connection pool exhaustion, zero deadlocks, zero Hibernate `LazyInitializationException`, zero `OutOfMemoryError`.
- **Hardening added:** `RateLimitFilter` bucket map hard-capped at `10,000` keys against spoofed-IP memory floods; `SseNotificationHub` capped at `5` concurrent emitters per user to prevent tab-flood leaks.
- **Not simulated locally:** Multi-hour continuous production soak under concurrent WebSocket/SSE clients (recommend staging soak before commercial scale-up).
