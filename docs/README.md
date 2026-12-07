# Documentation index

This is the entry point for the USSD Menu Machine documentation. Client-facing material describes the demonstration and its value; engineering documents explain implementation, operation and verification. The project is a simulator, not a provisioned MTN network service.

## Choose where to start

| Reader or purpose | Start with | What it contains |
| --- | --- | --- |
| MTN stakeholders and technical reviewers | [Project showcase Visual Edition](<report/MTN Project Showcase Visual Edition.docx>) | Current client document: Project, Problem, Solution and Tools, four architecture/lifecycle diagrams, a customer menu map and a visual tool map grouped by capability. |
| Earlier client document | [Original showcase](<report/MTN Project Showcase.docx>) | Earlier edition with the full tool inventory table and four architecture diagrams; retained for reference. Use the Visual Edition for the current presentation. |
| Edit or review the client narrative | [Project showcase source](report/mtn-project-showcase.md) | Maintainable Markdown version of the same client-facing content. |
| Run the application and try the user journeys | [End to end testing](demo/end-to-end.md) | Startup commands, a purchase walkthrough, Cancel/Exit/expiry, other scenarios and live automated tests. |
| Understand the entire codebase | [Codebase guide in Word](<report/USSD Menu Machine Codebase Guide.docx>) | Eleven-page guide to tools, folders, classes, request flow, purchases, sessions, configuration and maintenance. |
| Read the code guide in the repository | [Codebase guide source](report/codebase-guide.md) | Markdown counterpart of the Word developer guide. |

## Design and operation

| Document | What it contains |
| --- | --- |
| [Implemented requirements](requirements/README.md) | Feature scope, simulator boundaries and work needed for live operator access. |
| [Setup and deployment](design/deployment/README.md) | Prerequisites, Docker services, credentials/configuration, Windows Java workaround, isolated testing, CI and k6 commands. |
| [API contract](design/api/contract.md) | The four form fields, cumulative text, CON/END responses, cancellation extension, account/purchase endpoints and error formats. |
| [Architecture and database design](design/architecture/README.md) | Component diagram, transaction boundaries, database tables, migrations, locking, Redis mirroring and recovery decisions. |
| [Architecture diagram catalogue](design/architecture/diagrams.md) | Explains the four architecture figures, customer menu map and technology map, with editable SVGs and PNG exports; distinguishes implemented communication from proposed MTN interfaces. |
| [Menu tree](design/menu-tree/README.md) | Navigation diagram, validation and home/exit rules, expiry and simulated versus live shortcode access. |
| [Session lifecycle](design/session-management/README.md) | Caller binding, input ordering, retries, inactivity expiry, retention, cleanup, cancellation races and recovery. |
| [Delivery report](report/README.md) | Engineering completion summary, verified work, evidence links and remaining production-integration scope. |

## Verification evidence

| Document or file | What it contains |
| --- | --- |
| [Functional verification](results/functional/verification.md) | Checklist status, backend/browser case coverage, live connection checks, restart recovery and verification limits. |
| [Backend test summary](results/functional/backend-test-summary.json) | Machine-readable names, counts and timings for 12 passing backend integration tests. |
| [Restart recovery evidence](results/functional/restart-recovery.json) | Saved request, receipt, before/after balances and the successful replay check after a backend restart. Synthetic caller data only. |
| [Performance report](results/performance/README.md) | k6 throughput, p95/max latency, error rates, hardware/workload conditions, database reconciliation and measurement limits. |
| [Balance metrics](results/performance/balance-summary.json) | Raw machine-readable metrics from the balance workload. |
| [Purchase metrics](results/performance/purchase-summary.json) | Raw machine-readable metrics from the purchase and repeated-confirmation workload. |
| [Balance console output](results/performance/balance-console.txt) | k6 threshold, check and result output for balance testing. |
| [Purchase console output](results/performance/purchase-console.txt) | k6 threshold, check and result output for purchase/retry testing. |
| [Purchase screenshot](screenshots/simulator/purchase-result.png) | Browser phone receipt alongside the selected caller, refreshed balance and latest purchase. |

## Related files outside docs

| Location | What it contains |
| --- | --- |
| ../README.md | Project overview and quick start. |
| ../scripts/start-backend.ps1 | Backend startup and Windows socket-directory setup. |
| ../scripts/verify-backend.ps1 | Guarded backend verification command. |
| ../tests/e2e/restart_recovery.py | Prepare/check phases for purchase replay across a backend restart. |
| ../tests/load/ussd.js | Reproducible balance and purchase/retry k6 workloads. |
| ../tests/http | Manual API examples; some older examples need a seeded caller number and fresh session ID. |
| ../simulator/tests | Mocked browser cases and opt-in live backend integration cases. |
| ../backend/src/test | PostgreSQL/Redis-backed Java integration tests and test configuration. |
| ../.github/workflows/verify.yml | CI workflow configuration; a hosted run has not been verified. |
| ../scripts/documentation | Builders for the Word documents from their Markdown sources. |

## Document maintenance

The Markdown files are the editable narrative sources. Rebuild the corresponding Word file after changing them, then render and inspect every page before sharing. Keep the client showcase's measurements aligned with the recorded evidence; local smoke figures must not be presented as MTN network results or production capacity commitments.

Current session inactivity expiry is 120 seconds by default and is configurable, including a 30-second setting. PostgreSQL is the durable correctness authority; Redis mirrors session state. These implementation details supersede the early outline that described Redis-only state and a fixed 30-second expiry.

The diagrams/source and diagrams/exports folders contain four architecture figures, the customer menu map and the technology map. Some other screenshot/result folders were reserved in the original layout and may be empty. A reserved folder is not evidence that a separate document or test has been completed.
