# PlayGrid REST API Reference

**Base Path:** `/api/v1` · **Error Format:** RFC 9457 `ProblemDetail` (`code`, `traceId`, field errors map) · **OpenAPI:** `/api/v1/openapi` (disabled when `SPRING_PROFILES_ACTIVE=prod`) · **Swagger UI:** `/swagger-ui.html` (dev only).

**Authentication:** `Authorization: Bearer <accessToken>` (`900s` TTL). Refresh uses `HttpOnly` cookie (`playgrid_refresh`, `604800s` TTL) on web or JSON token rotation on mobile.

## Auth & Identity
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `POST` | `/auth/register` | Public | Register adult (`18+`) account; creates default player profile & district |
| `POST` | `/auth/login` | Public | Issue JWT access token + rotating refresh token (rate-limited `20/min`) |
| `POST` | `/auth/refresh` | Refresh token | Rotate refresh token and detect reuse |
| `POST` | `/auth/logout` | Auth / Cookie | Revoke session and clear refresh cookie |
| `POST` | `/auth/recovery/request` | Public | Start password recovery flow (`dev` log only when enabled) |
| `POST` | `/auth/recovery/confirm` | Public | Complete recovery with token and new password |
| `GET` | `/me` | Auth | Current user, roles, and public player ID |

## Players, Profiles, Preferences & Safety
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` | `/players` | Public/Auth | Filterable player discovery (`sport`, `q`, `lookingForTeam`, etc.) |
| `GET` | `/players/{userId}` | Public/Auth | Player profile respecting `profile_visibility` |
| `GET` | `/players/{userId}/overview` | Public/Auth | Posts, verified matches, follower/following counts |
| `PUT` | `/me/profile` | Auth | Update profile, privacy, themes (`V19`), pins; triggers completion check |
| `PUT` / `DELETE` | `/me/profile/photo` | Auth | Upload (EXIF-stripped JPEG) or remove avatar |
| `PUT` / `DELETE` | `/me/profile/cover` | Auth | Upload or remove cover image |
| `GET` / `PUT` | `/me/preferences` | Auth | Preferred sports, district, radius, goals |
| `GET` / `POST` / `DELETE` | `/me/blocks`, `/me/blocks/{blockedUserId}` | Auth | Bidirectional user blocking |
| `POST` | `/reports` | Auth | Report post, user, or content |

## Sports Catalog & Discovery
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` | `/sports`, `/sports/formats`, `/districts` | Public | Primary sports, formats, pilot districts |
| `GET` | `/discovery/teams` | Public/Auth | Recruiting & district team discovery |
| `PUT` | `/discovery/teams/{id}` | Team Official | Update team recruitment listing |

