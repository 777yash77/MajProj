# PlayGrid REST API Contract Summary (`/api/v1`)

The live machine-readable OpenAPI 3 specification is served at `GET /api/v1/openapi` (Swagger UI at `/swagger-ui.html`) and exported to `docs/openapi.json` once the backend is booted.

## Standard Error Format (RFC 9457 `ProblemDetail`)
```json
{
  "type": "https://playgrid.local/errors/slot_already_allocated",
  "title": "SLOT_ALREADY_ALLOCATED",
  "status": 409,
  "detail": "Selected time interval overlaps an existing booking, hold, or maintenance block",
  "code": "SLOT_ALREADY_ALLOCATED",
  "timestamp": "2026-12-29T06:00:00Z",
  "traceId": "..."
}
```

## Personalisation and court play

- Authenticated `GET /me/preferences` returns private setup progress and per-sport choices. `PUT /me/preferences` replaces the current choices and requires the current revision. On HTTP 409 reload before editing again. Completed profiles retain a sport. The server validates adult eligibility in Indian time. District centres supply approximate distances.
- Authenticated `GET /discovery/teams` accepts sport, q, districtId, radius, open, minRating, tier, experience, intent, position, schedule, reliability, sportsmanship and zero-based page. `PUT /discovery/teams/{id}` updates recruitment for authorised representatives. Applications use the existing team endpoints.
- `GET /courts/players?sport=BADMINTON` or `TENNIS` searches compatible opted-in players. `GET /courts` lists own games and visible invitations. `POST /courts` creates a proposal. Provide a confirmed booking ID or a public place, UTC time range and integer totalPaise. A direct invitation identifies an eligible invitedId. In doubles, partner selects the first joiner's side.
- `POST /courts/{id}/join?expectedJoined=N` accepts the displayed terms and side. Refresh on a stale seat count. Other actions are `decline`, `cancel`, `attend` and `scores`. Scores require home and away integers. All participants must attend and agree for verification. `GET /courts/record` returns personal records by sport. These operations never cancel the underlying booking, move money or update team Elo.
- `GET /play-now/proposals/mine` returns participant proposals. Accept or decline via `POST /play-now/proposals/{id}/accept` or `/decline` with expectedMaterialVersion. In web clients send the bearer header on the notifications stream.

## Public sport photos

Web clients may include an optional base64 JPEG in `photo`, accessible `photoDescription` and optional `galleryTeamId` in `POST /posts`. Public audiences only. Authorised representatives can publish to their own gallery. The server decodes at most 1024 pixels per side, strips input metadata and stores a JPEG up to 512 KiB. `GET /posts/{id}/photo` and `GET /posts/gallery/{teamId}` return only public, undeleted content. Deleting the post removes the photo. Private comments and reactions require audience membership.

