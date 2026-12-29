# PlayGrid Design System

**Date:** 2026-12-29  
**Source of Truth:** [globals.css](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/app/globals.css) (Web) and [main.dart](file:///c:/Users/yaswanth/Downloads/peekabuh/mobile/lib/main.dart) (Flutter).

## 1. Brand Color Tokens

| Token | Light Mode | Dark Mode | Role |
|---|---|---|---|
| `--bg` | `#F4F6F8` | `#0D141B` | Page canvas |
| `--surface` | `#FFFFFF` | `#192531` | Card / panel surface |
| `--ink` | `#101B27` | `#F4F7FB` | Primary text |
| `--muted` | `#536274` | `#BDC9D5` | Secondary metadata text |
| `--line` | `#D9E0E6` | `#374658` | Hairline dividers / borders |
| `--green` | `#28613A` | `#C5F542` | Primary semantic accent (Pitch Green / Lime) |
| `--soft` | `#E4F4E5` | `#233E34` | Subtle tinted chip / callout fill |
| `--lime` | `#C5F542` | `#C5F542` | Strategic athletic highlight (CTAs, active bar) |
| `--nav` | `#101820` | `#101820` | Top header & high-contrast masthead |

## 2. Profile Theme & Contrast-Safe Accent Presets (`V19`)
- **Themes:** `CLASSIC`, `STADIUM`, `MIDNIGHT`, `MINIMAL`, `COMPETITIVE`, `COMMUNITY` (curated header banner gradients + readable accent pairs — arbitrary unreadable hex colors are prohibited server-side).
- **Accent presets:** `PITCH_GREEN`, `ELECTRIC_LIME`, `ROYAL_BLUE`, `CRIMSON`, `AMBER`, `SLATE` (automatically lightened in dark mode for WCAG legibility).
- **Layout densities:** `BALANCED` (default), `COMPACT`, `SHOWCASE`.

## 3. Typography & Layout Scale
- **Body:** `Manrope` (`200–800`, self-hosted `/manrope.woff2`, `0.925rem / 1.55`, `font-display: swap`).
- **Display:** `Barlow` Italic `800` (self-hosted `/barlow.woff2`, `clamp(2.4rem, 5vw, 4rem)` uppercase).
- **Container:** `min(1480px, 95%)`, fluid padding `clamp(16px, 2vw, 24px)`, grid gap `clamp(16px, 2vw, 26px)`.
- **Border radius:** `13px` panels, `10–12px` inputs/buttons, `999px` status/rank pills.
- **Zero bloated CSS frameworks:** Pure CSS custom properties + Tailwind v4 utility base (`103 kB` shared JS).

## 4. Accessibility Rules
- System theme respected automatically on first visit (`prefers-color-scheme`), with user override persisted in `localStorage` (`pg-theme`) / `FlutterSecureStorage` (`theme`).
- Touch targets `>= 44px` on mobile controls (`48px` minimum on Flutter `FilledButton`).
- Every icon-only button carries `aria-label` or `semanticsLabel`; decorative SVGs use `aria-hidden`.
- `prefers-reduced-motion: reduce` disables all non-essential transitions and keyframes globally.
