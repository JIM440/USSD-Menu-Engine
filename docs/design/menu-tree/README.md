# Menu tree

![Customer menu map](../../diagrams/exports/menu-map.png)

[Editable SVG](../../diagrams/source/menu-map.svg)

```mermaid
flowchart TD
  Start --> Main
  Main -->|1| Recipient
  Main -->|2| Balance[Simulated balance — END]
  Main -->|3| Help
  Main -->|0| Exit[Goodbye — END]
  Help -->|00| Main
  Help -->|0| Exit
  Recipient -->|1: myself| Amount
  Recipient -->|2: another number| Number
  Number -->|valid| Amount
  Amount -->|valid| Confirmation
  Confirmation -->|1| Purchase
  Confirmation -->|2| Cancelled[Purchase cancelled — END]
  Purchase --> Success[Receipt and remaining balance — END]
  Purchase --> Failure[Insufficient funds — END]
```

Invalid input explains the issue and repeats the current screen. `00` works on every active screen, returns to Main and clears the pending purchase. Invalid numbers and amounts remain on their entry screens. The demo accepts nine digits starting with 6, optionally prefixed with +237, and integer amounts from 100 to 50,000 XAF.

Session expiry is controlled by the backend (120 seconds of inactivity by default). Expiry returns END and requires a new session. Cancel requests POST /api/ussd/cancel and closes the dialogue after acknowledgment; cancellation failures stay inside the phone for retry. Abandoned sessions rely on backend expiry. Repeated confirmation returns the existing outcome without another deduction. Connection errors never imply a successful purchase.

## Simulated access and live shortcodes

`*123#` is illustrative input in a browser. No shortcode is provisioned, no mobile network is contacted and no real airtime or money is transferred. Live access needs operator or aggregator provisioning and a separate gateway integration. Spring Boot owns menu configuration, navigation, validation and simulated purchases. PostgreSQL stores durable session checkpoints and outcomes; Redis mirrors session state after commit.
