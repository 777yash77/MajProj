# PlayGrid — Final Security Audit

**Date:** 2026-12-29  
**Scope:** Authorized local testing against `http://127.0.0.1:8080/api/v1` and isolated `playgrid_test`.

## 1. Role × Resource Permission Matrix (Verified)

| Resource / Action | Unauth | Player / Member | Team Admin / Co-admin / Captain | Other Owner | Venue Owner (own) | Platform Admin |
|---|---|---|---|---|---|---|
| `GET /contracts`, `/teams`, `/players`, `/venues`, `/clubs` | `200` (public fields only) | `200` | `200` | `200` | `200` | `200` |
| `POST /contracts`, `GET /me`, `/conversations`, `/series` | `401` | `200`/`201` (own scope) | `200`/`201` | `200` (own) | `200` (own) | `200` (own) |
| `PUT /teams/{id}` & `/teams/{id}/photo` | `401` | `403` | `200` | `403` | `403` | `403` |
| `POST /teams/{id}/roles` | `401` | `403` | Primary `ADMIN` only (`403` for others) | `403` | `403` | `403` |
| `POST /clubs/{id}/announcements` | `401` | `403` | Club Admin only (`403` for team-only) | `403` | `403` | `403` |
| `GET /owner/venues/{id}/monitoring/incidents` | `401` | `403` | `403` | `403` | **`200`** | **`403`** *(explicitly denied!)* |
| `GET /admin/overview` | `401` | `403` | `403` | `403` | `403` | **`200`** |
| `GET /conversations/{id}/messages` (after revoke) | `401` | `403` | `403` once revoked | `403` | `403` | `403` |
| `POST /payment-evidence/{id}/ack` (by payer) | `401` | `403` | `403` (recipient only) | `403` | **`200`** (venue receipt) | `403` |

## 2. Live HTTP Negative & Injection Matrix (Executed `2026-12-29`)
- Unauthenticated `/me`, `/conversations`, `/bookings/mine`, `/admin/overview`, `/series`, `POST /contracts` → all **`401`**.
- Malformed login (`email="not-an-email"`) → **`400`**.
- Bad credentials login → **`401`**.
- Path traversal `GET /api/v1/teams/..%2F..%2Fetc%2Fpasswd/photo` → **`400`**.
- SQLi probes on `/players?q=' OR 1=1--` and `/contracts?sportCode=' OR 1=1--` → parameterized safe **`200`**.
- Captain A → `/admin/overview` **`403`**; Platform Admin → `/owner/venues/{id}/monitoring/incidents` **`403`**; Captain A → `/owner/venues/{id}/monitoring/incidents` **`403`**; Owner CBE → `/owner/venues/{id}/monitoring/incidents` **`200`**.
- Secret scan across all repository source/config/doc files → **`0` hardcoded credentials / private keys / AWS tokens**; `.env` and `application-local.yml` confirmed gitignored.

## 3. Controls Verified & Remaining Risks
- **Media Upload Safety:** `SportPhotos.sanitise(...)` decodes bounded JPEGs (`<= 1024×1024`, `<= 512 KB`) and re-encodes fresh pixels, stripping EXIF/GPS metadata and trailing bytes.
- **Auth Hardening:** BCrypt password hashing, rotating refresh tokens with reuse-detection family revocation, `frameOptions().deny()`, config-driven CORS, `anyRequest().denyAll()`, dev simulator/recovery/demo seeding/SpringDoc disabled in `application-prod.yml`.
- **Remaining Security Risks (Pre-Public Pilot):**
  1. Add `Origin`/`Referer` verification on cookie-based `/api/v1/auth/refresh` and `/logout` (`DEF-014`).
  2. Replace single-instance in-memory `RateLimitFilter` with Redis / API gateway rate limiting before multi-node deployment.
  3. Enable HTTPS/TLS termination (`PLAYGRID_COOKIE_SECURE=true`) and rotate `JWT_SECRET` from environment secret manager.
  4. Run external penetration test and formal privacy/legal review before commercial launch.
