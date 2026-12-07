# USSD Menu Machine codebase guide

Tools architecture and developer reference

10 November 2026

## 1 System overview

This guide explains the implemented system for a developer who needs to run it, understand its code, trace a request, or make a change. The system is a browser-based USSD simulator backed by persistent accounts and simulated airtime purchases. It does not provision a live shortcode or transfer real airtime or money.

The browser displays menus supplied by Spring Boot. It sends the selected caller, service code, session ID and input history through a Next.js proxy. The backend decides navigation, validates input and performs simulated purchases. PostgreSQL stores balances, purchase receipts and durable session checkpoints. Redis holds a recoverable session mirror.

### Main responsibilities

| Part | Responsibility | Source location |
| --- | --- | --- |
| Phone and account panel | Dialler, menus, caller selection, loading, errors and balance display | simulator/src/components |
| Same origin proxy | Forward browser requests to Spring Boot without browser CORS setup | simulator/src/app/api |
| Menu engine | Navigation, validation, confirmation and terminal responses | backend service and menu packages |
| Durable data | Accounts, purchase outcomes and recoverable session state | PostgreSQL and database migrations |
| Session mirror | Copy the latest session state after database commit | RedisSessionStore.java |

### Trace one interaction

1. Simulator.tsx loads active accounts and the selected account's purchase history.
2. Phone.tsx creates a session UUID when the user presses Call.
3. lib/api/ussd.ts sends a form-encoded request to the Next.js route.
4. The route forwards it to Spring Boot at localhost:8080.
5. SessionCoordinator locks the session and runs the menu engine inside a transaction.
6. The backend commits state, mirrors it to Redis and returns CON or END text.
7. The phone renders the text. Terminal outcomes trigger account and purchase-history refresh.

PostgreSQL is the correctness authority for sessions and purchases. Request handling currently reads durable checkpoints, not Redis. Redis is a mirror, so a cache write failure cannot turn a committed purchase into a second deduction on retry.

The guide covers direct tools and important underlying libraries. It is not an inventory of every transitive dependency downloaded by npm or Maven; package-lock.json and the Maven dependency graph provide that exhaustive machine-level inventory.

<!-- pagebreak -->

## 2 Tools used by the application

Versions below come from project manifests or the local verification environment. They describe this project, not a recommendation to use the latest release.

| Tool or technology | Version or configuration | How the code uses it |
| --- | --- | --- |
| Java | Source target 21 | Records, enums, services, controllers and transaction logic. Local verification used JDK 21.0.13. |
| Spring Boot | 4.1.2 | Application startup, dependency injection and automatic configuration. |
| Spring Web MVC and Tomcat | Managed by Spring Boot | Serve HTTP controllers, bind form fields and return plain text or JSON. |
| Spring Boot Actuator | Spring managed | Expose application health and dependency health checks through /actuator/health. |
| Jakarta Bean Validation | Spring managed | Check required fields and maximum input lengths at the controller boundary. |
| Spring Data JPA and Hibernate | Spring managed | Map Account to accounts and implement account repository reads. |
| Spring JDBC and transactions | Spring managed | JdbcTemplate executes explicit purchase/session SQL; TransactionTemplate controls the atomic request boundary. |
| PostgreSQL | Docker image postgres:17-alpine | Persist balances, receipts and checkpoints; enforce constraints, advisory locks and account row locks. |
| PostgreSQL JDBC and HikariCP | Spring managed | Connect Java to PostgreSQL and manage pooled connections and timeouts. |
| Redis and Spring Data Redis | redis:7.4-alpine | StringRedisTemplate writes serialized session mirrors with expiry. |
| Flyway | Spring managed with PostgreSQL support | Apply ordered SQL migrations and preserve schema history. |
| Next.js | 16.0.10 | App Router pages, layout, favicon convention, development/build server and HTTP proxy routes. |
| React and React DOM | 19.2.3 | Render the interface and manage state, refs, effects and refresh callbacks. |
| TypeScript and CSS | TypeScript 5 range | Type request/component data; globals.css draws and styles the phone and account panel. |

