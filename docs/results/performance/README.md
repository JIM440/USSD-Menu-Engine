# Local k6 results — 10 November 2026

| Workload | HTTP requests | Requests/second | p95 HTTP latency | HTTP failures | Functional failures |
| --- | ---: | ---: | ---: | ---: | ---: |
| Start + balance | 1,116 | 37.03 | 124.11 ms | 0% | 0% |
| Purchase + confirmation retry | 3,282 | 107.52 | 60.57 ms | 0% | 0% |

Both runs used 5 virtual users for 30 seconds with 100 ms sleep per iteration. Balance mode makes two requests per iteration (558 sessions). Purchase mode makes six requests per iteration (547 sessions): start, recipient selection, myself, amount, confirmation and exact confirmation retry. All configured local smoke thresholds passed: p95 < 1,000 ms, HTTP failure rate < 1%, functional failure rate < 1%.

## Conditions and evidence

- Windows host: Intel Core i7-8650U, 8 logical processors, 15.9 GiB RAM.
- k6 2.3.0, JDK 21.0.13, Spring Boot 4.1.2; PostgreSQL 17 and Redis 7.4 in Docker Desktop.
- Direct HTTP calls to isolated backend localhost:18080, PostgreSQL database ussd_test, Redis database 15. Next.js proxy latency is not included.
- Synthetic caller +237671000001. Balance workload started at 10,000 XAF. Purchase workload started at 1,000,000 XAF to avoid exhausting funds.
- The first run included JVM/cache warm-up. The host also ran development tools; browser checks ran during part of the purchase workload. These are observed local smoke results, not an isolated hardware capacity benchmark.
- Balance maximum latency was 6,786.93 ms despite a 124.11 ms p95; purchase maximum was 741.47 ms. The long first-run outlier warrants a longer warmed-up soak before any production latency claim.

After purchase load, SQL showed exactly 547 persisted load outcomes, all SUCCEEDED, with 54,700 XAF deducted and a final balance of 945,300 XAF. The 547 duplicate confirmation calls returned identical responses and created no additional purchases or deductions.

Raw metrics: [balance summary](balance-summary.json), [purchase summary](purchase-summary.json). Console evidence: [balance](balance-console.txt), [purchase](purchase-console.txt). Reproducible workload: tests/load/ussd.js. Run commands and thresholds are documented in docs/design/deployment/README.md.

Insufficient-funds concurrency, rollback and dependency failures are covered by integration tests, not by these throughput measurements. No long-duration soak, public-network test or live operator test was performed.
