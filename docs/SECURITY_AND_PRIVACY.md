# PlayGrid Security & Privacy Model

## 1. Authentication & Session Security
- **Password hashing:** Spring Security `PasswordEncoder` (BCrypt/delegating encoder); plaintext passwords never logged or returned.
- **Tokens:** Short-lived JWT access tokens (`900s` default) signed with HMAC secret (`JWT_SECRET`, fail-fast in `prod`). Refresh tokens (`604800s` default) rotate on every refresh with reuse detection.
- **Transport:** Web refresh token uses `HttpOnly` cookie (`SameSite=Lax` in dev, `Strict` + `Secure=true` in `prod`). Android stores tokens in `flutter_secure_storage`.

## 2. Authorization Matrix (Summary)
| Resource / Action | Public | Player | Team Official | Club Admin | Venue Owner/Staff | Mod / Admin |
|---|:---:|:---:|:---:|:---:|:---:|:---:|
| Discover venues, sports, public posts | Yes | Yes | Yes | Yes | Yes | Yes |
| Edit own profile / redeem own coins | — | Yes | Yes | Yes | Yes | Yes |
| Edit team branding / lineups / official chat | — | — | Yes (`ADMIN`/`CO_ADMIN`/`CAPTAIN`) | — | — | — |
| Manage club announcements & sibling teams | — | — | — | Yes | — | — |
| Manage venue blocks, bookings, walk-ins | — | — | — | — | Yes (own venue) | — |
| Assisted GPS check-in | — | — | — | — | Yes (independent only) | — |
| Raw VenueGuard CCTV / signed evidence | — | — | — | — | Yes (own venue only) | **NO** |
| Resolve disputes, adjust rewards, approve venues | — | — | — | — | — | Yes |

## 3. Data Protection & Abuse Prevention
- **Rate limiting (`RateLimitFilter`):** Bounded map (`10k` max keys); `20` logins/min, `120` writes/min.
- **SSE connection caps (`SseNotificationHub`):** Max `5` active connections per user.
- **Upload safety:** Image uploads (`avatar`, `cover`, `post`, `team`, `club`) are server-side decoded, compressed, and **EXIF-stripped** JPEGs; max `10 MB` (`PLAYGRID_MAX_UPLOAD_BYTES`).
- **GPS privacy:** Coordinates validated in memory for geofence containment and not publicly exposed on player profiles.
- **Official team chat privacy:** Recipients see only team identity, never the individual administrator's identity. Revoked admins lose permissions immediately.
- **SQL & XSS safety:** Parameterized JDBC/JPA queries throughout; React auto-escaping; strict CORS allowlist.
- **Reward fraud prevention:** Direct `FOR UPDATE` wallet lock, `user_reward_claims` PK, `UNIQUE idempotency_key`, DB `CHECK (>= 0)` constraints, non-monetary isolation.
- **Production hardening (`application-prod.yml`):** Swagger/OpenAPI disabled, VenueGuard simulator disabled, dev recovery log disabled, strict cookies.

## 4. Known Security Limitations
- Local filesystem storage is default in MVP; production requires encrypted private object storage (e.g., S3/MinIO) with TLS.
- No SMS/email MFA or external KYC verification is implemented in MVP.
- Device-reported GPS can be spoofed on rooted devices; PlayGrid pairs GPS with venue geofencing, freshness checks, and independent staff verification.
- See [FINAL_SECURITY_AUDIT.md](FINAL_SECURITY_AUDIT.md) for detailed test outcomes.