Browser Fetch, URLSearchParams, AbortSignal and crypto.randomUUID provide HTTP requests, form encoding, timeouts and session identifiers. These are platform APIs, not additional UI libraries. The keypad, phone frame and call icon use CSS and inline SVG. The favicon is the supplied PNG, stored as src/app/icon.png.

Main, recipient, amount, confirmation and help prompts come from backend text files. Java supplies validation messages and dynamic results. SLF4J records backend errors and Redis mirror failures in server logs.

<!-- pagebreak -->

## 3 Build testing and development tools

| Tool | How it was used | Where to find it |
| --- | --- | --- |
| Node.js and npm | Install locked frontend dependencies, type-check, build Next.js and run Playwright. Local Node was 22.22.2 and npm 11.16.0. | simulator/package.json and package-lock.json |
| Maven Wrapper | Compile Java, run tests, resolve dependencies and package the executable Spring Boot jar. Wrapper selects Maven 3.10.0. | backend/mvnw and mvnw.cmd |
| Docker Desktop and Compose | Run PostgreSQL and Redis with health checks; persist the development database in a named volume. | infra/docker/compose.yaml |
| JUnit | Organize backend integration tests and assertions. | PurchaseIntegrationTests.java |
| Mockito | Spy on services/stores and inject failures to verify rollback and dependency error handling. | MockitoSpyBean and test stubbing |
| Playwright and Chrome | Test the phone, account panel, retry behaviour, caller locking and live purchase/session flows. | simulator/tests and playwright.config.ts |
| k6 | Measure request throughput, latency and error rates for balance and purchase/retry workloads. Local k6 was 2.3.0. | tests/load/ussd.js |
| PowerShell | Start services, set process environment variables, invoke builds and run verification helpers. | scripts/start-backend.ps1 and verify-backend.ps1 |
| Python | Run the two-phase restart recovery check and produce structured evidence. | tests/e2e/restart_recovery.py |
| curl and PostgreSQL psql | Probe actual HTTP endpoints and independently check purchase counts, deductions and remaining balance. | Local verification commands and recorded results |
| Redis CLI and pg_isready | Verify Redis PONG and PostgreSQL readiness in the containers. | Compose health checks and setup guide |
| GitHub Actions | Configure separate backend and frontend verification jobs with PostgreSQL/Redis services. A hosted CI run was not performed. | .github/workflows/verify.yml |

PowerShell and rg were also used to inspect source files and search for stale placeholders. Structured patches edited code; local HTTP checks distinguished an older running backend from the new build. Official PostgreSQL, Spring, Next.js and OpenJDK documentation informed locking, route and Windows socket decisions. Image viewing checked screenshots; no generated imagery was needed for the phone or supplied favicon.

For this guide, the bundled document runtime and python-docx build an editable Word file from the repository Markdown copy. Microsoft Word renders it for review, and bundled Poppler produces page images. These are documentation tools, not application dependencies. The builder is scripts/documentation/build_codebase_guide.py.

<!-- pagebreak -->

## 4 Repository structure

Paths in this guide are relative to the USSD project root.

```text
1 USSD Menu Engine/
  backend/
    pom.xml
    mvnw.cmd
    src/main/java/com/takem/ussd/
      UssdApplication.java
      account/
      controller/
      menu/
      purchase/
      service/
      session/
    src/main/resources/
      application.yaml
      db/migration/
      menus/
    src/test/java/com/takem/ussd/
    src/test/resources/application-test.yaml
  simulator/
    package.json
    playwright.config.ts
    src/app/
      page.tsx  layout.tsx  globals.css  icon.png
      api/ussd/route.ts
      api/ussd/cancel/route.ts
      api/demo/accounts/[[...path]]/route.ts
    src/components/Simulator.tsx
    src/components/phone/Phone.tsx
    src/lib/api/ussd.ts
    src/types/ussd.ts
    tests/
  infra/docker/compose.yaml
  scripts/
  tests/http/  tests/load/  tests/e2e/
  docs/
  .github/workflows/verify.yml
```

backend contains the Java application, migrations and Java tests. simulator contains the Next.js application and browser tests. infra defines local service containers. scripts provides repeatable PowerShell startup/verification. Top-level tests holds HTTP examples, load scripts and cross-process recovery checks.

