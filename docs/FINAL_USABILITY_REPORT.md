# PlayGrid — Commercial Usability & WhatsApp Comparison Report

**Date:** 2026-12-29

## 1. Persona Evaluation

| Persona | Can Complete Core Goal? | Strengths Observed | Remaining Friction |
|---|---|---|---|
| First-time individual player | **Yes** | Clean 5-tab nav (`Home`, `Explore`, `Play`, `Messages`, `Profile`), adult-only signup, sport picker without confusing `"Solo Football"` | Account deletion (`AUTH-008`) absent; mobile profile editing limited to sport prefs |
| Casual cricket team captain | **Yes** | Team auto-gets squad chat; dynamic 8v8 lineup from 16-player roster; Open Contracts capture rain/no-show terms | Sub-features (`Contracts`, `Challenges`, `Matches`, `Bookings`) live under menu drawer in addition to `/play` |
| Competitive football team | **Yes** | Separate `RANKED` vs `FRIENDLY`, Elo replay, `1 Admin + 2 Co-admins + 2 Captains`, official masked team DM | Pure `K=24` lacks same-opponent farming cooldown |
| Sports club administrator | **Yes (Web)** | Multi-team club page, distinct player cap explained transparently, combined match history, RBAC announcements | Club management not yet built on Flutter |
| Busy turf owner | **Yes** | Walk-in + online slots share one DB trigger lock, clear `₹1,600` vs `₹800` separation, VenueGuard owner-only isolation | Negative walk-in fixed; venue cancellation now notifies reps |
| Badminton player (no team) | **Yes** | `/courts` 1v1 & 2v2 challenges without permanent team requirement | Mobile create flow for individual contracts deferred |
| Poor-internet / flaky user | **Good** | Idempotency keys on bookings/payments/likes; retryable rejected payment claim form fixed in `Reservations.tsx`; `community` preserves `?tab=` | Full offline draft sync for posts/messages deferred |
| Less tech-savvy user | **Good** | Plain INR & IST formatting, explicit `Unverified claim` language, `ScoreForm` hidden on `SCHEDULED` matches | Onboarding video/tooltip tour deferred post-pilot |

## 2. PlayGrid vs. WhatsApp Groups + Direct Venue Calling

| Workflow | WhatsApp + Phone | PlayGrid | Practical Advantage |
|---|---|---|---|
| Booking a turf slot without double-booking | Phone calls, verbal hold, frequent mix-ups | Calendar slot hold (`10m` TTL) + MySQL trigger lock | **High** — eliminates double-booking disputes |
| Finding a reliable opponent | Spamming 5+ WhatsApp groups | Open Challenges / Open Contracts filtered by sport, size, area, budget | **High** — structured proposals, zero message clutter |
| Agreeing cost split (`₹1,600` / `₹800`) & rain rules | Buried in scrollback | Versioned Open Contract + dual acceptance + separate ledger | **High** — material edit invalidates old approval |
| Confirming who is actually playing (8 of 16) | Chaotic `+1` list copies | Explicit starter/sub lineup + PlayGrid Check-In progress | **High** — stops ghost-player no-shows |
| Verifying rejected payment claim | Awkward screenshots lost in chat | `DISPUTED` state + remaining balance + resubmission form (`ADV-006`) | **High** — auditable without pretending to be escrow |
| Quick casual chat with buddies | Instant, zero friction | Auto squad chat + custom groups + 8 wallpapers + DMs | **Parity** — WhatsApp still wins for habit/reach; PlayGrid adds structured match context |

## 3. Usability Fixes Applied This Pass
1. **Rejected payment recovery (`Reservations.tsx`):** Payers can now resubmit a corrected UPI reference when an obligation is `DISPUTED` or `PARTIALLY_ACKNOWLEDGED`, showing exact remaining balance.
2. **Removed misleading premature score box (`matches/page.tsx`):** `ScoreForm` is no longer shown while a fixture is still `SCHEDULED`.
3. **Feed tab persistence (`community/page.tsx`):** Active tab syncs with `?tab=<TAB>` URL param so browser refresh and returning from a profile preserve context.
4. **Prevented duplicate venue chats (`MessagingController.venue()`):** Repeated clicks reopen the existing booking-linked `VENUE` thread.
5. **Clear `400` / `404` JSON errors (`GlobalExceptionHandler.java`):** Eliminated confusing `500 INTERNAL_ERROR` on malformed JSON or bad date strings.
