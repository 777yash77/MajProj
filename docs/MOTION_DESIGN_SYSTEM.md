# PlayGrid Motion Design System

**Date:** 2026-12-29  
**Implementations:** [globals.css](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/globals.css) + [motion.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/components/motion.tsx) (Web) and [motion.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/core/motion.dart) (Flutter).

## 1. Centralized Timing & Easing Tokens

| Token | Duration | Intended Purpose |
|---|---:|---|
| `--dur-instant` / `PlayGridMotion.instant` | **`90 ms`** | Immediate visual acknowledgement |
| `--dur-press` / `PlayGridMotion.press` | **`140 ms`** | Button / dock / card tactile press scale (`0.96`) |
| `--dur-fast` / `PlayGridMotion.fast` | **`180 ms`** | Color/border/hover transitions, small state swaps |
| `--dur-base` / `PlayGridMotion.base` | **`240 ms`** | Card entrance, Match Centre progress bar step |
| `--dur-page` / `PlayGridMotion.page` | **`300 ms`** | Screen transitions (`FadeForwardsPageTransitionsBuilder` on Android) |
| `--dur-celebrate` / `PlayGridMotion.celebrate` | **`520 ms`** | Verification/milestone banner entrance |

- **Deceleration curve:** `cubic-bezier(0.22, 1, 0.36, 1)`
- **Spring curve (subtle overshoot):** `cubic-bezier(0.34, 1.4, 0.64, 1)`
- **Standard curve:** `cubic-bezier(0.2, 0, 0, 1)`

## 2. Reusable Motion Components
- **Web (`motion.tsx`):** `MatchProgressTimeline`, `DiscoveryPulse` (honest radar without fake `%`), `GeoCheckInVisual` (animated geofence ring; never shows verified before backend `200`), `SkeletonCard` (`feed`, `venue`, `profile`, `row`), `CelebrationBanner`.
- **Micro-interactions (`globals.css`):** `.likeBtn.is-liked svg` (`pg-heart-pop` `320 ms`), `.saveBtn.is-saved svg` (`pg-pop` `260 ms`), `.card` (`pg-fade-up`), `.pgNewPostsPill`, `.pgSkel` (`pg-shimmer`).
- **Flutter (`motion.dart`):** `PressScale`, `RankBadge`, `SkeletonBox`, `MatchProgressBar`.

## 3. Performance & Reduced-Motion Guarantees
- Zero heavy third-party animation libraries (`0` Lottie/Rive/Framer bloat added).
- GPU-composited **`transform`** and **`opacity`** only on web; no layout-thrashing animations or large blur filters.
- Global `@media (prefers-reduced-motion: reduce)` collapses all web animation/transition durations to `0.01ms`.
- Flutter wraps every animation duration via `PlayGridMotion.resolve(context, duration)` checking `MediaQuery.disableAnimationsOf(context)`.
- Low-RAM Android optimization: `SkeletonBox` avoids continuous shimmer loops to preserve battery & frame budget on 3–4 GB RAM phones.