docs contains requirements, API/design notes, screenshots, test evidence, performance results and developer guides. Some originally planned directories are reserved and may be empty. Backend target, frontend .next and node_modules are generated output, not the source to edit.

<!-- pagebreak -->

## 5 Frontend code explained

### Page shell and appearance

src/app/layout.tsx defines the HTML shell, metadata and global stylesheet. page.tsx renders the USSD Menu Machine heading, secondary instruction and Simulator component. globals.css creates the phone frame, keypad, status indicators, in-phone dialogue, spinner and account panel. icon.png supplies the favicon through the Next.js App Router convention.

### Account selection and refresh

Simulator.tsx loads active accounts, selects the first returned caller initially, and fetches that caller's details and latest 20 purchase outcomes. It owns selected account, account data, latest purchase, loading/error state and the active-interaction flag. The caller selector is disabled during active requests, menus and unresolved retries. After END or successful cancellation, an outcome callback refreshes account data.

Changing caller clears displayed details before loading the new account. The Phone key is the selected account ID, so switching an idle caller resets phone-local state instead of accidentally reusing a previous caller's session.

### Phone state and actions

| State or ref | Purpose |
| --- | --- |
| code and input | Editable shortcode and current response value. |
| session | Last accepted server response displayed in the dialogue. |
| busy and error | In-phone loading or connection error display. |
| connection ref | Stable session UUID, caller, code and accepted cumulative history. |
| lock ref | Prevent duplicate local submissions while a request is in flight. |
| lastAction ref | Retry the same start, response or cancellation action. |
| focus refs | Focus menu input, keep modal keyboard navigation and restore Call focus after closing. |

act builds a request from the last accepted history. A successful response advances history and clears input; a failure preserves them. CON leaves the interaction active. END unlocks caller selection and refreshes account data. close requests backend cancellation for an unfinished interaction; closing an END result simply dismisses it.

### HTTP adapter and server routes

lib/api/ussd.ts encodes form bodies, applies a 15-second browser timeout, validates CON/END text and converts failures into user-facing errors. types/ussd.ts defines UssdRequest and UssdResponse. The response type includes the locally retained session ID; the backend response itself is plain text, not JSON.

The Next.js route files forward interaction, cancellation and account reads to the server-only USSD_BACKEND_URL. They apply a 12-second upstream timeout and avoid cached account reads. The browser never talks directly to PostgreSQL or Redis and never decides the next menu.

<!-- pagebreak -->

## 6 Backend packages and responsibilities

### Startup and controllers

UssdApplication.java starts Spring Boot and enables scheduled cleanup. UssdController.java accepts form fields and delegates interaction/cancellation to SessionCoordinator. ApiErrors.java translates validation, missing records, unsupported media, database/transaction failures and unexpected exceptions into consistent HTTP responses. USSD errors use plain text; account errors use JSON.

### Account package

Account.java is the JPA entity for the accounts table. AccountRepository.java provides active-account queries through Spring Data JPA. AccountService.java exposes read-only account operations and maps entities into AccountResponse records. AccountController.java serves active account lists and single-account details with no-store caching.

The account layer uses JPA for reads. Purchase writes and session checkpoints use explicit JDBC SQL. Do not assume that airtime_purchases is represented by a JPA entity; the current implementation maps those rows through PurchaseService's RowMapper instead.

### Menu engine and catalog

UssdService.java owns the state machine. It checks service code, initial caller eligibility and identity binding; validates cumulative input ordering; replays responses; handles 00, invalid values and menu choices; and calls PurchaseService at confirmation.

MenuCatalog.java loads UTF-8 resources at application startup. main.txt and airtime.txt define initial/recipient menus; number.txt and amount.txt define prompts; confirmation.txt is formatted with recipient and amount; help.txt defines help/navigation text. Changing these files does not require frontend changes, but the backend must restart or rebuild to load them. Adding a new option that changes behaviour also requires Java state/transition logic.

### Session coordination and storage

SessionCoordinator.java wraps each request in a transaction and obtains a PostgreSQL advisory lock derived from the session ID. This serializes the same session across backend instances. It delegates to UssdService, commits, then updates the Redis mirror in a separate best-effort transaction under the same session lock.

