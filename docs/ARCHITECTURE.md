# PlayGrid Architecture

PlayGrid is implemented as a **modular monolith** in Spring Boot (`com.playgrid.<feature>`) backed by MySQL 8.4 / 9.x (InnoDB, `utf8mb4_0900_ai_ci`), Flyway migrations (`V1`–`V10`), a durable DB-backed transactional outbox, and an SSE real-time notification hub. No microservices, Kafka, or Kubernetes are introduced prematurely.

```mermaid
flowchart LR
    Web["Next.js 15 Web\n(localhost:3000)"] -->|REST /api/v1 + HttpOnly refresh cookie + SSE| API["Spring Boot Modular Monolith\n(localhost:8080)"]
    Mobile["Flutter Android App\n(10.0.2.2:8080)"] -->|REST /api/v1 + Bearer JWT + Secure Storage| API
    Agent["Optional VenueGuard Edge Agent\n(monitoring-agent)"] -->|X-Agent-Token HTTPS\n/monitoring/agents/*| API

    subgraph Backend Modules
        API --> ID["identity / sport"]
        API --> TEAM["club / team / subscription"]
        API --> BOOK["venue / booking / payment"]
        API --> MATCH["matchmaking / challenge / series / match / ranking"]
        API --> COMM["social / messaging / notification / admin"]
        API --> VG["monitoring (VenueGuard)"]
    end

    TEAM --> DB[("MySQL 8.4 / 9.x (InnoDB)\n+ Overlap Triggers & Row Locks\n+ Flyway V1..V10")]
    BOOK --> DB
    MATCH --> DB
    VG --> DB
    COMM --> DB
    VG --> STORE[("Private Local Filesystem\nEvidence Store\n(HMAC short-lived links)")]
    DB --> OUTBOX["Transactional Outbox Worker"]
    OUTBOX --> SSE["SSE Hub (userId-scoped)"]
    SSE --> Web
    OUTBOX -.->|Optional config-gated| FCM["FCM Adapter (Disabled in MVP)"]
```

## Key Technical Decisions
1. **Overlap-safe booking allocations (`booking_allocations`):** Half-open intervals `[start_at, end_at)` are enforced by (a) `SELECT ... FOR UPDATE` on `resources`, (b) an explicit pre-insert overlap check, and (c) MySQL `BEFORE INSERT` / `BEFORE UPDATE` triggers (`trg_alloc_no_overlap_ins`, `trg_alloc_no_overlap_upd`) raising `ex_no_overlapping_active_allocation` — preventing overlapping online bookings, holds, offline walk-ins, and maintenance blocks even under simultaneous concurrent requests.
2. **Separate Venue Receipts vs Team Share Obligations:** `payment_obligations.counts_as_venue_receipt` cleanly distinguishes ₹1,600 venue receipts (`TRUE`) from ₹800 team-to-team share settlements (`FALSE`), preventing income double-counting.
3. **Transaction-Scoped Row Locks for Membership Caps:** `SELECT id FROM users/clubs WHERE id = ? FOR UPDATE` serializes membership additions per player (max 3 active permanent teams across sports) and per club (120 distinct active players aggregate cap).
4. **Deterministic Replayable Rankings:** `RankingService.rebuildAllRankings()` replays all verified fixtures chronologically from seed Elo `1200` (`K=24`), ensuring score corrections cleanly recalculate Elo, district standings, and badges without drift.
5. **Durable Transactional Outbox:** Domain writes and alert records commit atomically. `OutboxDispatcher` drains after commit so alerts survive backend restarts and measure `latency_ms = delivered_at - produced_at`.
6. **Private Evidence Storage & HMAC Links:** Raw media keys are unguessable UUIDs stored outside the web root. Every link request enforces `VenueAccessService.requireEvidenceViewer` and writes to `evidence_access_logs`.
