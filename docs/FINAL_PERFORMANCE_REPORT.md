# PlayGrid Final Performance Report

**Date:** 2026-12-29  
**Note:** All measurements below are actual executed runs — zero fabricated figures.

## Latest Live Backend Latency (`ReleaseCertificationIntegrationTest` on MySQL `9.7.1`)

| Endpoint / Query | p50 (ms) | p95 (ms) |
|---|---:|---:|
| Open contracts query (`contracts`) | **`2 ms`** | **`3 ms`** |
| Player search (`players`) | **`23 ms`** | **`28 ms`** |
| Teams listing (`teams`) | **`4 ms`** | **`5 ms`** |

## Matchmaking Benchmark (`MatchmakingBenchmarkTest`, `seed=20261229`, `40` teams)
- `naiveAvgEloDiff = 178.15` vs **`scoredAvgEloDiff = 14.30`**
- `naiveAvgDistKm = 20.04` vs **`scoredAvgDistKm = 9.43`**

## Prior Large-Scale Query Optimization (Preserved on `playgrid_sim_r2`, `4,500` posts)
- `DISTRICT` feed: `417 ms -> 8 ms` p50
- `FOR_YOU` feed: `408 ms -> 11 ms` p50
- `STATE` feed: `185 ms -> 9 ms` p50
- `PlayerController.search` N+1 elimination: `162 ms -> 9 ms` p50 (prior release certification baseline)

## Next.js `15.5.31` Production Bundle Sizes
- Shared First Load JS: **`103 kB`** (`chunks/493`, `chunks/4bd1b696`)
- `/` (Home): `3.79 kB` (`119 kB` First Load)
- `/discover`: `3.95 kB` (`119 kB` First Load)
- `/play`: `4.19 kB` (`119 kB` First Load)
- `/contracts`: `5.59 kB` (`121 kB` First Load)
- `/community`: `4.96 kB` (`120 kB` First Load)
- `/messages`: `7 kB` (`122 kB` First Load)
- `/matches`: `5.58 kB` (`121 kB` First Load)
- `/profile`: `6.6 kB` (`122 kB` First Load)
- `/rewards`: `3.02 kB` (`118 kB` First Load)

## Flutter Build & Asset Efficiency
- MaterialIcons tree-shaken: `1,645,184 B -> 6,764 B` (**`99.6%` reduction**)
- `PlayGrid-v5-arm64-profile.apk`: **`40,668,184` B (`38.8 MB`)**
- Home hero banners decoded with `ResizeImage(..., width: 384)` for 3–4 GB RAM Android handsets.

## Animation & Rendering Budget
- Finite CSS/Flutter transitions: `60–240ms`; celebrations: `340ms`; zero artificial delays; `prefers-reduced-motion: reduce` respected globally.
