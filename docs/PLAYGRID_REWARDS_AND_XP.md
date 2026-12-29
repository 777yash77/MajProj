# PlayGrid Coins, Experience Points (XP) & Cosmetic Redemption

## Three Strictly Isolated Progression Systems
1. **PlayGrid Coins (`coin_balance`):** Non-monetary, non-transferable, non-withdrawable reward balance redeemable solely for cosmetic profile items.
2. **Experience Points (`xp_total` & `level`):** Participation progression across levels `1–10`.
3. **Competitive Elo Rating (`teams.elo_rating` / `district_standings`):** Derived exclusively from verified eligible assigned ranked matches.

Completing a profile, posting, buying subscriptions, earning coins, or equipping cosmetics **never** alters competitive Elo rating, match outcomes, standings, or verification status.

## Reward Catalog (`reward_catalog`)

| Code | Category | Coins | XP | One-Time | Trigger |
|---|---|---:|---:|:---:|---|
| `PROFILE_DISPLAY_USERNAME` | PROFILE | 10 | 0 | Yes | Profile update / evaluation |
| `PROFILE_AVATAR` | PROFILE | 25 | 0 | Yes | Avatar upload |
| `PROFILE_BIO` | PROFILE | 15 | 0 | Yes | Bio >= 10 chars |
| `PROFILE_SPORTS` | PROFILE | 20 | 0 | Yes | Preferred sports set |
| `PROFILE_LOCALITY` | PROFILE | 10 | 0 | Yes | District or locality set |
| `PROFILE_POSITION` | PROFILE | 10 | 0 | Yes | Position or hand/foot set |
| `PROFILE_SKILL` | PROFILE | 10 | 0 | Yes | Skill level set |
| `PROFILE_AVAILABILITY` | PROFILE | 20 | 0 | Yes | Regular or temp availability |
| `PROFILE_COVER` | PROFILE | 20 | 0 | Yes | Cover upload |
| `PROFILE_PRIVACY_REVIEW` | PROFILE | 10 | 0 | Yes | Privacy review endpoint |
| `PROFILE_COMPLETE_BONUS` | PROFILE | 50 | 100 | Yes | All 10 steps complete (`100%`) |
| `FIRST_POST` | PARTICIPATION | 10 | 20 | Yes | `SocialController.create` |
| `FIRST_TEAM` | PARTICIPATION | 20 | 30 | Yes | `TeamService` create / permanent invite accept |
| `FIRST_VERIFIED_MATCH` | PARTICIPATION | 30 | 25 | Yes | `MatchController.verifyFixtureInternal` (permanent attendee) |
| `FIVE_VERIFIED_MATCHES` | PARTICIPATION | 50 | 50 | Yes | `appearances >= 5` |
| `TEN_VERIFIED_MATCHES` | PARTICIPATION | 100 | 100 | Yes | `appearances >= 10` |
| `FIRST_SPORTSMANSHIP` | ACHIEVEMENT | 25 | 40 | Yes | Seeded catalog entry |
| `FIRST_INDIVIDUAL_MATCH` | PARTICIPATION | 30 | 25 | Yes | Seeded catalog entry |

Maximum initial profile coins = **`200`** (`10+25+15+20+10+10+10+20+20+10+50 = 200`).

## XP Level Thresholds (`xp_level_thresholds`)
`L1: 0`, `L2: 100`, `L3: 250`, `L4: 500`, `L5: 850`, `L6: 1300`, `L7: 1900`, `L8: 2650`, `L9: 3550`, `L10: 4600`.

## Cosmetic Redemption Shop (`cosmetic_items`)

| Code | Type | Cost (Coins) |
|---|---|---:|
| `ACCENT_CLASSIC` | ACCENT | 50 |
| `THEME_STADIUM` | THEME | 75 |
| `THEME_MIDNIGHT` | THEME | 100 |
| `FRAME_AVATAR` | AVATAR_FRAME | 100 |
| `FRAME_ACHIEVEMENT` | ACHIEVEMENT_FRAME | 150 |
| `COVER_COLLECTION` | COVER_COLLECTION | 150 |
| `HEADER_SPECIAL` | HEADER_STYLE | 200 |

## API Endpoints (`/api/v1`)
- `GET /rewards/me` — full wallet, XP, level, completion status, catalog, cosmetics, ledger, achievements, reminders.
- `GET /rewards/profile-completion` — authoritative completion breakdown.
- `POST /rewards/profile-completion/review-privacy` — records `privacy_reviewed_at` and evaluates eligible grants.
- `POST /rewards/cosmetics/{itemCode}/redeem` — locked atomic purchase (`idempotencyKey` optional).
- `PUT /rewards/cosmetics/{itemCode}/equip` — toggle equip state for owned item.
- `PUT /rewards/reminders/preferences` — snooze, dismiss, disable, timezone, quiet hours.
- `POST /admin/rewards/adjust` — moderator/admin manual `ADJUST`/`REVERSAL` with mandatory reason & idempotency key.
- `GET /admin/rewards/analytics` — genuine vs synthetic separation metrics (moderator/admin only).
