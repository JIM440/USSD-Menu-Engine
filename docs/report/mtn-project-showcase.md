# USSD menu engine

Project showcase for MTN technical evaluation

10 November 2026

## Project

USSD Menu Machine is a working prototype for evaluating menu-based telecom self-service. It demonstrates simulated airtime purchases for the caller or another recipient, balance enquiries and help through a phone-style browser interface connected to a Spring Boot backend.

## Problem

USSD services can reach basic-phone users without requiring a smartphone application. A useful service must respond promptly, keep each caller on the correct menu, validate recipient and amount, and expire abandoned interactions. Purchase confirmation also needs to remain safe when users retry, requests overlap or a response is lost.

![Browser demonstration showing a simulated purchase receipt and the refreshed account balance](../screenshots/simulator/purchase-result.png)

<!-- pagebreak -->

## Solution

The prototype separates the phone interface from backend-owned menus and transaction processing. The following results and diagrams show the verified behaviour, communication paths and work required for operator access.

### Verified demonstration results

| Local k6 workload | Requests per second | p95 backend latency |
| --- | --- | --- |
| Start and check balance | 37.03 | 124.11 ms |
| Purchase and repeat confirmation | 107.52 | 60.57 ms |

Both workloads used five virtual users for 30 seconds and recorded zero HTTP or functional failures. The purchase workload produced exactly 547 purchase records and 54,700 XAF in deductions; 547 repeated confirmations caused no extra deductions. Verification also covers 12 backend tests, five browser cases and receipt recovery after a backend restart.

These are local smoke measurements on a Windows laptop with Docker-hosted PostgreSQL and Redis, using direct backend requests. They exclude mobile-network and frontend-proxy latency. The first workload included warm-up and recorded a 6.79-second maximum; the purchase maximum was 0.74 seconds. Longer, operator-representative testing is needed before making a production latency or capacity commitment.

<!-- pagebreak -->

### Implemented system architecture

Requests and replies follow the browser, proxy and backend path below. Menu prompts are loaded from backend configuration files.

![Figure 1 Implemented components and their communication paths](../diagrams/exports/implemented-architecture.png)

USSD requests use form fields and CON/END plain-text responses; account and purchase reads use JSON. PostgreSQL is authoritative; Redis holds a post-commit mirror. The browser has no direct database access.

<!-- pagebreak -->

### Purchase and retry sequence

Confirmation commits the deduction, receipt and session checkpoint together.

![Figure 2 Purchase confirmation and durable outcome recovery](../diagrams/exports/purchase-sequence.png)

A retry with the same session and input returns the saved outcome without another deduction. Errors before commit roll back the transaction; a later Redis failure cannot erase the receipt.

<!-- pagebreak -->

### Customer menu map

The menu supports airtime for self or another recipient, balance enquiries and help.

![Figure 3 Customer menu map from start to terminal outcomes](../diagrams/exports/menu-map.png)

On every active screen, invalid input explains the issue and repeats that screen. 00 returns to Main and clears the pending purchase. The phone Cancel button requests session cancellation; connection errors stay inside the phone and never imply a successful purchase.

<!-- pagebreak -->

### Session lifecycle

![Figure 4 Logical lifecycle including cancellation expiry and retained outcomes](../diagrams/exports/session-lifecycle.png)

The inactivity limit defaults to 120 seconds and can be configured to 30 seconds for an agreed pilot. Expiry is discovered on the next request; terminal checkpoints are retained for 24 hours by default. Confirmation and cancellation are serialized, so Cancel cannot refund a purchase that committed first.

<!-- pagebreak -->

### Proposed operator integration

A live handset would reach the engine through a provisioned MTN or aggregator gateway and a secured callback adapter.

![Figure 5 Existing demonstration path and proposed operator interfaces](../diagrams/exports/operator-integration.png)

Solid components exist today; dashed interfaces require agreement and implementation. The prototype uses synthetic accounts and simulated purchases. A pilot must establish shortcode provisioning, gateway identity checks, payload mapping, real charging and fulfilment, traffic settings and acceptance criteria. No live MTN connectivity is claimed.

<!-- pagebreak -->

## Tools

Tools are grouped by their role in the project.

![Figure 6 Technology map showing tools and their role in the demonstration](../diagrams/exports/technology-map.png)

GitHub Actions is configured; a hosted CI run has not been verified.

### Supporting material

Start at docs/README.md for the run-and-test guide, API contract, codebase explanation and recorded verification evidence. These engineering references contain the detailed procedures supporting this showcase.
