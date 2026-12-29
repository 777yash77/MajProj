# PlayGrid Reward Ledger Security & Integrity Model

## Core Controls Implemented (`V20` + `RewardService`)
1. **Row-level transactional locking (deadlock-safe):** Every balance read-modify-write (`grantOneTimeLocked`, `redeemCosmetic`, `adminAdjust`) executes `lockWallet(...)` — acquiring `SELECT ... FROM user_reward_wallets WHERE user_id = ? FOR UPDATE` **directly first** and only inserting a missing wallet via `ensureWallet` when empty. During Scenario E concurrency testing (`5` simultaneous redemptions), calling `INSERT IGNORE` *before* `FOR UPDATE` caused MySQL InnoDB S→X upgrade deadlocks on the `4` losing threads; switching to direct `FOR UPDATE` eliminated deadlocks so all losing threads return clean `409 ALREADY_OWNED`.
2. **Double-claim prevention:** `user_reward_claims` uses `PRIMARY KEY (user_id, reward_code)`. One-time rewards run `INSERT IGNORE INTO user_reward_claims`; removing and re-adding a profile field or replaying events with a new idempotency key grants `0` extra coins.
3. **Immutable auditable ledger:** `reward_transactions` stores append-only `EARN`, `REDEEM`, `REVERSAL`, and `ADJUST` rows with `balance_after`, `source_event`, `note`, `actor_user_id`, and `created_at`. Balances are never silently overwritten.
4. **Idempotency enforcement:** `UNIQUE KEY uq_rt_idem (idempotency_key)` prevents replay double-grants and double-adjustments.
5. **Non-negative balance constraints:** Enforced both in application logic (`INSUFFICIENT_COINS`, `NEGATIVE_BALANCE` -> HTTP `409`) and MySQL schema (`CHECK (coin_balance >= 0)` on `user_reward_wallets`, `CHECK (balance_after >= 0)` on `reward_transactions`).
6. **Duplicate cosmetic prevention:** `user_cosmetics` enforces `PRIMARY KEY (user_id, item_code)`; repeat purchase returns `ALREADY_OWNED` (`409`).
7. **Authorization & isolation:**
   - Unauthenticated requests to `/api/v1/rewards/**` and `/api/v1/admin/rewards/**` return HTTP `401`.
   - `/admin/rewards/adjust` and `/admin/rewards/analytics` enforce `me.isModeratorOrAdmin()` (`403` for ordinary players).
   - Every user endpoint binds solely to `CurrentUser.require().userId()` — no client-supplied `userId`, coin amount, completion `%`, or XP value is trusted.
8. **Synthetic separation:** `is_synthetic` flags tag wallets, ledger rows, and reminder states so demo/synthetic activity never inflates genuine reward analytics (`GET /admin/rewards/analytics`).
9. **Audit trail:** Cosmetic redemptions and admin adjustments call `AuditService.record(...)`.
10. **Non-monetary boundary:** Coins cannot be transferred between accounts, cashed out, wagered, or applied to venue payments/UPI coordination.
