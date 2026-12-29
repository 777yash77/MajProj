# PlayGrid Profile Completion Engine

**Source of Truth:** Backend-only (`com.playgrid.rewards.application.RewardService.evaluateProfileCompletion`). Frontend never computes or submits authoritative percentages or coin awards.

## Weighted Fields (Total = 100%)

| Step Code | Label | Weight | Coins | Completion Criterion | Field Anchor |
|---|---|---:|---:|---|---|
| `PROFILE_DISPLAY_USERNAME` | Display name & username | 10% | 10 | Non-blank `display_name` AND `username` matching `^[a-z0-9_]{3,32}$` | `username` |
| `PROFILE_AVATAR` | Profile photograph | 15% | 25 | Non-blank `avatar_url` | `avatar` |
| `PROFILE_BIO` | Player biography | 10% | 15 | `bio` length >= 10 characters | `bio` |
| `PROFILE_SPORTS` | Preferred sports | 15% | 20 | Non-blank `sports_csv` | `sports` |
| `PROFILE_LOCALITY` | District or locality | 10% | 10 | `district_id IS NOT NULL` OR non-blank `search_opt_in_area` | `locality` |
| `PROFILE_POSITION` | Position or playing style | 10% | 10 | Non-blank `positions_csv` OR non-blank `preferred_hand_foot` (supports individual sports such as Badminton, Tennis, Table Tennis) | `position` |
| `PROFILE_SKILL` | Skill level | 10% | 10 | Non-blank `experience_band` | `skill` |
| `PROFILE_AVAILABILITY` | Playing availability | 10% | 20 | Non-blank `availability_note` OR non-blank `temp_availability` | `availability` |
| `PROFILE_COVER` | Cover photograph | 5% | 20 | Non-blank `cover_url` | `cover` |
| `PROFILE_PRIVACY_REVIEW` | Privacy preferences review | 5% | 10 | `privacy_reviewed_at IS NOT NULL` | `privacy` |
| `PROFILE_COMPLETE_BONUS` | 100% completion bonus | — | 50 (+100 XP) | All 10 steps complete (`100%`) | — |
| **Total** | | **100%** | **200 coins** | Plus `100` XP & `PROFILE_COMPLETE` badge | |

## Privacy & Non-Coercion Guarantees
- Does **not** require exact residential address, phone number, government ID, date of birth, public contact info, or external social media links.
- Does **not** require making a profile public; `PRIVATE` and `PLAYERS_ONLY` profiles can reach `100%`.
- Coin values are read dynamically from the `reward_catalog` table.
- Default values created by `AuthService.register` (default Coimbatore district, default `FOOTBALL`, default `INTERMEDIATE`) currently contribute `40` coins on first evaluation while keeping percentage strictly below `100%`.

## UX Integration
- Web `/profile`: compact backend-authoritative completion bar with `Rewards`, `Complete profile`, and `Hide` controls; replaces with `100% Profile Complete` pill once complete. Supports `?tab=EDIT&focus=<fieldAnchor>` deep links.
- Web `/rewards`: full 10-step checklist linking directly to `/profile?tab=EDIT&focus=...`, plus one-click `Review privacy (+10)`.
- Flutter Profile tab: compact live completion `%` and next-action hint from `GET /api/v1/rewards/me`.
