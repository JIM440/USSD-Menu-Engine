# Test the connected app

Open http://localhost:3000. The frontend calls its same-origin API routes; those forward to Spring Boot at http://localhost:8080, which uses PostgreSQL and Redis. No browser CORS setup is needed. simulator/.env.local explicitly sets the backend origin.

## Start the services again when needed

In PowerShell from the project root:

```powershell
$env:USSD_DB_PASSWORD='your-existing-postgres-password'
docker compose -f infra/docker/compose.yaml up -d --wait
./scripts/start-backend.ps1 -JavaHome 'C:/Program Files/Eclipse Adoptium/jdk-21.0.13.9-hotspot'
```

Leave that terminal running. In another terminal from the project root:

```powershell
cd simulator
npm run dev
```

Use the existing PostgreSQL volume password. The startup helper configures the Windows Java socket directory. If the servers are already running, do not start duplicate copies on the same ports. A backend code change requires restarting the Java process; frontend environment changes may require restarting Next.js.

## Successful purchase

1. Open the page and select a demo caller. Confirm name, phone number and balance appear in the side panel.
2. Leave *123# in the dialler and press the green call button.
3. Enter `1`, then Send: Buy airtime.
4. Enter `1`, then Send: For myself.
5. Enter `100`, then Send: review recipient and amount.
6. Enter `1`, then Send: confirm purchase.
7. Expect an END receipt with a reference. The side-panel balance must fall by exactly 100 XAF and latest purchase must show Successful with the same reference.
8. Press Close. Start another interaction to get a new session ID.

This spends simulated balance in the selected account; it does not purchase real airtime.

## Other paths and how to end sessions

| Test | Actions | Expected result |
| --- | --- | --- |
| Exit | Start, enter 0 at Main, Send | Goodbye; backend session ends. Close dismisses the result |
| Check balance | Start, enter 2, Send | Current PostgreSQL balance; backend session ends |
| Cancel dialogue | Start, navigate to any active menu, press Cancel | Sends POST /api/ussd/cancel, ends the session and closes the dialogue after acknowledgment |
| Cancel purchase | Buy airtime → For myself → 100 → enter 2 at confirmation | Purchase cancelled; session ends; no deduction |
| Return home | From an active submenu, send 00 | Main menu; pending recipient/amount cleared; session remains active |
| Invalid input | Send 9 at Main | Error explanation and the same menu; no deduction |
| Other recipient | Buy airtime → For another number → 671000009 → 100 → Confirm | Receipt for +237671000009; selected caller pays |
| Insufficient funds | With a caller holding under 50,000 XAF, attempt 50,000 and confirm | END insufficient-funds outcome; balance unchanged; failed outcome recorded |
| Expiry | Start, wait over 120 seconds without submitting, then Send an option | END expiry message; Close and start again |
| Change caller | Change caller while idle | Phone number, balance and latest purchase refresh; selection locks during active requests/menus/retries |

Close on an END result only dismisses the dialogue: the server has already ended the session. Closing a failed request attempts explicit cancellation; if cancellation fails, Retry keeps the same session and input. Closing the browser tab does not guarantee a cancellation request, so backend expiry handles abandoned sessions. Cancel cannot undo a purchase that already committed.

## Automated checks

From simulator, the normal `npm test` runs mocked browser checks. To test against the running connected backend:

```powershell
$env:RUN_LIVE_TESTS='1'
$env:PLAYWRIGHT_CHANNEL='chrome'
npx playwright test tests/live.spec.ts
```

Use `npx playwright install chromium` and omit PLAYWRIGHT_CHANNEL if Chrome is not installed. Live tests spend 100 simulated XAF per successful purchase test. For isolated runs, follow docs/design/deployment/README.md and use the separate ussd_test database, backend port 18080 and frontend port 13000.

Backend tests use a dedicated test database and cover concurrency, duplicate protection, rollback, failure recovery and expiry: `./scripts/verify-backend.ps1` from the project root with JAVA_HOME and USSD_DB_PASSWORD set.

Troubleshooting: if the account panel cannot load, check http://localhost:8080/actuator/health and GET /api/demo/accounts. A 404 from an account's /purchases endpoint indicates an older backend process is still running; restart it with the current code. If the account list loads but no accounts exist, verify Flyway migrations and the configured database.