## Teams, Clubs & Subscriptions
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` | `/teams`, `/teams/mine`, `/teams/{teamId}` | Public/Auth | Team listings, memberships, profile |
| `POST` / `PUT` | `/teams`, `/teams/{teamId}` | Auth / Team Official | Create team (auto squad chat) or update branding/bio |
| `PUT` / `DELETE` | `/teams/{teamId}/photo`, `/teams/{teamId}/cover` | Team Official | Manage team avatar and cover image |
| `GET` / `POST` | `/teams/{teamId}/invitations`, `/teams/invitations/mine` | Team Official / Player | Send and view invitations |
| `POST` | `/teams/{teamId}/applications` | Auth | Apply to join team |
| `POST` | `/teams/invitations/{invitationId}/respond` | Auth | Accept/reject invite (enforces `3`-team cap & plan capacity) |
| `DELETE` | `/teams/{teamId}/members/{userId}` | Team Official / Self | Remove or leave team |
| `POST` | `/teams/{teamId}/transfer-captain` | Primary Admin | Transfer captain role safely |
| `POST` | `/teams/{teamId}/roles`, `/teams/{teamId}/co-captain` | Primary Admin | Manage `ADMIN` (1), `CO_ADMIN` (<=2), `CAPTAIN` (<=2) |
| `GET` | `/subscriptions/plans`, `/subscriptions/teams/{teamId}` | Public/Auth | Subscription catalog & usage |
| `POST` | `/subscriptions/teams/{teamId}/change` | Team Official | Change plan (simulated/manual activation flagged) |
| `POST` / `GET` | `/clubs`, `/clubs/{clubId}`, `/clubs/{clubId}/details` | Auth / Club Admin | Umbrella clubs, combined roster & unique member count |
| `POST` | `/clubs/{clubId}/announcements` | Club Admin | Publish club-wide announcement |

## Venues, Bookings & Direct Payments
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` | `/venues`, `/venues/{venueId}`, `/venues/{venueId}/availability` | Public | Venue discovery, resources, and slot availability |
| `GET` / `POST` | `/owner/venues` | Venue Owner | List or register venues |
| `POST` | `/owner/venues/{venueId}/resources` | Venue Owner | Add bookable turf/court resource |
| `POST` | `/owner/venues/{venueId}/resources/{resourceId}/blocks` | Venue Staff | Add `MANUAL_BLOCK` or `MAINTENANCE` block |
| `GET` / `POST` / `PUT` / `DELETE` | `/owner/venues/{venueId}/staff[/{staffUserId}]` | Venue Owner | Manage venue staff permissions |
| `POST` | `/bookings/quotes`, `/bookings/holds` | Auth | Price quote (paise) and `10`-min slot hold |
| `GET` | `/bookings/mine`, `/bookings/{bookingId}` | Auth | View own or authorized bookings |
| `POST` | `/bookings/{bookingId}/confirm`, `/bookings/{bookingId}/cancel` | Auth / Venue Staff | Confirm or cancel (cascades cleanly) |
| `GET` / `POST` | `/owner/venues/{venueId}/bookings`, `.../walk-in` | Venue Staff | List bookings or record walk-in |
| `GET` | `/payments/bookings/{bookingId}`, `.../ledger` | Auth | Obligations and non-double-counted ledger |
| `POST` | `/payments/obligations/{id}/evidence`, `.../dispute`, `.../manual-refund` | Auth | Submit direct UPI claim, dispute, or manual refund note |
| `POST` | `/payments/evidence/{evidenceId}/acknowledge` | Recipient / Owner | Confirm or reject payment evidence |

## Matchmaking, Challenges, Open Contracts & Series
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `POST` / `GET` | `/play-now/requests`, `/play-now/requests/mine` | Auth | Play requests & recommendations |
| `POST` | `/play-now/recommend-opponents` | Auth | Deterministic scored opponent recommendations |
| `GET` / `POST` | `/challenges`, `/challenges/{id}`, `.../applications`, `.../accept`, `.../private-fallback` | Auth | Open challenge discovery & acceptance |
| `GET` / `POST` | `/contracts`, `/contracts/{id}` | Public/Auth | Discover, view, or create open contracts |
| `POST` | `/contracts/{id}/publish`, `.../applications`, `.../select`, `.../reject` | Team Official | Publish & select opponent |
| `POST` | `/contracts/{id}/revise`, `.../accept`, `.../confirm-venue`, `.../cancel` | Party Official | Versioned negotiation & dual acceptance |
| `POST` | `/contracts/{id}/fixtures/{cfId}/status`, `.../no-show`, `.../no-show/{nsId}/resolve` | Party / Mod | Independent multi-match fixtures & no-show records |
| `GET` / `POST` | `/series`, `/series/{id}`, `.../versions`, `.../approve`, `.../strikes`, `.../reverse` | Party / Mod | Versioned series & administrative loss strikes |

