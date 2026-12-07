# Architecture and database design

See the [diagram catalogue](diagrams.md) for the four illustrated architecture and lifecycle figures embedded in the MTN showcase, with editable SVG sources and PNG exports.

```mermaid
flowchart LR
 Browser[Phone and demo account panel] --> Proxy[Next.js same-origin proxy]
 Proxy --> API[Spring Boot controllers]
 API --> Coordinator[Session transaction coordinator]
 Coordinator --> Engine[Menu engine and Java validation]
 Engine --> Menus[Backend menu text files]
 Engine --> Purchases[Simulated purchase processing]
 Coordinator --> PG[(PostgreSQL durable state)]
 Purchases --> PG
 Coordinator --> Redis[(Redis session mirror)]
```

The original implementation stored sessions only in Redis. Reliable recovery requires an atomic boundary around money and its outcome. PostgreSQL now stores a durable session checkpoint in the same transaction as account deduction and purchase insertion. Redis mirrors current step, recipient, amount, history and response after commit. It is not the correctness authority. This deliberately avoids assuming that a PostgreSQL transaction also commits Redis writes atomically.

Each interaction acquires a PostgreSQL transaction advisory lock derived from its session ID. All backend instances follow this lock, so identical requests, different inputs, initial session creation and explicit cancellation are serialized. Account rows are locked with SELECT FOR UPDATE when purchasing, protecting concurrent sessions spending the same balance. Multiple independent sessions per caller are allowed; each has isolated navigation state and shares the locked account balance.

Deduction, unique purchase record, reference, response text and completed checkpoint commit together. A thrown exception rolls all of them back. A lost HTTP response is recovered by resending the same session ID and cumulative history. Redis failure after commit is logged and processing continues from the durable record. The cache mirror is updated under the same session lock to prevent older snapshots overwriting newer ones.

## Tables

```mermaid
erDiagram
 accounts ||--o{ airtime_purchases : funds
 accounts {
  UUID id PK
  string full_name
  string phone_number UK
  bigint balance_xaf
  boolean active
  timestamp created_at
 }
 airtime_purchases {
  UUID id PK
  UUID account_id FK
  string idempotency_key UK
  string recipient_phone
  bigint amount_xaf
  string status
  bigint balance_after_xaf
  text response_text
  timestamp created_at
 }
 ussd_sessions {
  string session_id PK
  text state_data
  timestamp expires_at
  timestamp retain_until
 }
```

V1 creates accounts/purchases and database constraints; V2 seeds three synthetic callers; V3 adds durable checkpoints. Existing migrations are preserved. Balances cannot become negative; amounts are 100–50,000 XAF; account and recipient phones use +2376 followed by eight digits. Purchase key is `ussd:` plus the session ID, unique for the entire purchase record lifetime.

The session text format is Java Properties, encoded by RedisSessionStore for both durable checkpoints and cache. Active expiry defaults to 120 seconds; exact retries do not extend it. Completed outcomes and expired-session tombstones are retained for 24 hours by default. Hourly cleanup removes checkpoints past retention, but purchase records remain. After finite retention, old nonpurchase session IDs can be reused, so clients must always generate fresh IDs.

Completed purchase references and outcomes remain queryable in PostgreSQL. Latest account history is limited to 20 rows; this local demo has no pagination, external payment settlement, refunds or real airtime delivery.

References: [PostgreSQL transaction advisory locks](https://www.postgresql.org/docs/17/explicit-locking.html#ADVISORY-LOCKS) and [Spring Data Redis transaction participation](https://docs.spring.io/spring-data/data-redis/reference/redis/transactions.html).