UssdSession.java is the immutable session record; MenuState.java lists the navigation states. DurableSessionStore.java reads/writes PostgreSQL checkpoints, evaluates inactivity expiry and schedules hourly retention cleanup. RedisSessionStore.java serializes the same record using Java Properties and writes it with an appropriate TTL. This format is not JSON.

### Purchase package

PurchaseService.java locks the caller's account, checks balance, inserts a persistent outcome and generates a UUID receipt reference. PurchaseResponse.java is the read DTO. PurchaseController.java exposes the latest 20 outcomes for an active account. Cancellation is a session outcome and does not insert a purchase row.

<!-- pagebreak -->

## 7 Purchase processing and database design

### Atomic purchase sequence

1. SessionCoordinator begins the transaction and locks the session ID.
2. UssdService validates the next input and reaches confirmation.
3. PurchaseService looks up the unique key formed as ussd: followed by the session ID.
4. It locks the active caller's account with SELECT FOR UPDATE.
5. It compares balance and amount. Success deducts once; insufficient funds leaves balance unchanged.
6. It inserts an outcome with reference, recipient, amount, status, balance after and exact response text.
7. UssdService saves the completed session checkpoint in that same transaction.
8. The database commits before the Redis mirror is attempted.

PurchaseService requires an existing transaction through Propagation.MANDATORY. Calling it outside the coordinator's transaction is an error. The account row lock protects different sessions spending the same account; the session lock protects ordering and confirmation/cancellation races. A unique database key provides an additional duplicate-insert safeguard.

### Persisted tables

| Table | Main fields | Why it exists |
| --- | --- | --- |
| accounts | id, full_name, phone_number, balance_xaf, active, created_at | Store synthetic callers and their persistent simulated balances. |
| airtime_purchases | id, account_id, idempotency_key, recipient_phone, amount_xaf, status, balance_after_xaf, response_text, created_at | Keep one durable purchase outcome and receipt for each purchase session. |
| ussd_sessions | session_id, state_data, expires_at, retain_until | Commit recoverable navigation and terminal response checkpoints with the purchase. |

V1 creates accounts/purchases and constraints. V2 seeds three callers: Samuel Agbor, Joy Etoa and Marie Fomum, each initially holding 10,000 XAF. V3 adds durable checkpoints. Existing balances may differ after tests or purchases; reusing the database volume does not reseed/reset them.

Constraints prevent negative balances, limit purchase amounts to 100 through 50,000 XAF, restrict statuses to SUCCEEDED or INSUFFICIENT_FUNDS, and enforce phone formats and unique idempotency keys. All money values are integer XAF, so no floating-point currency arithmetic is needed.

If an exception occurs before commit, deduction, purchase row and checkpoint roll back together. If an HTTP response is lost, a retry reads the committed response. If Redis fails after commit, the durable checkpoint remains available. A completed purchase ID cannot charge again even after its session checkpoint is cleaned up, because the purchase record retains its unique key.

<!-- pagebreak -->

## 8 API contract and request examples

Default browser origin is localhost:3000; default backend origin is localhost:8080. The frontend uses same-origin API routes, and Next.js forwards requests server-side. This is why browser CORS configuration is unnecessary for the current setup.

| Endpoint | Request | Response |
| --- | --- | --- |
| POST /api/ussd | Form fields sessionId, phoneNumber, serviceCode, text | Plain text beginning CON or END |
| POST /api/ussd/cancel | Form fields sessionId, phoneNumber, serviceCode | Plain-text terminal result |
| GET /api/demo/accounts | No body | JSON active account array |
| GET /api/demo/accounts/{id} | Account UUID in path | JSON account details |
| GET /api/demo/accounts/{id}/purchases | Account UUID in path | JSON latest 20 purchase outcomes |
| GET /actuator/health | Backend health probe | JSON health status |

### Cumulative history

Initial text is empty. Buying airtime for myself uses the following successive values. Each step includes the same caller, code and session ID.

```text
text=
text=1
text=1*1
text=1*1*100
text=1*1*100*1
```