## Major Endpoint Groups
- **Auth & Identity:** `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `POST /auth/recovery/request`, `POST /auth/recovery/confirm`, `GET /me`, `GET /players`, `GET /players/{id}`, `PUT /me/profile`, `POST /me/blocks`, `POST /reports`
- **Catalog:** `GET /sports`, `GET /sports/formats`, `GET /districts`
- **Teams, Clubs & Subscriptions:** `GET/POST /teams`, `GET /teams/mine`, `GET/PUT /teams/{id}`, `POST /teams/{id}/invitations`, `POST /teams/{id}/applications`, `POST /teams/invitations/{id}/respond`, `DELETE /teams/{id}/members/{userId}`, `POST /teams/{id}/transfer-captain`, `POST /teams/{id}/co-captain`, `GET/POST /clubs`, `GET /subscriptions/plans`, `GET /subscriptions/teams/{id}`, `POST /subscriptions/teams/{id}/change`
- **Venues & Staff:** `GET /venues`, `GET /venues/{id}`, `GET /venues/{id}/availability`, `GET/POST /owner/venues`, `POST /owner/venues/{id}/resources`, `POST /owner/venues/{id}/resources/{rid}/blocks`, `GET/POST /owner/venues/{id}/staff`, `PUT/DELETE /owner/venues/{id}/staff/{userId}`
- **Bookings & Payments:** `POST /bookings/quotes`, `POST /bookings/holds`, `GET /bookings/mine`, `GET /bookings/{id}`, `POST /bookings/{id}/confirm`, `POST /bookings/{id}/cancel`, `GET /owner/venues/{id}/bookings`, `POST /owner/venues/{id}/bookings/walk-in`, `GET /payments/bookings/{id}`, `GET /payments/bookings/{id}/ledger`, `POST /payments/obligations/{id}/evidence`, `POST /payments/evidence/{id}/acknowledge`, `POST /payments/obligations/{id}/dispute`, `POST /payments/obligations/{id}/manual-refund`
- **Play Now, Challenges & Series:** `POST /play-now/requests`, `GET /play-now/requests/mine`, `POST /play-now/recommend-opponents`, `POST /play-now/proposals`, `POST /play-now/proposals/{id}/revise`, `POST /play-now/proposals/{id}/accept`, `GET/POST /challenges`, `GET /challenges/{id}`, `POST /challenges/{id}/applications`, `POST /challenges/{id}/applications/{appId}/accept`, `POST /challenges/{id}/private-fallback`, `GET/POST /series`, `GET /series/{id}`, `POST /series/{id}/versions`, `POST /series/{id}/versions/{v}/approve`, `POST /series/{id}/strikes`, `POST /series/{id}/strikes/{sId}/reverse`
- **Matches & Standings:** `GET /fixtures`, `GET /fixtures/{id}`, `POST /fixtures/{id}/open-check-in`, `POST /fixtures/{id}/check-in`, `POST /fixtures/{id}/scores`, `POST /fixtures/{id}/resolve`, `GET /standings/seasons`, `GET /standings`, `GET /standings/teams/{id}/badges`, `POST /standings/reviews`
- **Social, Messaging & Notifications:** `GET/POST /posts`, `POST /posts/{id}/like`, `GET/POST /posts/{id}/comments`, `DELETE /posts/{id}`, `GET/POST /conversations`, `GET/POST /conversations/{id}/messages`, `GET /notifications`, `POST /notifications/{id}/read`, `GET /notifications/stream` (SSE)
- **Owner & Admin:** `GET /owner/venues/{id}/dashboard`, `GET /owner/venues/{id}/bookings/export.csv`, `GET /admin/overview`, `GET /admin/venues`, `POST /admin/venues/{id}/approval`, `GET /admin/reports`, `POST /admin/rankings/rebuild`, `GET /admin/audit`
- **VenueGuard Monitoring:** `GET /owner/venues/{id}/monitoring/status`, `GET/POST /owner/venues/{id}/monitoring/cameras`, `POST /owner/venues/{id}/monitoring/cameras/{camId}/pause`, `GET/POST /owner/venues/{id}/monitoring/zones`, `GET/PUT /owner/venues/{id}/monitoring/rules`, `POST /owner/venues/{id}/monitoring/agents`, `DELETE /owner/venues/{id}/monitoring/agents/{agentId}`, `GET /owner/venues/{id}/monitoring/incidents`, `GET /owner/venues/{id}/monitoring/incidents/{incId}`, `POST /owner/venues/{id}/monitoring/incidents/{incId}/acknowledge`, `POST /owner/venues/{id}/monitoring/incidents/{incId}/resolve`, `POST /owner/venues/{id}/monitoring/evidence/{evId}/link`, `GET /monitoring/evidence/signed/{evId}`, `POST /owner/venues/{id}/monitoring/simulate/event` (dev only), `POST /owner/venues/{id}/monitoring/simulate/heartbeat` (dev only), `POST /monitoring/agents/events`, `POST /monitoring/agents/heartbeat`
