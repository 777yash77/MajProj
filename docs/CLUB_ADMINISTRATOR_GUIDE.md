# PlayGrid Club Administrator Guide

## 1. Purpose of Clubs
A **Club** (`clubs` table, `/clubs` route) is an umbrella organization that owns multiple teams across sports (for example, Cricket, Football, and Volleyball teams under one local sports club).

## 2. Club Creation, Branding & Announcements
- Create a club (`POST /api/v1/clubs`) with name, tagline, home ground, district, logo, and cover photo (`V17`).
- View club roster and combined stats via `GET /api/v1/clubs/{clubId}` and `GET /api/v1/clubs/{clubId}/details`.
- Publish shared announcements to all child teams (`POST /api/v1/clubs/{clubId}/announcements`).
- Publish official public posts on behalf of the club (`POST /api/v1/posts` with `clubId`, restricted to club administrators).

## 3. Permissions & Boundary Isolation
- Club administration is tracked in `club_admins` (`isClubAdmin(clubId, userId)`).
- Ordinary team captains/admins manage **only** their assigned team and do **not** gain unauthorized access to sibling club teams or club-wide administration.

## 4. Club Subscription Entitlements
- **Club plan (`CLUB`):** `₹2,999/month` (`299900` paise), capacity **`120` unique active permanent players** counted across all child teams belonging to the club.
- A player who belongs to both the club's Football and Cricket teams is counted **once** toward the `120`-member limit (and still respects the global `3`-permanent-team cap per player).
- Plan changes are managed via `POST /api/v1/subscriptions/teams/{teamId}/change`. Simulated/manual activations are explicitly labeled and do not represent live payment-gateway billing.
