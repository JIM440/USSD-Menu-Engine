# Architecture diagram catalogue

The four architecture figures, customer menu map and technology map are embedded in the MTN showcase Visual Edition. Editable SVGs are kept under docs/diagrams/source and high-resolution PNG exports under docs/diagrams/exports. Solid navy elements describe implemented components; dashed purple elements in the operator view describe proposed integration work.

| Figure | Purpose | Source and export |
| --- | --- | --- |
| Implemented system architecture | Browser, Next.js proxy, backend controllers, session coordinator, menu engine, purchase service, menu resources and Docker-hosted PostgreSQL/Redis. Includes ports and request/response formats. | [SVG](../../diagrams/source/implemented-architecture.svg) and [PNG](../../diagrams/exports/implemented-architecture.png) |
| Purchase sequence | Confirmation, session/account locks, atomic deduction/receipt/checkpoint commit, post-commit mirror and saved response replay. | [SVG](../../diagrams/source/purchase-sequence.svg) and [PNG](../../diagrams/exports/purchase-sequence.png) |
| Session lifecycle | Fresh IDs, active interaction, home/reset behaviour, terminal outcomes, cancellation, expiry and retention. These are logical conditions; Expired is not a separate Java enum value. | [SVG](../../diagrams/source/session-lifecycle.svg) and [PNG](../../diagrams/exports/session-lifecycle.png) |
| Proposed operator integration | Existing browser path versus a future handset, MTN/aggregator gateway, callback adapter and charging/fulfilment connection. | [SVG](../../diagrams/source/operator-integration.svg) and [PNG](../../diagrams/exports/operator-integration.png) |
| Customer menu map | Main menu, recipient selection, amount, confirmation and terminal outcomes, with shared validation and navigation rules in the accompanying text. | [SVG](../../diagrams/source/menu-map.svg) and [PNG](../../diagrams/exports/menu-map.png) |
| Technology map | Groups tools into customer experience, service engine, data/recovery, quality/evidence, build/delivery and operations. It is a responsibility map, not request ordering. | [SVG](../../diagrams/source/technology-map.svg) and [PNG](../../diagrams/exports/technology-map.png) |

## Accuracy notes

PostgreSQL is the authoritative durable store for session checkpoints and purchase outcomes. Request processing does not depend on reading Redis. Redis mirroring runs after purchase commit, in a separately locked transaction; no distributed atomic commit between the two databases is implied.

Account and purchase reads use the same frontend proxy boundary as interaction/cancellation requests. CON/END is plain text; account/history responses are JSON. The browser never accesses a database directly. Docker Compose currently hosts the data services; the diagrams do not claim that the frontend or Java application is containerized.

The operator view is a proposed integration context, not an MTN network specification or a statement of completed provisioning. The real handset path bypasses the browser frontend. Gateway identity checks, callback mapping and real charging/airtime delivery remain integration work.

## Rebuild

Run scripts/documentation/build_architecture_diagrams.py with the bundled Python runtime to generate SVG sources. Run scripts/documentation/export_architecture_diagrams.cjs with the bundled Node runtime and its package directory as the first argument to export PNGs through sharp. Rebuild the client Word document using build_codebase_guide.py with --profile client and the showcase Markdown source/output arguments. Render and inspect the figures and every document page before sharing.
