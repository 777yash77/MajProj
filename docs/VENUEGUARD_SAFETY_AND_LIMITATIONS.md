# VenueGuard Safety, Privacy & Honest Limitations

## What VenueGuard Is — and Is Not
PlayGrid VenueGuard is an **assistive, human-in-the-loop awareness and triage module** for authorized venue owners and designated security staff in public/common venue areas (e.g., playing area perimeter, equipment storage rack, restricted gate).

It is **NOT**:
- A crime-detection, guilt-determination, or accusation system.
- Facial recognition, person re-identification across cameras, emotion/race/ethnicity inference, or biometric tracking.
- Audio eavesdropping or covert surveillance.
- An automatic enforcement tool (never auto-blacklists players, auto-cancels bookings, publishes accusations, or auto-contacts emergency services).

## Feature Capability Status (Honest Disclosure)

| Capability | Status | Details |
|---|---|---|
| Camera registry, pause toggle, config revision | **IMPLEMENTED** | Owner-scoped; never exposes RTSP URLs/credentials in API DTOs. |
| Scoped rotating edge agent tokens & revocation | **IMPLEMENTED** | Stored as SHA-256 hash; raw token shown once; immediate revoke. |
| Normalized `[0,1]` zone polygons & versioned rules | **IMPLEMENTED** | Geometry validated server-side; persistence, confidence, cooldown, closed-hours schedule. |
| Temporal rules engine & neutral phrasing | **IMPLEMENTED** | Ignores brief contacts, low-confidence noise, open hours & authorized access. |
| Idempotent ingest, dedup/cooldown aggregation | **IMPLEMENTED** | Unique `(venue_id, external_event_id)` + cooldown incident aggregation. |
| Durable outbox -> SSE inbox + latency tracking | **IMPLEMENTED** | Survives backend restarts; logs `latency_ms` in `alert_deliveries`. |
| Private evidence store + HMAC signed links + audit + retention purge | **IMPLEMENTED** | Default 7-day retention, legal hold flag, access audited in `evidence_access_logs`. |
| Dev-only simulator & illustrative SVG frames | **DEMO ONLY** | Clearly labelled `SIMULATED`; strictly disabled when `SPRING_PROFILES_ACTIVE=prod`. |
| Live RTSP decoding / ONNX action-recognition CV model | **DEFERRED / UNAVAILABLE** | No validated licensed model weights bundled; non-simulated cameras truthfully report `DETECTOR_UNAVAILABLE`. |
| Background closed-app FCM mobile push | **DEFERRED (Optional Adapter)** | Config-gated; disabled by default until live Firebase credentials are supplied. |

## Mandatory Owner Onboarding Checklist (Before Any Live Pilot)
1. Restrict cameras strictly to authorized public/common areas — **never** changing rooms, restrooms, or private spaces.
2. Post visible physical notice informing players and visitors about monitoring areas, purpose, retention window, and owner contact.
3. Complete applicable Indian data protection / local legal review for video retention, signage, and adult consent.
4. Ensure ordinary booking staff have `can_view_security=false` and `can_view_evidence=false` by default.
5. Train staff to treat alerts as uncertain observations requiring human review, avoid physical confrontation, and contact local emergency services directly when immediate danger exists.
6. Keep default evidence retention short (7 days configurable); avoid indefinite retention unless an explicit legal hold is recorded with reason and owner actor.

## How to Delete Evidence & Revoke Agents
- **Revoke Agent Token immediately:** `DELETE /api/v1/owner/venues/{venueId}/monitoring/agents/{agentId}` (subsequent agent posts return HTTP `401`).
- **Purge Expired Evidence:** Automatic retention cleanup runs via `VenueGuardService.purgeExpiredEvidence()` (skips items with `legal_hold=true`).
