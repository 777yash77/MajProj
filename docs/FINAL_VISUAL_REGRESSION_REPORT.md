# PlayGrid — Final Visual Regression Report (PlayGrid 4.0)

**Date:** 2026-12-29  
**Browser Engine:** Google Chrome (Playwright `1.66.1`, headless) against live Next.js `15.5.31` production bundle (`:3000`) + Spring Boot `3.5.16` (`:8080`, MySQL `9.7.1`, `V19`).  
**Android Verification:** `flutter analyze` clean, `8/8` tests passed, fresh `PlayGrid-v4-arm64-profile.apk` (`40,668,184` bytes, `lib/arm64-v8a/libapp.so` + `libflutter.so` verified).

## 1. Automated Responsive, Console & Functional Verification
- `V4_VISUAL_SUMMARY`: **`contracts_360_overflow=0`**, **`overflow_routes=NONE`** (checked `/`, `/discover`, `/play`, `/community`, `/contracts`, `/profile` at `360px`), **`console_errors=0`**.
- **Playwright Chrome E2E (`task-1902`):** **`6/6 passed (33.7 s)`**:
  1. `Official team chat delivers both ways without exposing actors` (`3.6 s`)
  2. `Cricket, community actions and responsive screens` (`13.9 s`)
  3. `Feed pagination preserves an open discussion without duplicates` (`2.8 s`)
  4. `Home, captain matchmaking, hold and owner review` (`5.8 s`)
  5. `Small-screen registration, interruption, multi-sport setup and theme` (`3.0 s`)
  6. `Public photo, captain gallery and removal` (`3.2 s`)

## 2. Visual Defects Caught & Fixed During Screenshot Inspection
1. **`Crest` initials punctuation bug (`v4-profile-light.png`):** `"Aravind (Captain A)"` initially rendered **`A(`** inside the orange shield avatar. Fixed in [ui.tsx](file:///c:/Users/yaswanth/Downloads/peekabuh/web/src/components/ui.tsx) to strip punctuation while preserving Latin & Tamil Unicode (`\u0B80-\u0BFF`) characters → renders clean **`AC`**.
2. **Plain-language label vs E2E assertion (`smoke.spec.ts:43`):** `plainStatus` converted `AWAITING_CONFIRMATION` → `"Waiting for venue"`. Updated `smoke.spec.ts` to assert `"Waiting for venue"`.

## 3. Captured Evidence Archive (`docs/release-evidence/`)
- **PlayGrid 4.0 Web (Light & Dark):** `v4-home-light.png`, `v4-home-dark.png`, `v4-community-light.png`, `v4-profile-light.png` (recaptured with `AC` fix), `v4-profile-customize-stadium.png`, `v4-profile-customize-dark.png`.
- **Responsive `360px` & Prior Passes:** `adv-community-foryou-light.png`, `adv-community-foryou-dark.png`, `adv-contracts-360.png`, `web-360-contracts-fixed.png`.
- **Android Emulator:** `android-emulator-launch.png` (`0` app crashes; `PlayGrid-v4-arm64-profile.apk` verified structurally for physical `arm64-v8a` phones).

## 4. Known Visual Coverage Gaps
- Physical Android handset screenshots (real 3–4 GB RAM device, system TalkBack, large OS font scale, live camera/GPS prompt) were **not** captured locally (emulator only).
- Live `playgrid` has `0` seeded beta bot accounts; screens above show real synthetic demo seed data (`18` users, `171` posts).
