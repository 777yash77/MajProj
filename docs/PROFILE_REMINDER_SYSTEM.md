# PlayGrid Profile Completion Reminder System

**Implementation:** `RewardService.processDueReminders(Instant now)`, `profile_reminder_state`, `profile_reminder_log` (`V20__profile_completion_rewards_and_reminders.sql`).

## Schedule & Limits
Maximum **4 automatic in-app reminders** per eligible incomplete account, gated strictly by elapsed hours since `users.created_at`:
1. **Stage 1:** `24 hours` (`1d`) — contextual next missing field + coin incentive.
2. **Stage 2:** `72 hours` (`3d`) — current completion `%` for local discovery.
3. **Stage 3:** `168 hours` (`7d`) — completion `%` + remaining PlayGrid Coins.
4. **Stage 4:** `336 hours` (`14d`) — final polite reminder; permanently stops automatic sequence.

Zero daily spam; no reminders are sent at registration (`0h`) or after stage 4.

## Eligibility & Safety Controls
Reminders are skipped when ANY of the following holds:
- `users.enabled = FALSE` (deactivated accounts).
- `profile_reminder_state.is_synthetic = TRUE` (synthetic/demo accounts).
- `completed_once = TRUE` (profile reached `100%` at any point — removing a field later does **not** restart the sequence).
- `dismissed = TRUE` or `disabled = TRUE`.
- `reminders_sent >= 4`.
- `snoozed_until > now` (user chose *Remind me later*, capped at 336h / 14d).
- Current local hour in the user's configured IANA `timezone` (default `Asia/Kolkata`) falls within `[quiet_start_hour, quiet_end_hour)` (default `22:00`–`07:00`).

Invalid timezones submitted via `PUT /api/v1/rewards/reminders/preferences` are rejected with HTTP `400` (`INVALID_TIMEZONE`).

## Duplicate Execution Protection
- `profile_reminder_log` enforces `UNIQUE KEY uq_prl_user_stage (user_id, stage)`.
- Every notification insert is gated by `INSERT IGNORE INTO profile_reminder_log`; if `logged == 0`, no notification is created even under concurrent or repeated scheduler runs.
- `processDueReminders` proactively inserts missing `profile_reminder_state` rows for enabled users who never visited `/profile` or `/rewards`.

## Messaging Tone & Deep Links
All reminders use respectful, non-manipulative copy without urgency or guilt, and link directly to `/profile?tab=EDIT&focus=<nextActionCode>`. Delivery is in-app (`notifications` table, category `PROFILE`, `simulated = FALSE`). No paid push/SMS provider is introduced.
