# PlayGrid Business Logic Reference

Authoritative single-source rules enforced strictly in `backend/` (never duplicated as client-side truth).

## 1. Time, Money & Identifiers
- **Timestamps:** Stored in UTC (`DATETIME(6)` / `java.time.Instant`); default display timezone `Asia/Kolkata` (`IST`).
- **Money:** Integer paise (`BIGINT` / `long`, e.g., `160000` = `₹1,600.00`). Floating-point arithmetic is forbidden for money.
- **UUIDs:** Stored as `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` with Hibernate `preferred_uuid_jdbc_type: CHAR`.

## 2. Membership, Roles & Subscriptions
- **Max permanent teams per player:** **`3`** active permanent teams across all sports (guests excluded).
- **Team leadership:** `1` `ADMIN`, max `2` `CO_ADMIN`, max `2` `CAPTAIN`. Removed admins lose privileges immediately.
- **Subscription plans (`V15`):**
  - `FREE`: `₹0` (`0` paise) — `11` permanent team members.
  - `PRO`: `₹499/mo` (`49900` paise) — `16` permanent team members.
  - `ELITE`: `₹1,499/mo` (`149900` paise) — `25` permanent team members.
  - `CLUB`: `₹2,999/mo` (`299900` paise) — `120` unique permanent players across child teams.
- **Downgrades:** Block new member additions while over capacity; never silently eject existing members.
- **Competitive neutrality:** Paid plans, coins, and cosmetics never influence Elo, standings, or verification.

## 3. Booking Intervals & Double-Booking Protection
- Half-open intervals **`[start, end)`**.
- Active allocations (`HOLD`, `AWAITING_CONFIRMATION`, `CONFIRMED`, `MANUAL_BLOCK`, `MAINTENANCE`) are protected by:
  1. Transactional `SELECT ... FOR UPDATE` row locking on `resources`.
  2. Explicit pre-insert overlap check.
  3. MySQL `BEFORE INSERT` / `BEFORE UPDATE` triggers (`trg_alloc_no_overlap_ins`, `trg_alloc_no_overlap_upd`).
- Hold TTL: **`10` minutes** (`expiry-check-interval-ms: 15000`).
- **Booking preservation:** Opponent withdrawal or matchmaking failure does **not** delete a confirmed venue booking.

## 4. Direct Payment Separation
- Venue obligation (e.g., `160000` paise = `₹1,600`) and team-to-team share obligation (e.g., `80000` paise = `₹800`) are tracked separately to prevent double counting.
- Payment evidence claims transition to `DISPUTED` on rejection and decrement `claimed_paise` appropriately; PlayGrid holds zero funds and executes no automatic bank refunds.

## 5. Versioned Agreements, Contracts & Lineups
- Any material change to schedule, venue, price, format, or player count increments `version` / `version_number` and invalidates prior approvals/acceptances.
- Both sides must accept the exact same version before confirmation.
- Permanent roster size and match lineup size are independent; overlapping confirmed assignments across fixtures or court games are rejected under sorted `users FOR UPDATE` row locks.

## 6. GPS Attendance & Match Start (`PreparationService`)
- Window: **`[start - 30 min, min(start + 15 min, end))`**.
- Venue geofence radius: `25–500 m` (owner-configured).
- Max accuracy: `min(50 m, radius / 2)`.
- Observation freshness: `[now - 45s, now + 5s]`.
- Check: `Haversine(player, venue) + accuracy <= radius`.
- Match start requires `READY_TO_START` — every agreed starter on **both** teams verified as present.
- Assisted check-in requires independent venue booking manager (cannot self-verify or be a team official).

## 7. Competitive Integrity & No-Show Strikes
- Seed Elo = `1200`, `K = 24`, updated deterministically once per verified eligible assigned ranked fixture via chronological replay.
- Friendlies, practice, guest games, and unverified self-reports never alter official district standings.
- Discrepant captain score submissions transition to `DISPUTED` and halt Elo updates until moderator resolution.
- Two unreversed verified no-show strikes in the same series record one administrative loss, stored distinctly from played losses.

## 8. Profile Completion, Coins, XP & Reminders (`V20`)
- Completion: `10` weighted steps = `100%`; max `200` profile coins (incl. `50` bonus + `100` XP).
- One-time grants enforced via `user_reward_claims` PK + `reward_transactions.idempotency_key` + `lockWallet(...)` direct `FOR UPDATE`.
- Reminders: `24h`, `72h`, `168h`, `336h` (max `4`); stops permanently on `completed_once = TRUE`; respects snooze, dismiss, disable, IANA timezone, and quiet hours (`22:00–07:00`).
