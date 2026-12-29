# PlayGrid Animation Duration Audit

**Policy:** Immediate/ordinary transitions `<= 300ms`; celebratory transitions `<= 400ms`; zero artificial delays; full reduced-motion compliance.

## Centralized Web Tokens ([globals.css](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/globals.css))

| Token | Duration | Purpose | Policy Check |
|---|---:|---|---|
| `--dur-instant` | `60ms` | Immediate state ticks | PASS (`<= 300ms`) |
| `--dur-press` | `100ms` | Button tap/press scale | PASS (`<= 300ms`) |
| `--dur-fast` | `130ms` | Hover/border/color feedback | PASS (`<= 300ms`) |
| `--dur-toggle` | `160ms` | Toggle switches, chips | PASS (`<= 300ms`) |
| `--dur-base` | `200ms` | Component fade/enter/bars | PASS (`<= 300ms`) |
| `--dur-page` | `240ms` | Panel/route reveals | PASS (`<= 300ms`) |
| `--dur-celebrate` | `340ms` | Verification/achievement pop | PASS (`<= 400ms`) |

## Centralized Flutter Tokens ([motion.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/core/motion.dart))

| Token | Duration | Policy Check |
|---|---:|---|
| `PgMotion.instant` | `60ms` | PASS (`<= 300ms`) |
| `PgMotion.press` | `100ms` | PASS (`<= 300ms`) |
| `PgMotion.fast` | `130ms` | PASS (`<= 300ms`) |
| `PgMotion.toggle` | `160ms` | PASS (`<= 300ms`) |
| `PgMotion.base` | `200ms` | PASS (`<= 300ms`) |
| `PgMotion.page` | `240ms` | PASS (`<= 300ms`) |
| `PgMotion.celebrate` | `340ms` | PASS (`<= 400ms`) |

## Fixes Applied During This Audit
- `globals.css:477`: `pulse 0.7s ease-in-out alternate 3` tightened to `pulse 0.3s ease-in-out alternate 2`.
- `globals.css:828`: `kick 0.6s ease-out` tightened to `kick 0.3s ease-out`.
- Removed duplicate `.pgCoinTick` / `.pgCompletionBar` / `.pgStepGrid` CSS declarations.
- Verified `pg-heart-pop` (`180ms`), `pg-pop` (`160ms`), `.pgCompletionFill` (`220ms`).

## Non-Blocking Ambient Loops (Exceptions Documented)
- `.pgRadar` (`1.6s infinite`, `0.8s` offset) — live non-blocking matchmaking/GPS pulse indicator; never delays user interaction or data rendering.
- `.pgSkeleton` (`pg-shimmer 1.3s linear infinite`) — loading shimmer shown strictly while requests are in flight.

## Accessibility & Artificial Delay Check
- `@media (prefers-reduced-motion: reduce)` forces `animation: none !important; transition: none !important; transform: none !important;`.
- Zero `setTimeout` / `Future.delayed` artificial waits exist in reward redemption, profile saving, GPS check-in, or booking flows.
