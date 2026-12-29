# PlayGrid Demo Script (Synthetic Dev Data Only)

> **Warning:** These accounts are seeded **only** when `playgrid.seed.demo-data=true` (dev profile). Production profile disables seeding and the VenueGuard simulator unconditionally.

## Synthetic Demo Accounts
Password for all dev accounts: `PlayGrid@Dev2026`

| Email | Role(s) | Purpose |
|---|---|---|
| `captain.a@playgrid.local` | `PLAYER`, `TEAM_CAPTAIN` | Captain of **Kovai Strikers 5s** (Coimbatore) |
| `captain.b@playgrid.local` | `PLAYER`, `TEAM_CAPTAIN` | Captain of **Pollachi Raiders 5s** (Pollachi) |
| `captain.c@playgrid.local` | `PLAYER`, `TEAM_CAPTAIN` | Captain of **Gandhipuram Rovers** (Coimbatore Metro Club) |
| `solo@playgrid.local` | `PLAYER` | Solo player without a permanent team |
| `owner.cbe@playgrid.local` | `PLAYER`, `VENUE_OWNER` | Owns **Kovai Turf Arena (SYNTHETIC)** |
| `owner.pollachi@playgrid.local` | `PLAYER`, `VENUE_OWNER` | Owns **Pollachi Green Pitch (SYNTHETIC)** |
| `staff.cbe@playgrid.local` | `PLAYER`, `VENUE_STAFF` | Booking desk only (`canViewSecurity = false`) |
| `security.cbe@playgrid.local` | `PLAYER`, `VENUE_SECURITY` | Explicit security + evidence access for Kovai Turf Arena |
| `admin@playgrid.local` | `PLAYER`, `PLATFORM_ADMIN`, `MODERATOR` | Platform approvals, disputes, ranking rebuild, aggregate health only |

## End-to-End Walkthrough
1. **Booking Safety & ₹1,600 / ₹800 Direct UPI Split:**
   - Sign in as `captain.a@playgrid.local` -> `/discover` -> hold `Pitch A (5v5 Turf)` for ₹1,600.
   - Competing hold on the exact same `[start, end)` slot fails with `409 SLOT_ALREADY_ALLOCATED`.
   - In `/bookings`, submit direct UPI claim (e.g. `TEST-UPI-1600`). Note it reads `UNVERIFIED_CLAIM` (acknowledged = ₹0).
   - Sign in as `owner.cbe@playgrid.local` -> `/owner` -> acknowledge payment & confirm booking. Confirmed venue income = **₹1,600**.
   - Via API (`POST /api/v1/challenges`), Captain A posts an ₹800 open challenge linked to the booking; Captain B applies and A accepts. B submits ₹800 ref; A acknowledges.
   - Return to Owner Dashboard: **Confirmed Venue Income remains ₹1,600 (NOT ₹2,400!)**.
2. **Play Now & Explainable Matchmaking:**
   - Sign in as `solo@playgrid.local` -> `/play` -> submit a Play Now request and verify budget estimate (₹1,600 / 10 = ₹160/player vs ceiling).
   - Run **Opponent Recommendation Scorer** for `Kovai Strikers 5s` -> inspect 50/20/20/10 score breakdown.
3. **Standings & Community:**
   - Visit `/standings` and `/community` (District / State / National tabs).
4. **VenueGuard Owner-Only Safety Monitoring (SIMULATED):**
   - Sign in as `owner.cbe@playgrid.local` -> `/owner/monitoring`.
   - Click **Replay Benign Short Contact** -> ignored (no incident).
   - Click **Simulate After-Hours Presence** -> creates one `[SIMULATED]` `NEW` incident + SSE inbox alert.
   - Click **Test Duplicate Idempotency** twice -> second call returns `duplicate: true`.
   - Acknowledge -> click **View Signed Sample Evidence** -> resolve as `BENIGN`.
   - Verify `staff.cbe@playgrid.local`, `owner.pollachi@playgrid.local`, and `captain.a@playgrid.local` receive `403 FORBIDDEN` on Kovai Turf Arena incidents and media.
