# PlayGrid Platform Administrator & Moderator Guide

Access requires `PLATFORM_ADMIN` or `MODERATOR` roles (`/admin`). All sensitive mutations record immutable rows in `audit_events`.

## 1. Administrative Endpoints & Operations
| Capability | Endpoint | Role | Audit / Behavior |
|---|---|---|---|
| **Platform overview** | `GET /api/v1/admin/overview` | Admin / Mod | High-level venue, user, report, and booking counts |
| **Venue approval queue** | `GET /api/v1/admin/venues` & `POST /api/v1/admin/venues/{id}/approval` | Admin / Mod | Approve or suspend venues; suspended venues reject new bookings |
| **Content reports & moderation** | `GET /api/v1/admin/reports` & `POST /api/v1/admin/reports/{id}/review` | Admin / Mod | Review user-submitted reports for posts/profiles/messages |
| **Result dispute resolution** | `POST /api/v1/fixtures/{id}/resolve` | Admin / Mod | Creates new `result_revisions` row, closes open dispute, triggers deterministic Elo replay |
| **Ranking rebuild** | `POST /api/v1/admin/rankings/rebuild` | Admin / Mod | Full chronological Elo & district standings recomputation |
| **Reward ledger adjustments** | `POST /api/v1/admin/rewards/adjust` | Admin / Mod | Append-only `ADJUST`/`REVERSAL` with mandatory reason & idempotency key; rejects negative resulting balance |
| **Reward analytics** | `GET /api/v1/admin/rewards/analytics` | Admin / Mod | Separates genuine vs. synthetic coin issuance and tx counts |
| **Audit log inspection** | `GET /api/v1/admin/audit` | Admin / Mod | Correlation IDs, actors, targets, timestamps |

## 2. Explicit Boundaries
- **No implicit raw CCTV access:** `PLATFORM_ADMIN` cannot bypass venue-scoped authorization to view raw VenueGuard camera media or signed evidence links.
- **No arbitrary Elo editing:** Ratings change strictly through verified eligible ranked fixtures and deterministic replay.
- **No balance overwrites:** Coin and XP adjustments must append immutable `reward_transactions` rows with non-empty reason and unique `idempotency_key`.
- **Production hardening (`application-prod.yml`):** Swagger/OpenAPI disabled, `simulator-enabled: false`, `dev-log-enabled: false`, `cookie.secure: true`, `cookie.same-site: Strict`, fail-fast `JWT_SECRET`.
