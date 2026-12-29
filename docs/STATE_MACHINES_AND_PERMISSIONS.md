# State Machines & Permission Matrix

## Booking Lifecycle
`HOLD -> AWAITING_CONFIRMATION -> CONFIRMED -> COMPLETED`
- Expired `HOLD` transitions to `EXPIRED` (allocation set to `RELEASED`).
- Cancellation from `HOLD`, `AWAITING_CONFIRMATION`, or `CONFIRMED` transitions to `CANCELLED` (allocation set to `RELEASED`, audit reason saved).
- Payment status is tracked separately on `bookings.payment_summary_status` and `payment_obligations.status`.

## Match preparation
New team fixtures progress through DRAFT → OPPONENT_CONFIRMED → LINEUPS_CONFIRMED → AWAITING_CHECK_IN → READY_TO_START → IN_PROGRESS → RESULT_PENDING → VERIFIED. The preparation API labels VERIFIED as COMPLETED. A fixture already inside its check-in window can advance directly from both confirmed lineups to AWAITING_CHECK_IN. A substitute promotion can move READY_TO_START back to AWAITING_CHECK_IN. Revisions clear approvals, lineups and attendance. An expired window ends an unstarted fixture. Cancellation leaves the separate booking untouched. Disputes use the existing score review process.

Only an authorised home representative proposes terms for a confirmed booking. An independent opponent representative must approve the current version. Only the relevant team representatives may select their roster. Only invited players can answer. Independent booking managers may attest attendance with an audited reason. The start transaction checks the slot, teams, active membership, confirmed lineups and attendance. See [check-in parameters](PLAYGRID_2_PROGRESS.md).

## Legacy fixture lifecycle
`SCHEDULED -> CHECK_IN_OPEN -> IN_PROGRESS -> RESULT_PENDING -> VERIFIED`
- Mismatched captain submissions transition to `DISPUTED` (stats blocked until moderator `/resolve`).
- Verified result corrections increment `result_version` and trigger full deterministic Elo + standings replay.

## VenueGuard Incident Lifecycle
`NEW -> ACKNOWLEDGED -> UNDER_REVIEW -> RESOLVED` (`BENIGN`, `CONFIRMED_BY_HUMAN`, `UNDETERMINED`, `FALSE_POSITIVE`)
- Explicit recorded reopen only: `RESOLVED -> UNDER_REVIEW`.
- Every state change writes an immutable row to `incident_transitions` and `audit_events`.

## Role & Object-Level Permission Matrix

| Capability | Guest | Player | Captain / Co-Cap | Booking Staff | Security Staff | Venue Owner | Platform Admin |
|---|---|---|---|---|---|---|---|
| Browse approved venues & standings | Yes | Yes | Yes | Yes | Yes | Yes | Yes |
| Create booking hold / quote | No | Yes | Yes | Yes | Yes | Yes | Yes |
| Confirm/cancel venue booking & walk-ins | No | Own cancel only | Own cancel only | Assigned venue | Only if flagged | Own venue | No |
| Acknowledge direct ₹1,600 venue receipt | No | No | No | Assigned venue | Only if flagged | Own venue | No |
| Acknowledge direct ₹800 team share | No | No | Recipient captain | No | No | No | No |
| Team group chat & permanent roster | No | Permanent only | Permanent only | No | No | No | No |
| Approve agreement / sign series | No | No | Current cap/co-cap | No | No | Own venue dates | No |
| Resolve result disputes / strikes | No | No | No | No | No | No | Yes (+ Moderator) |
| Approve pending venues | No | No | No | No | No | No | Yes |
| View VenueGuard cameras / incidents | No | **403** | **403** | **403 (default)** | Assigned venue | Own venue | **Aggregate counts only** |
| Request signed CCTV evidence link | No | **403** | **403** | **403 (default)** | Explicit flag only | Own venue | **403 (no implicit access)** |
| Run VenueGuard dev simulator | No | **403** | **403** | **403** | Dev only + flag | Dev only + own venue | **403** |
