# Frontend and backend contract

Default Spring Boot origin: `http://localhost:8080`. Next.js uses same-origin proxies, avoiding browser CORS requirements. Server-only `USSD_BACKEND_URL` overrides the backend origin. Do not point the proxy at the frontend itself.

## USSD interaction

`POST /api/ussd`, request `application/x-www-form-urlencoded`, response `text/plain; charset=UTF-8`.

| Field | Meaning |
| --- | --- |
| sessionId | Client-generated UUID, retained through all steps and retries; max 128 characters |
| phoneNumber | Exact selected account phone number, such as +237671000001; max 20 |
| serviceCode | Illustrative *123#; max 32 |
| text | Empty initially, then cumulative inputs separated by *; max 512 |

Example history: empty, `1`, `1*2`, `1*2*671000009`, `1*2*671000009*1000`, `1*2*671000009*1000*1`. Invalid options still become part of history. `00` clears pending purchase data, but cumulative history continues. URL-encode plus signs and shortcode characters; use URLSearchParams or form encoding rather than string concatenation.

Response example:

```text
CON Telecom Services
1. Buy airtime
2. Check balance
3. Help
0. Exit
```

CON expects input. END finishes the session. The first content line is the phone dialogue title; remaining text is displayed unchanged. The frontend never decides the next menu.

Exact retry of the latest input replays its stored response. Out-of-order, stale or multi-step submissions are rejected without mutating state. An ended session replays its terminal result. Caller or service changes within a session are rejected. A session ID with a persisted purchase cannot be reused to charge again, even after its session checkpoint is removed.

## Explicit cancellation (extension)

`POST /api/ussd/cancel`, form fields: `sessionId`, `phoneNumber`, `serviceCode`. Response: plain-text END result. Repeated cancellation is safe. If confirmation already committed, cancellation returns the existing outcome; it cannot reverse a purchase. Cancel and confirmation share the same session transaction lock. Closing an initial connection error also attempts cancellation using the existing ID.

This endpoint extends the original four-field interaction contract; `/api/ussd` itself retains that contract unchanged.

## Account and purchase reads

All return JSON with `Cache-Control: no-store`:

| Endpoint | Response |
| --- | --- |
| GET /api/demo/accounts | Active accounts ordered by fullName |
| GET /api/demo/accounts/{uuid} | id, fullName, phoneNumber, balanceXaf, currency |
| GET /api/demo/accounts/{uuid}/purchases | Latest 20 purchase outcomes, newest first |

A purchase includes reference (UUID), accountId, recipientPhone, amountXaf, status (SUCCEEDED or INSUFFICIENT_FUNDS), balanceAfterXaf, responseText and createdAt. Insufficient-funds outcomes are persisted without deduction. Cancellation creates a session outcome, not a purchase record. An account without purchases returns an empty list.

These are demo caller controls, not authentication or authorization. The phone locks caller selection until the active interaction is finished or cancellation succeeds. New interactions use new IDs. A failed request retains ID, history and input; retry sends the same request. Balances refresh after outcomes and caller changes.

## Errors and dependency failure

Validation errors use HTTP 400, unsupported media 415, unknown records 404, unavailable database/transaction resources 503, and unexpected errors 500. USSD errors are plain-text END messages; account errors are JSON `{code,message}`. No internal exception details are returned. Frontend non-2xx responses show an in-phone error and preserve retry state; they do not report purchase success.

Redis is a recoverable mirror of the durable PostgreSQL session checkpoint. A Redis write failure after database commit does not roll back or repeat a charge; a retry recovers the stored PostgreSQL outcome. PostgreSQL loss rejects processing. A purchase transaction, session checkpoint and response commit together, preventing the usual commit-versus-Redis-update gap.

Live dialler access requires operator or aggregator shortcode provisioning and an externally reachable callback adapter. This browser simulator is not connected to a mobile network.