The first 1 selects Buy airtime, the second chooses myself, 100 is the amount and the last 1 confirms. A failed response is retried with identical history. A new user interaction generates a new UUID. The backend accepts exactly one newly appended value, not a jump across several screens.

Use form encoding to preserve + and # correctly. For example, phoneNumber=+237671000001 is encoded with %2B, and *123# is encoded with %23 for the hash. URLSearchParams handles this in the frontend.

### Response and error handling

CON indicates another input is expected. END finishes the session, including balance results, purchases, insufficient funds, cancellation and exit. The first content line becomes the dialogue title and the remaining lines retain their line breaks.

Business validation normally returns a 200 CON menu with an explanation. Invalid request fields use HTTP 400; unknown records use 404; unsupported media uses 415; unavailable database/transaction resources use 503. Non-2xx and malformed replies show an in-phone connection error without advancing accepted history or claiming success.

The original interaction contract remains four fields. Explicit cancellation is a separate endpoint extension, not an invented extra action field on /api/ussd. Demo account endpoints expose simulator identities; they are not an authentication system.

<!-- pagebreak -->

## 9 Navigation and session lifecycle

| State | Accepted action and next behaviour |
| --- | --- |
| MAIN_MENU | 1 buys airtime, 2 shows balance and ends, 3 opens Help, 0 exits. |
| AIRTIME_RECIPIENT | 1 uses the caller's number; 2 asks for another recipient. |
| ENTER_PHONE_NUMBER | Validate a Cameroon-style number, then ask for an amount. |
| ENTER_AMOUNT | Validate an integer from 100 to 50,000 XAF, then show confirmation. |
| CONFIRM_PURCHASE | 1 processes the purchase; 2 cancels without deduction. Both end the session. |
| HELP | Explain the simulated service; 00 returns Main and 0 exits. |
| COMPLETED | Return the retained terminal outcome; do not process another purchase. |

The session record contains ID, phone number, service code, state, recipient, amount, last accepted text and last response. Input 00 works on active screens, clears pending recipient/amount and returns Main. It does not reset cumulative history and does not end the session. Invalid input explains the issue and repeats the relevant step.

### Identity ordering and retention

A session remains bound to its original caller and service. Changing either is rejected. The frontend locks caller selection while active, but the backend also enforces identity independently. Multiple independent sessions can share a caller; account locking prevents overspending.

Active inactivity expiry defaults to 120 seconds. Exact retries do not extend durable expiry. The UI discovers expiry on the next request rather than running a guaranteed automatic countdown. Expired checkpoints prevent an empty replay from restarting an interaction during the retention window.

Checkpoint retention defaults to 86,400 seconds. Hourly cleanup removes records past retain_until. Purchase records are retained independently, and their unique keys prevent charging an old completed purchase ID again. Because nonpurchase checkpoints have finite retention, callers should always use fresh session IDs for new interactions.

### Ways to end the interaction

Cancel sends the explicit backend cancellation request and closes after acknowledgement. Sending 0 exits Main or Help. Successful purchases, insufficient funds, purchase cancellation and balance checks automatically end. Close on an END result dismisses the already-finished dialogue. An abandoned browser tab relies on expiry; it is not guaranteed to send cancellation.

Cancellation and confirmation share the session lock. If cancellation wins, confirmation cannot deduct. If purchase commits first, cancellation returns the existing outcome and cannot refund it. A cancellation connection error remains inside the phone for retry.

<!-- pagebreak -->

## 10 Configuration running and verification

application.yaml configures PostgreSQL, Redis, JPA validation, Flyway, connection timeouts, health endpoints and session settings. simulator/.env.local sets the backend origin; .env.example documents the setting. Never place database credentials in NEXT_PUBLIC variables or frontend source.

| Setting | Default or role |
| --- | --- |
| USSD_DB_PASSWORD | Required existing PostgreSQL password; no value is included in this guide. |
| USSD_DB_URL | jdbc:postgresql://localhost:5434/ussd |
| USSD_DB_USER | ussd_admin |
| USSD_BACKEND_URL | http://localhost:8080 in the frontend server process |
| USSD_SESSION_TTL_SECONDS | 120 |
| USSD_SESSION_RETENTION_SECONDS | 86400 |
| USSD_TEST_DB_URL | Dedicated test database ending in _test |