## Court Sports, Match Preparation, Fixtures & Rankings
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` / `POST` | `/courts/players`, `/courts`, `/courts/record`, `/courts/{id}/{join\|decline\|cancel\|attend}`, `/courts/{id}/scores` | Auth | Individual 1v1 / 2v2 sports (no permanent team needed) |
| `POST` / `PUT` / `GET` | `/preparation`, `/preparation/{id}`, `.../lineup`, `.../gps`, `.../assist`, `.../{approve\|confirm\|decline\|start\|cancel}` | Auth / Staff | Agreement, lineup, GPS check-in, readiness, start |
| `PUT` | `/preparation/venues/{id}/radius` | Venue Owner | Configure geofence radius (`25–500 m`) |
| `GET` / `POST` | `/fixtures`, `/fixtures/{id}`, `.../open-check-in`, `.../check-in`, `.../scores`, `.../resolve` | Auth / Staff / Mod | QR check-in, independent scores, Elo replay |
| `GET` / `POST` | `/standings/seasons`, `/standings`, `/standings/teams/{teamId}/badges`, `/standings/reviews` | Public/Auth | Leaderboards, tiers, badges, sportsmanship reviews |

## Social, Messaging & Notifications
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` / `POST` / `DELETE` | `/posts`, `/posts/{id}`, `/posts/{id}/like`, `/posts/{id}/comments`, `/posts/gallery/{teamId}` | Public/Auth | Keyset feeds, posts, photos, reactions, comments |
| `GET` / `POST` | `/conversations`, `/conversations/venue/{booking}`, `/conversations/{id}/messages`, `.../members`, `.../preferences`, `.../details` | Auth | Direct, squad, group, official team & venue messaging |
| `GET` / `POST` | `/notifications`, `/notifications/{id}/read`, `/notifications/read-all` | Auth | In-app notifications & SSE stream |

## Profile Completion, Rewards & Reminders (`V20`)
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` | `/rewards/me` | Auth | Wallet, XP, level, completion, catalog, cosmetics, ledger, reminders |
| `GET` | `/rewards/profile-completion` | Auth | Authoritative 10-step completion breakdown |
| `POST` | `/rewards/profile-completion/review-privacy` | Auth | Mark privacy reviewed & evaluate grants |
| `POST` | `/rewards/cosmetics/{itemCode}/redeem` | Auth | Deadlock-safe `FOR UPDATE` cosmetic purchase |
| `PUT` | `/rewards/cosmetics/{itemCode}/equip` | Auth | Equip or unequip owned cosmetic |
| `PUT` | `/rewards/reminders/preferences` | Auth | Snooze, dismiss, disable, timezone, quiet hours |
| `POST` / `GET` | `/admin/rewards/adjust`, `/admin/rewards/analytics` | Admin / Mod | Immutable `ADJUST`/`REVERSAL` & genuine/synthetic metrics |

## VenueGuard & Platform Admin
| Method | Route | Auth | Purpose |
|---|---|---|---|
| `GET` / `POST` / `PUT` / `DELETE` | `/owner/venues/{venueId}/monitoring/{status\|cameras\|zones\|rules\|agents\|incidents\|evidence}` | Venue Owner / Security | Venue-scoped CCTV monitoring & signed evidence (`300s` TTL) |
| `POST` | `/monitoring/agents/events`, `/monitoring/agents/heartbeat` | Edge Agent Token | Real/replay worker ingestion |
| `GET` | `/monitoring/evidence/signed/{evidenceId}` | Signed URL | Short-lived venue-scoped evidence download |
| `POST` | `/owner/venues/{venueId}/monitoring/simulate/{event\|heartbeat}` | Dev only | Disabled when `SPRING_PROFILES_ACTIVE=prod` |
| `GET` / `POST` | `/owner/venues/{venueId}/dashboard`, `/admin/{overview\|venues\|reports\|rankings/rebuild\|audit}` | Owner / Admin / Mod | Operations & governance |

### Representative Example (Synthetic Data)
```json
// POST /api/v1/rewards/cosmetics/ACCENT_CLASSIC/redeem
{ "idempotencyKey": "ui-redeem:ACCENT_CLASSIC:example-1" }

// 200 OK
{ "itemCode": "ACCENT_CLASSIC", "coinBalance": 150, "equipped": true }
```
See live exported schema in [openapi.json](openapi.json).
