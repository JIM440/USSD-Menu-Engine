# Setup and verification

Requirements: JDK 21 or newer, Node.js 22, Docker Desktop, PowerShell on Windows. k6 is required for performance runs. Maven is supplied by the backend wrapper.

## Services

From the project root, set `USSD_DB_PASSWORD` to the existing development database password, or choose a password when creating a fresh volume. Run:

```powershell
docker compose -f infra/docker/compose.yaml up -d --wait
docker compose -f infra/docker/compose.yaml exec redis redis-cli ping
docker compose -f infra/docker/compose.yaml exec postgres pg_isready -U ussd_admin -d ussd
```

PostgreSQL listens on localhost:5434 and Redis on localhost:6379. The PostgreSQL named volume persists balances and purchases. Do not delete it to resolve a password mismatch: PostgreSQL initialization environment variables do not rotate an existing volume's credentials.

Set JAVA_HOME to the installed JDK 21 directory. Start the backend from `backend` with `./mvnw.cmd spring-boot:run`. Flyway applies V1–V3 automatically and Hibernate validates the account mapping. The database URL defaults to `jdbc:postgresql://localhost:5434/ussd`, user `ussd_admin`; override with `USSD_DB_URL` and `USSD_DB_USER`. HTTP defaults to port 8080; health is GET /actuator/health.

From `simulator`, run `npm ci` and `npm run dev`. Open http://localhost:3000. Set `USSD_BACKEND_URL` in simulator/.env.local only if changing the backend origin. All browser API calls remain same-origin, so no permissive CORS configuration is needed.

## Windows Java socket workaround

Java launched from the desktop app on this machine needed a nonredirected Unix-domain socket temporary directory. If Tomcat fails with `Unable to establish loopback connection` / `UnixDomainSockets.connect0`, use:

```powershell
$javaTemp=Join-Path $env:USERPROFILE '.codex/java-tmp'
New-Item -ItemType Directory -Path $javaTemp -Force | Out-Null
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir="'+$javaTemp+'"'
```

The verification script applies this setting on Windows. IPv4 preference alone did not resolve this failure. This property controls socket paths independently of java.io.tmpdir; see [OpenJDK networking properties](https://cr.openjdk.org/~hannesw/release-selector/api.00/jdk21/java.base/java/net/doc-files/net-properties.html).

## Isolated backend tests

Create database `ussd_test` once in the same PostgreSQL container. Run `scripts/verify-backend.ps1` with JAVA_HOME and USSD_DB_PASSWORD set. Tests refuse database resets unless the database name ends in `_test`. `USSD_TEST_DB_URL` can select another dedicated database ending in `_test`. Test Redis uses logical database 15, separate from normal application database 0.

The suite covers purchase deduction and persistence, insufficient funds, cancellation, duplicate confirmation, concurrent sessions and duplicate requests, rollback after deduction, retry after Redis failure, input ordering, identity binding, expiry, retained outcomes, account/purchase endpoints and error responses. Failure injection exercises dependency exception handling; it does not stop the shared Docker services.

## Live integration and load checks

Run a separate backend instance using `USSD_DB_URL=jdbc:postgresql://localhost:5434/ussd_test`, `SPRING_DATA_REDIS_DATABASE=15`, and `SERVER_PORT=18080`. Use a freshly built jar or spring-boot:run. Set `USSD_BACKEND_URL=http://localhost:18080` in the frontend process. Build the frontend, then run:

```powershell
cd simulator
npx playwright install chromium
$env:RUN_LIVE_TESTS='1'
npm test
```

Alternatively select installed Chrome with PLAYWRIGHT_CHANNEL=chrome. The live test spends 100 simulated XAF and saves a screenshot. Ordinary browser tests mock API responses and can run without the backend.

If a development server already occupies port 3000, set `PORT=13000` and `UI_BASE_URL=http://localhost:13000` in the test process. This starts the production frontend on a separate port. Set `USSD_BACKEND_URL=http://localhost:18080` in the same process for isolated live verification.

Actual restart recovery can be checked from the project root with `python tests/e2e/restart_recovery.py prepare`, then restarting the isolated backend, then `python tests/e2e/restart_recovery.py check`. Prepare spends 100 simulated XAF from the Marie Fomum fixture. Wait for backend readiness before check. Its evidence JSON records whether the response, balance and purchase count survived restart unchanged.

From the project root:

```powershell
k6 run -e BASE_URL=http://localhost:18080 -e VUS=5 -e DURATION=30s --summary-export docs/results/performance/balance-summary.json tests/load/ussd.js
k6 run -e BASE_URL=http://localhost:18080 -e WORKLOAD=purchase -e VUS=5 -e DURATION=30s --summary-export docs/results/performance/purchase-summary.json tests/load/ussd.js
```

Balance mode performs two requests per iteration and preserves balance. Purchase mode performs six requests, including a duplicate confirmation; it persists outcomes and may exhaust simulated funds. Only run the purchase workload against an isolated database. Thresholds: p95 below 1 second, HTTP failure rate below 1%, functional failure rate below 1%. These are local smoke thresholds, not production capacity guarantees.

CI defines PostgreSQL/Redis-backed Java tests and a separate frontend build/browser job. CI has been added; a hosted CI run is not implied by local verification.

Live mobile-network access remains separate: obtain an operator/aggregator shortcode, deploy a reachable callback adapter, and add real authentication, access controls and network protections before exposing demo account endpoints publicly.
