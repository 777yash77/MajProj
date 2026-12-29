# PlayGrid Performance — Before & After Measurements

**Date:** 2026-12-29  
**Conditions:** Local Windows 11 workstation, JDK `20.0.1`, Spring Boot `3.5.16`, MySQL `9.7.1` (`127.0.0.1:3306`), Next.js `15.5.31` production bundle (`127.0.0.1:3000`). **Do not extrapolate local lab benchmarks into unsupported production capacity claims.**

## 1. Backend Query Optimization (Real MySQL `9.7.1`)

| Query / Dataset | Before | After | Speedup |
|---|---:|---:|---:|
| `GET /api/v1/players` (`playgrid_test`, `30` runs) | `p50=162 ms` / `p95=256 ms` | **`p50=9–18 ms` / `p95=15–22 ms`** | **`9–18×` faster** (N+1 eliminated) |
| `feed_latest` (`4,500` posts, `playgrid_sim_r2`) | `p50=417 ms` / `p95=449 ms` | **`p50=8 ms` / `p95=11 ms`** | **`52×` faster (`-98.1%`)** |
| `feed_for_you` (`4,500` posts, `playgrid_sim_r2`) | `p50=408 ms` / `p95=444 ms` | **`p50=11 ms` / `p95=32 ms`** | **`37×` faster (`-97.3%`)** |
| `feed_district` (`4,500` posts, `playgrid_sim_r2`) | `p50=185 ms` / `p95=204 ms` | **`p50=9 ms` / `p95=12 ms`** | **`21×` faster (`-95.1%`)** |
| `players_1k` (`1,000` players, `playgrid_sim_r2`) | — | **`p50=24 ms` / `p95=31 ms`** | Baseline measured |
| `venues_15` (`15` venues / `30` resources) | — | **`p50=17 ms` / `p95=24 ms`** | Baseline measured |
| `contracts_sim` | — | **`p50=1 ms` / `p95=1 ms`** | Baseline measured |
| `msgs_10k` (`10,000` messages) | — | **`p50=6 ms` / `p95=7 ms`** | Keyset indexed scan |
| `convs_10k` (`10,000` messages across `90` chats) | — | **`p50=52 ms` / `p95=60 ms`** | Watch at `100k+` messages |

## 2. Next.js `15.5.31` Bundle Sizes (Before vs After PlayGrid 4.0)

| Route | PlayGrid 3.0 First Load JS | PlayGrid 4.0 First Load JS (incl. `76` custom icons, motion engine, `6` themes) | Delta |
|---|---:|---:|---:|
| **Shared across all routes** | `103 kB` | **`103 kB`** | **`+0 kB`** |
| `/` (Home) | `115 kB` | `119 kB` | `+4 kB` |
| `/community` | `116 kB` | `120 kB` | `+4 kB` |
| `/contracts` | `116 kB` | `121 kB` | `+5 kB` |
| `/matches` | `117 kB` | `121 kB` | `+4 kB` |
| `/messages` | `118 kB` | `122 kB` | `+4 kB` |
| `/profile` | `116 kB` | `121 kB` | `+5 kB` |

*Zero third-party animation/icon packages added (`package.json` dependencies remain strictly `next`, `react`, `react-dom`).*

## 3. Flutter Material Icons Tree-Shaking & APK Builds
- `MaterialIcons-Regular.otf`: `1,645,184` bytes → **`6,764` bytes (`99.6%` reduction)**.
- Profile APK (`arm64-v8a`): `PlayGrid-v4-arm64-profile.apk` (`40,668,184` bytes, `libapp.so` `10.35 MB`, `libflutter.so` `12.14 MB`, `libvmservice_snapshot.so` `1.77 MB` for profile tooling).

## 4. Prior Lab Web Vitals & Unmeasured Targets
- Pre-`V16` Lighthouse mobile baseline (`docs/pg2-lighthouse.json`): Perf `96`, A11y `100`, CLS `0.000081`, TBT `40.5 ms`, LCP `2.51–2.73 s` (re-benchmark after pilot TLS deployment).
- **Not measured locally:** Field INP, real 3–4 GB RAM Android 60 FPS frame-timing trace, and `10,000`-player / `500,000`-message staging cluster.
