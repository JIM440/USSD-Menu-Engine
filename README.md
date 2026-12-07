# USSD Menu Machine

Use the [documentation index](docs/README.md) to find the MTN project showcase, developer guide, run-and-test instructions and verification evidence.

Spring Boot + PostgreSQL + Redis backend and Next.js phone simulator. Menus and purchase decisions are server-owned. Caller selection uses synthetic accounts and is not authentication. No real airtime is purchased; *123# is illustrative browser input.

Start with [setup](docs/design/deployment/README.md), [API contract](docs/design/api/contract.md), [architecture and database](docs/design/architecture/README.md), [menu tree](docs/design/menu-tree/README.md), and [verification results](docs/results/functional/verification.md).

For a browser walkthrough and every way to end a session, see [end-to-end testing](docs/demo/end-to-end.md).

For the tool inventory, repository map and explanation of the code, see the [codebase guide](docs/report/codebase-guide.md).

## Quick start (PowerShell)

Prerequisites: JDK 21+, Node.js 22+, Docker Desktop. Use the password of the existing PostgreSQL volume when reusing one; changing the environment does not change an existing database password.

```powershell
$env:JAVA_HOME='C:/Program Files/Eclipse Adoptium/jdk-21.0.13.9-hotspot'
$env:USSD_DB_PASSWORD='your-local-password'
docker compose -f infra/docker/compose.yaml up -d --wait
cd backend
./mvnw.cmd spring-boot:run
```

In a second terminal:

```powershell
cd simulator
npm ci
npm run dev
```

Open http://localhost:3000. The frontend proxies requests to http://localhost:8080. Select a caller, dial *123#, and follow the returned menus. Account details and latest purchases refresh after results and caller changes.

## Verification

Create a separate test database before running backend tests:

```powershell
docker compose -f infra/docker/compose.yaml exec postgres createdb -U ussd_admin ussd_test
./scripts/verify-backend.ps1
```

Tests reset balances and remove purchases/sessions only in a database whose name ends in `_test`. Keep the regular `ussd` database out of test configuration. Tests use Redis logical database 15.

Frontend: `npm run build`, then `npm test` in simulator. Install Playwright Chromium with `npx playwright install chromium`, or select an installed browser with `$env:PLAYWRIGHT_CHANNEL='chrome'`. `RUN_LIVE_TESTS=1` enables the live purchase test and must target an isolated backend database. See the setup guide for Windows Java socket settings and load-test commands.

Demo endpoints expose account records and are intended for local use. Operator/aggregator provisioning, authenticated access and a reachable gateway callback are separate deployment work.
