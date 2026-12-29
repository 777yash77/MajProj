# PlayGrid Venue Owner & Staff Guide

## 1. Venue Setup & Bookable Resources
Access venue operations at `/owner` (requires `VENUE_OWNER`, `VENUE_STAFF`, or `VENUE_SECURITY`).
- **Register venue:** `POST /api/v1/owner/venues` (pending platform admin approval before public booking).
- **Manage resources:** A venue owns individual bookable pitches/courts (`POST /api/v1/owner/venues/{venueId}/resources`), each mapped to supported sport formats (`resource_sport_formats`), player capacity, operating hours, and price rules.
- **Maintenance / manual blocks:** `POST /api/v1/owner/venues/{venueId}/resources/{resourceId}/blocks` inserts `MANUAL_BLOCK` or `MAINTENANCE` allocations protected by the same MySQL half-open overlap triggers as player bookings.
- **GPS geofence radius:** Venue owners configure check-in radius (`25–500m`) via `PUT /api/v1/preparation/venues/{id}/radius`.

## 2. Booking Management & Direct Payment Verification
- Review incoming slot holds and booking requests via `GET /api/v1/owner/venues/{venueId}/bookings`.
- Record walk-in bookings (`POST /api/v1/owner/venues/{venueId}/bookings/walk-in`) — negative prices or suspended venues are rejected server-side.
- Confirm (`POST /api/v1/bookings/{id}/confirm`) or cancel (`POST /api/v1/bookings/{id}/cancel`, cascading cleanly to linked match states).
- Verify direct UPI payment claims submitted by teams (`POST /api/v1/payments/evidence/{evidenceId}/acknowledge`). PlayGrid holds **no funds**, takes **no booking commission**, and marks acknowledgments strictly as direct peer/venue confirmations.

## 3. Venue Staff & Assisted Check-In
- Add, update, or revoke venue staff permissions (`POST`/`PUT`/`DELETE /api/v1/owner/venues/{venueId}/staff`).
- Staff with `can_manage_bookings` and active non-expired assignment can assist players who cannot complete GPS check-in (`POST /api/v1/preparation/{id}/assist`) **provided** the staff member is not the player themselves and not an admin/captain of either participating team.

## 4. VenueGuard Assistive Monitoring (`/owner/monitoring`)
- Manage cameras, detection zones, temporal rules, and edge agents (`monitoring-agent`).
- Acknowledge/resolve incidents and request short-lived signed evidence links (`300s` default TTL).
- **Strict privacy & safety:** Venue-scoped ownership only — even `PLATFORM_ADMIN` does **not** have implicit raw CCTV media access. Demo mode emits explicitly labeled `SIMULATED` events; no facial recognition, re-identification, audio eavesdropping, or automated accusations/emergency calls exist. See [VENUEGUARD_SAFETY_AND_LIMITATIONS.md](VENUEGUARD_SAFETY_AND_LIMITATIONS.md).

## 5. Dashboard & Analytics
- `GET /api/v1/owner/venues/{venueId}/dashboard` provides occupancy, booking counts, pending confirmations, and acknowledged direct-payment totals.
