# PlayGrid Final UI/UX Verification

**Date:** 2026-12-29  
**Browser Engine:** Playwright (`channel: "chrome"`, `--workers=1`)

## Rendered Screens Verified (V5 Evidence in `docs/release-evidence/`)
- [v5-rewards-light.png](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/release-evidence/v5-rewards-light.png) — Desktop `1280×800`, light theme: wallet, XP bar, 10-step completion checklist, 7-item cosmetic shop, reward catalog, achievements, reminder preferences, ledger history.
- [v5-rewards-dark.png](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/release-evidence/v5-rewards-dark.png) — Desktop `1280×800`, dark theme: clean contrast on cards, bars, pills, and borders.
- [v5-profile-completion-light.png](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/release-evidence/v5-profile-completion-light.png) — Desktop `1280×800`: `AC` crest (punctuation-clean initials), backend-authoritative `35%` completion card (`Rewards`, `Complete profile`, `Hide`, non-monetary disclaimer), 6 profile tabs.
- [v5-rewards-360.png](file:///c:/Users/yaswanth/Downloads/peekabuh/docs/release-evidence/v5-rewards-360.png) — Mobile `360×800`: **`scrollWidth = 360` / `innerWidth = 360` (`overflow: false`)**, clean 5-destination bottom dock (`Home`, `Explore`, `Play`, `Messages`, `Profile`).

## Visual Bugs Found & Fixed via Screenshot Inspection
1. **`"CLAIMED"` badge rendered as `"UNVERIFIED CLAIM"`** in the Reward catalog (`plain.ts` mapped payment-claim status `CLAIMED`). Replaced with `<span className="rolePill">Claimed</span>` in `web/src/app/rewards/page.tsx`.
2. **`"Add"` label wrapped mid-word (`"Ad\nd"`)** in narrow `.pgStepItem` tiles. Added `flex-shrink: 0; white-space: nowrap; font-weight: 700` to `.pgStepItem > span:last-child` in `globals.css`.
3. **Quiet hours inputs stacked vertically** on desktop. Added `flexWrap: "nowrap"` and `minWidth: 0` on the two hour inputs.

## Overflow & Runtime Errors
- Desktop `1280×800` horizontal overflow: **`false`**.
- Mobile `360×800` horizontal overflow: **`false` (`360px / 360px`)**.
- Browser `console.error` / `pageerror`: **`0`**.
- Previously captured V4 screenshots preserved in `docs/release-evidence/` (`v4-home-light.png`, `v4-home-dark.png`, `v4-profile-light.png`, `v4-profile-customize-stadium.png`, `v4-profile-customize-dark.png`, `v4-community-light.png`).
