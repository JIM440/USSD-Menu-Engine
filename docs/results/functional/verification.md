# Verified checklist — 10 November 2026

All eight requested checklist areas are implemented and locally verified within the simulator scope. The initial audit found that purchase confirmation was still a placeholder; it has now been connected to persistent processing.

| # | Area | Local result | Evidence |
| --- | --- | --- | --- |
| 1 | PostgreSQL accounts and simulated purchases | Complete | Deduction, persistent receipt/reference, insufficient funds and cancellation tests pass |
| 2 | Reliable purchase processing | Complete | Duplicate/concurrent confirmation, separate sessions spending one balance, transaction rollback, Redis failure recovery, and actual backend restart replay pass |
| 3 | Session lifecycle | Complete | Identity binding, ordered cumulative input, inactivity expiry, nonextending retries, 00 reset, explicit cancellation, retained outcomes and cancellation/confirmation races pass |
| 4 | Consistent errors | Complete | HTTP validation and not-found responses verified; injected database failure returns predictable 503 without internal details; Redis write failure preserves the committed result |
| 5 | Frontend integration | Complete | Same-origin proxies, account and latest-purchase endpoints, locked caller identity, refreshed balances and explicit cancellation verified |
| 6 | Automated tests | Complete | 12 backend integration tests and 5 browser cases verified; two cases use the live backend |
| 7 | Performance checks | Complete as local smoke testing | Two 30-second k6 workloads pass with raw summaries and conditions recorded |
| 8 | Documentation and handoff | Complete | Setup, API, menu tree, architecture, database, lifecycle, results and limitations documented |

## Backend verification

`mvnw verify` built the executable jar and ran 12 tests: 0 failures, 0 errors, 0 skipped. [Test summary](backend-test-summary.json) preserves the case names and timings. Tests use actual PostgreSQL and Redis, a separate ussd_test database and Redis database 15. Database reset is guarded by the `_test` suffix.

- Successful purchase reduces balance, inserts one record and returns its saved reference/outcome.
- Repeated confirmation returns an identical receipt, without another deduction.
- Eight concurrent duplicate confirmations produce one purchase.
- Two concurrent 6,000 XAF purchases against a 9,000 XAF balance yield one success, one insufficient-funds outcome and a 3,000 XAF balance.
- An exception injected after deduction/insertion rolls back balance, purchase and session advancement; retry succeeds once.
- Redis write exceptions after commit do not invalidate the purchase; retries recover the outcome from PostgreSQL.
- Explicit cancellation is idempotent and serializes against confirmation. Either cancellation wins without deduction, or the existing committed result wins consistently.
- Invalid navigation, number and amount inputs repeat the correct step; 00 clears pending fields; caller mismatch and out-of-order history are rejected.
- Expired sessions cannot be restarted by an empty replay during retention. Completed responses have a 24-hour retention window; exact retries do not extend active expiry.
- Account reads, purchase history, missing-field validation, unknown account 404, cancellation and injected database-error 503 are exercised over HTTP.

Dependency failures are injected at the service/store boundary; the shared Docker services were not stopped. This verifies recovery/error branches, not a full infrastructure failover exercise.

## Frontend verification

Production Next.js build and TypeScript checks pass. Five Playwright cases have been verified using installed Chrome:

1. Caller changes refresh account balance; submitted identity matches the caller and selection locks during the interaction.
2. Form encoding, exactly four interaction fields, cumulative history, stable retry IDs and fresh new-session IDs.
3. Loading and connection errors stay inside the phone; cancellation and focus restoration work. The 320px check has no horizontal page overflow.
4. Live proxy → Spring Boot → PostgreSQL purchase: 100 XAF deduction, final receipt, refreshed balance/latest purchase, and explicit cancellation request.
5. Live Main-menu Exit, balance completion, purchase cancellation without deduction, invalid recipient input and 00 return-home navigation.

Live tests used isolated ports 13000 and 18080. Existing development servers were left running. Screenshot: [live purchase result](../../screenshots/simulator/purchase-result.png).

## Restart recovery

The two-phase script tests/e2e/restart_recovery.py prepared a 100 XAF purchase, the isolated backend process was stopped and restarted from the packaged jar, and the confirmation was retried. The response was byte-for-byte identical, balance stayed unchanged after retry, and the history contained exactly one matching purchase. [Machine-readable evidence](restart-recovery.json) records the verified result.

## Performance

Balance workload: 1,116 requests, 37.03 requests/s, 124.11 ms p95, zero failures. Purchase/retry workload: 3,282 requests, 107.52 requests/s, 60.57 ms p95, zero failures. SQL confirmed 547 purchases and 54,700 XAF deducted, with no extra deductions for repeated confirmations. See [full conditions, tail latency and raw results](../performance/README.md).

## Practical limits

No real airtime, payment processing, authenticated account access, live shortcode or gateway callback is implemented. Operator/aggregator provisioning and a reachable callback adapter are required for live dialler access. CI configuration was added but a hosted CI execution was not performed. Local smoke results do not establish production capacity, long-soak reliability or real infrastructure failover behaviour.

Initial verification used only the separate test database. A subsequent connection check restarted the older development backend on port 8080, applied V3 to the normal database and connected the frontend on port 3000. Purchase history now returns 200 through the proxy. The live purchase check spent 100 simulated XAF from Joy Etoa; no development data was reset. Both live browser cases were verified against the connected development stack. See docs/demo/end-to-end.md for the walkthrough and session-ending controls.