### Start the local stack

From the project root, set the existing database password and start Compose. Then run the backend helper with JDK 21. Start the frontend in another terminal.

```powershell
$env:USSD_DB_PASSWORD='your-existing-password'
docker compose -f infra/docker/compose.yaml up -d --wait
./scripts/start-backend.ps1 -JavaHome 'your-jdk-21-folder'

# In another terminal from the project root
cd simulator
npm ci
npm run dev
```

The Windows helper sets jdk.net.unixdomain.tmpdir to a writable nonredirected directory. This addresses the Java socket issue encountered when starting Tomcat from the desktop app. Database passwords on existing volumes must match their stored credentials; changing an initialization variable does not rotate them.

### Verification commands and evidence

Backend: run scripts/verify-backend.ps1 with the password and JAVA_HOME set. The suite uses ussd_test and Redis database 15, and refuses resets outside a database ending in _test. Frontend: npm run typecheck, npm run build and npm test. RUN_LIVE_TESTS=1 enables live browser cases; ordinary cases mock API responses.

Recorded verification includes 12 passing backend tests, three mocked browser cases, two live browser cases, purchase replay after a real backend restart and two passing k6 workloads. Balance load measured 37.03 requests/s and 124.11 ms p95; purchase/retry load measured 107.52 requests/s and 60.57 ms p95. Both used five virtual users for 30 seconds with zero functional or HTTP failures. These are local smoke measurements, not production capacity guarantees.

See docs/results/functional, docs/results/performance and docs/demo/end-to-end.md for evidence, test conditions and a full walkthrough. Live purchase tests spend 100 simulated XAF per successful purchase case.

<!-- pagebreak -->

## 11 How to change and maintain the system

### Choose the correct edit location

Change phone appearance in globals.css and Phone.tsx. Change the account panel in Simulator.tsx. Change ordinary menu wording in resources/menus; change state transitions or new option behaviour in UssdService and MenuState. Change simulated purchase rules in PurchaseService, keeping transaction boundaries in SessionCoordinator.

Schema changes belong in a new versioned Flyway migration. Do not rewrite V1 or V2 in an already-migrated database or use Hibernate schema generation to bypass migration history. Account read fields involve Account, AccountResponse and the account APIs; purchase read fields involve PurchaseResponse and its JDBC RowMapper.

If the API contract changes, update backend controllers, Next.js proxies, lib/api/ussd.ts, types/ussd.ts, browser tests and the API documentation together. Menu wording alone should not require a frontend change.

### Useful diagnosis points

| Symptom | First checks |
| --- | --- |
| Account panel fails to load | Backend health, configured origin and account/purchase endpoints. |
| Purchase history returns 404 | An older Java backend may still be running. Restart with the current build. |
| USSD request shows connection error | HTTP status, proxy/backend timeouts and database availability. Retry keeps the session and input stable. |
| Java cannot establish loopback connection | Use the startup helper's Unix-domain socket temp-directory setting. |
| Balance appears unchanged after confirmation | Read returned status, receipt and PostgreSQL purchase row; check whether the result was insufficient funds or cancellation. |
| Request reports invalid input sequence | Confirm the same session ID and exactly one appended cumulative input. |

HTTP files in tests/http are manual request examples, not proof of executed tests. Some older examples use +237671000000, which is not one of the three seeded callers; replace it with a seeded number and use a fresh session ID before reuse. Automated browser/backend tests are the stronger regression reference.

### Scope and boundaries

No live network shortcode, real airtime delivery, authentication, refunds or external settlement is implemented. Live access requires operator/aggregator provisioning and a reachable callback adapter. Demo caller selection must not be treated as account authorization. Longer soak tests, infrastructure failover exercises and production controls remain deployment work.

### Reading order in the source

Read page.tsx, Simulator.tsx and Phone.tsx first. Follow lib/api/ussd.ts into the Next.js route and UssdController. Then read SessionCoordinator, UssdService, PurchaseService and the session stores. Finish with migrations and PurchaseIntegrationTests. This follows a real request from user action through persistence to the displayed outcome.
