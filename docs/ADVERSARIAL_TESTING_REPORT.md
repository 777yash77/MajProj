# PlayGrid — Adversarial Testing & 20 Real-World Scenarios Report

**Date:** 2026-12-29  
**Test Harness:** [AdversarialSimulationTest.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/test/java/com/playgrid/AdversarialSimulationTest.java) + [ReleaseCertificationIntegrationTest.java](file:///c:/Users/yaswanth/Downloads/peekabuh/backend/src/test/java/com/playgrid/ReleaseCertificationIntegrationTest.java) (`adversarialScenarioFixesRegression`).

## 1. All 20 Difficult Real-World Sports Scenarios

| # | Real-World Scenario | Initial Observed Result | Fix Applied | Post-Fix Verified Outcome |
|---|---|---|---|---|
| 1 | Cricket team books venue, finds no opponent | `unmatched_booking_status=CONFIRMED` | None needed | **PASS** — booking stays valid, never auto-cancelled |
| 2 | Opponent withdraws 5 min before match | Manual cancel supported; no auto replacement | None (policy) | **PARTIAL / DOCUMENTED** — manual cancel & re-search available |
| 3 | Both teams arrive, 1 starter missing | `BLOCKED:MATCH_CONDITION` | None needed | **PASS** — start strictly blocked until all agreed starters verified |
| 4 | Selected substitute arrives late | Independent sub verification supported | None needed | **PASS** — sub checks in independently |
| 5 | Player GPS accuracy `65m` (> `50m`) at venue | `BLOCKED:MATCH_CONDITION` | None needed | **PASS** — actionable message suggests outdoors or venue staff |
| 6A | Venue suspended **between quote and hold** | **`ALLOW_BUG`** (booked suspended venue!) | `BookingService.createHoldFromQuote` re-checks `active` & `APPROVED` | **`BLOCKED:VENUE_UNAVAILABLE`** (**FIXED**) |
| 6B | Venue owner cancels confirmed booking | Linked fixture stayed `DRAFT` silently | `BookingService.cancelBooking` cancels pre-match fixtures, `OPEN` obs, notifies reps | **`CANCELLED` + rep notifications** (**FIXED**) |
| 7 | Rain prevents outdoor match (booking cancel) | Same orphan-fixture gap as 6B | Same fix as 6B | **`CANCELLED` + rep notifications** (**FIXED**) |
| 8 | Two teams disagree about final score | Single `OPEN` dispute; Elo untouched | Prior cert fix verified | **PASS** (`openCount=1`) |
| 9 | Admin tries to leave team during active contract | `BLOCKED:TRANSFER_ADMIN_FIRST` | None needed | **PASS** (`CAPTAIN`/`CO_ADMIN` can leave cleanly; slot freed) |
| 10 | Team downgraded `PRO → FREE` with `12` players | `before=12 after=12` | None needed | **PASS** — zero silent ejections; new adds blocked |
| 11 | Player joins 4th permanent team | `BLOCKED:MAX_TEAMS_REACHED owned=3` | None needed | **PASS** |
| 12 | Two opponents selected/accepted concurrently | `simultaneous_select_winners=1` | None needed | **PASS** (`FOR UPDATE` row lock) |
| 13 | 5-match contract ends on **2 cancelled** fixtures | **`ACTIVE`** (stuck forever!) | `ContractController.updateFixtureStatus` checks remaining on `CANCELLED` too | **`COMPLETED`** (or `CANCELLED` if 0 completed) (**FIXED**) |
| 14 | Team claims `₹800`; recipient denies receiving | **`CLAIMED claimed_paise=80000`** + UI dead end | `PaymentService.acknowledgeEvidence` sets `DISPUTED`, decrements `claimed_paise`, notifies payer; `Reservations.tsx` allows resubmission | **`DISPUTED claimed_paise=0 ack_paise=0`** (**FIXED**) |
| 15 | Team wins 8 straight ranked games vs same rival | `farmA=1276`, `feederB=1124` (`+76` Elo) | Documented (not silently changed) | **LIMITATION** — pure `K=24` has diminishing returns but no head-to-head cooldown cap |
| 16 | **Substitute** removed after check-in | **`READY_TO_START → OPPONENT_CONFIRMED`** (false reset!) | `TeamService.removeOrLeaveMember` resets readiness only for `substitute=FALSE`; cleans `conversation_members` | **`READY_TO_START → READY_TO_START`** (`still_in_conv_members=0`) (**FIXED**) |
| 17 | Match rescheduled after check-in | `reschedule_clears_attendance=true ver=2` | None needed | **PASS** — invalidates old attendance & bumps version |
| 18 | Venue doubles price after booking confirmed | `price_frozen=true old=160000 after=160000` | None needed | **PASS** |
| 19 | Club admin removes team with active obligations | No destructive delete endpoint (status only) | None needed | **PASS** — prevents orphan FK corruption |
| 20 | User deletes account during unresolved dispute | `NOT_IMPLEMENTED` (no delete endpoint) | Deferred (`AUTH-008`) | **DOCUMENTED** — no orphan corruption possible today; required before public commercial launch |

## 2. Additional Adversarial & Clean-Deployment Defects Discovered & Fixed (`ADV-001` – `ADV-012`)

| ID | Sev | Finding | Fix & Verification |
|---|---|---|---|
| **ADV-001** | **P1** | Clean non-demo (`prod`) DB migrated `V1`–`V17` with **`0` districts** (`DemoDataSeeder` gated) | `V18__catalog_districts_and_perf_indexes.sql` (`INSERT IGNORE` 6 districts + indexes) |
| **ADV-002** | **P1** | Fresh `dev` seed crashed: `DemoDataSeeder.mkTeam` inserted `role="CAPTAIN"` with `captain_slot=NULL` (violated `V16` `chk_captain_slot`) and skipped auto `TEAM_GROUP` chat | Changed to `"ADMIN"` + provisioned `TEAM_GROUP` inside `mkTeam` |
| **ADV-003** | **P1** | `application-prod.yml` allowed fallback to hardcoded `DEV_ONLY_...` JWT secret if `JWT_SECRET` unset | Added `playgrid.jwt.secret: ${JWT_SECRET}` + fail-fast startup guard in `JwtTokenService` for `prod` |
| **ADV-004** | **P1** | Suspended venue bookable from pre-existing quote + negative walk-in price allowed | Fixed in `BookingService`; regression tested (`VENUE_UNAVAILABLE`, negative rejected) |
| **ADV-005** | **P1** | Booking cancellation left linked fixtures & `OPEN` obligations orphaned silently | Fixed in `BookingService.cancelBooking` + rep notifications; regression tested |
| **ADV-006** | **P1** | Rejected payment claim left `status='CLAIMED'`, `claimed_paise=80000`, duplicate disputes allowed, UI blocked resubmission | Fixed in `PaymentService` + `Reservations.tsx`; regression tested |
| **ADV-007** | **P1** | 5-match contract stuck `ACTIVE` on trailing cancel; bad dates threw `500`; no-show allowed on terminal fixtures / reopenable after decision | Fixed in `ContractController`; regression tested (`INVALID_EXPIRY`, `COMPLETED`) |
| **ADV-008** | **P2** | Removing substitute reset `READY_TO_START` fixture; `conversation_members` not explicitly cleaned | Fixed in `TeamService.removeOrLeaveMember`; verified in `SCENARIO_16` |
| **ADV-009** | **P2** | `4.5k`-post feeds took `185–417 ms` p50 (pre-`LIMIT 20` joins/subqueries) | Inner `LIMIT 20` pagination rewrite in `SocialController.feed()` → **`8–11 ms` p50** (`21–52×` faster) |
| **ADV-010** | **P2** | Malformed JSON / bad dates fell through to `500` | Added `HttpMessageNotReadableException` + `DateTimeParseException` → **`400 BAD_REQUEST`** (live HTTP verified!) |
| **ADV-011** | **P2** | Repeated clicks on `POST /conversations/venue/{booking}` created duplicate `VENUE` chats | Added deduplication query in `MessagingController.venue()` |
| **ADV-012** | **P2** | Web `matches` rendered `ScoreForm` for `SCHEDULED`; `community` lost active tab on refresh/Back; `README.md` duplicate `### 1.` | Fixed in `matches/page.tsx`, `community/page.tsx` (`?tab=` URL sync), and `README.md` |
| **ADV-013** | **P2** | `RateLimitFilter` unbounded IP map & `SseNotificationHub` unbounded tabs per user | Hard-capped `buckets` at `10,000` & SSE emitters at `5`/user |

## 3. Randomized Property-Based Fuzzing (`seed = 2026122999L`, `200` ops)
- `bookingAttempts = 65` (overlapping 30-min offsets across days 20–24), `bookingConflicts = 20` cleanly rejected (`SLOT_ALREADY_ALLOCATED`), `likeOps = 59` (idempotent `INSERT IGNORE`), zero-length quote probes all rejected.
- **Post-fuzz invariants:** **`10/10` = `0` violations.**
