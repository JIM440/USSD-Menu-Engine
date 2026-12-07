# Implemented scope

- Browser phone dialler, server-rendered CON/END menus, in-phone loading and errors, stable retries, explicit cancellation and fresh IDs for new interactions.
- Demo caller panel with selected user, phone number, current PostgreSQL balance and latest persistent purchase outcome. Selection is locked during active interactions and is explicitly distinguished from authentication.
- Main, recipient choice, other-number entry, amount, confirmation, help, balance, cancellation and final receipt screens. Backend configuration files define menu content; Java handles validation and simulated purchases.
- Invalid input repeats the current screen, 00 clears pending purchases, expiry ends the session, and duplicate confirmation never repeats a deduction.
- Persistent account balances, purchase references, insufficient-funds outcomes, atomic rollback, cross-instance session serialization and concurrent-account protection.
- Reproducible backend/browser tests, live proxy integration, restart recovery evidence, k6 smoke measurements and setup/API/architecture/database documentation.

This is a local simulator. No real payments, airtime delivery or authentication are implemented. *123# is illustrative. Live access requires operator/aggregator provisioning and a reachable callback adapter. Production authentication, authorization, rate limiting, operational monitoring and longer soak testing are outside the verified demo scope.
