# Session lifecycle

Session IDs are client-generated UUIDs. The frontend keeps the ID, caller, service code, accepted cumulative text and pending input stable during retries. The selected caller is locked while a session is active, cancellation is pending, or a connection failure is unresolved.

The backend binds identity on creation, validates one newly appended input per request, and serializes requests using a PostgreSQL transaction-scoped session lock. Exact latest-input retries return the stored response without extending expiry. A divergent or stale sequence is rejected without changing state. Multiple sessions from one caller are supported; account locking protects their shared balance.

`00` clears pending recipient and amount and returns Main. Initial requests must have empty text. A nonempty history for an unknown session ends with an expiry/not-found result. Unknown or inactive callers cannot start. Expired session IDs remain tombstoned in the durable checkpoint until retention cleanup, preventing an empty retry from silently starting a new interaction during that window.

Default inactivity expiry: 120 seconds. Default checkpoint retention: 86,400 seconds (24 hours). Completed Redis mirrors use the retention TTL. The durable expiry is authoritative even when a duplicate request rewrites a cache mirror. Hourly cleanup removes expired retention records. Purchase records remain; their unique session keys prevent any retained purchase ID from charging again even after checkpoint cleanup.

POST /api/ussd/cancel is idempotent, identity-bound and serialized with confirmation. If cancellation wins, subsequent confirmation returns the cancellation outcome. If purchase commits first, cancellation returns that outcome. Cancellation cannot refund an already committed purchase. Closing the browser without cancellation relies on server expiry.

PostgreSQL atomically commits the purchase and response checkpoint. Redis mirrors state after commit; cache failure is logged and recoverable from the durable checkpoint. PostgreSQL failures return a retryable non-2xx response. See the API contract for error formats and docs/results/functional for verification evidence.
