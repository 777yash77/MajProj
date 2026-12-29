# Matchmaking Comparative Benchmark (Measured Output)

Executed via `com.playgrid.matchmaking.MatchmakingBenchmarkTest` against `com.playgrid.matchmaking.domain.MatchmakingEngine` using a fixed deterministic seed (`20261229L`).

## Experiment Setup
- Synthetic pool: `40` active adult 5v5 football teams distributed across Coimbatore/Pollachi coordinates (`lat` in `[10.65, 11.10]`, `lon` in `[76.92, 77.10]`).
- Team Elo ratings: uniform synthetic sample in `[950, 1500)`.
- Recent-opponent flag: `25%` probability.
- Radius ceiling: `60.0 km`, identical overlapping time window (`2026-12-30T13:00Z`–`14:00Z`).
- Baseline (**Naive FIFO**): picks the first feasible opponent in pool order.
- PlayGrid (**Scored 50/20/20/10**): ranks eligible candidates by `0.50*ratingSimilarity + 0.20*distanceScore + 0.20*timeCompatibility + 0.10*newOpponentScore`.

## Actual Measured Results

| Strategy | Teams | Matched | Avg Elo Differential | Avg Haversine Distance (km) |
|---|---:|---:|---:|---:|
| Naive FIFO Feasible Matching | 40 | 40 | **178.15** | **20.04 km** |
| PlayGrid Scored Matching (50/20/20/10) | 40 | 40 | **14.30** | **9.43 km** |

Raw test stdout:
```text
BENCHMARK_RESULT seed=20261229 teams=40 matched=40 naiveAvgEloDiff=178.15 scoredAvgEloDiff=14.30 naiveAvgDistKm=20.04 scoredAvgDistKm=9.43
```

## Observed Improvement & Limitations
- Average Elo gap dropped from `178.15` to `14.30` (`-92.0%`) while average travel distance dropped from `20.04 km` to `9.43 km` (`-52.9%`).
- **Limitations:** Synthetic uniform distribution with simultaneous availability and no venue congestion; does not capture real-world peak-hour scarcity, player cancellations, or travel-time traffic curves (great-circle Haversine distance is used rather than road routing).
- **Reproduce:** `cd backend; mvn test "-Dtest=MatchmakingBenchmarkTest"`
