# Dunder Mifflin Supply Chain Optimizer

**Team Commit Happens | Branch Wars: Code Edition | Path 4 — The Dunder Mifflin Supply Chain Disaster**

**Version 1.0 — Hackathon milestone** (documentation label, not a Git release tag).

An integrated supply-chain management application for tracking paper shipments, predicting inventory shortages, evaluating suppliers and optimizing delivery routes. All four checkpoints are integrated into `main`.

## Features

| Checkpoint | Challenge | Implementation |
|---|---|---|
| CP1 — Shipment Tracker | Track shipments | Interactive map, tracking-number search, shipment status and GPS history, delivery and cancellation workflows |
| CP2 — Inventory Predictor | Anticipate shortages | Stock availability, reservations, demand forecasts, stockout risk, 30-day projections and restocking |
| CP3 — Supplier Scorecard | Evaluate supplier performance | Product-specific supplier offerings, historical on-time delivery, fulfilment and completion metrics, reliability and urgency-aware recommendations |
| CP4 — Smart Warehouse & Supply Chain Optimizer | Automate monitoring and optimize routes | Server-side stock monitoring, persistent alerts, draft purchase-order approvals, route comparison by time, distance, fuel and estimated cost |

The application also manages customers, suppliers, products, sales orders, purchase orders, drivers and vehicles. The interface supports light and dark themes.

## Technology stack

| Layer | Technologies |
|---|---|
| Frontend | React 19, Vite, React Router, Leaflet, React Leaflet, Recharts, Lucide |
| Backend | Java 17, Spring Boot 4.2, Spring MVC REST APIs, Maven |
| Persistence | PostgreSQL (Supabase), Spring Data JPA, Hibernate, Liquibase |
| Routing | TomTom (optional server-side key), OSRM, clearly labelled approximate fallback |
| AI | Spring AI 2.1, optional OpenAI-compatible provider, read-only operational advice |
| Collaboration | Git, GitHub, feature branches, pull requests and integration testing |

## Architecture

```mermaid
flowchart TD
    U[Manager / operator] --> F[React frontend]
    F -->|REST JSON / polling| B[Spring Boot API]
    B --> S[Business services]
    S --> D[(PostgreSQL / Supabase)]
    M[Monitoring scheduler] --> S
    S --> R[Routing provider]
    S --> A[Optional Spring AI gateway]
    L[Liquibase migrations] --> D
```

Controllers handle requests, services enforce business rules, repositories access persistent data and DTOs define the API contract. Live-mode calculations and approvals are server-authoritative; the frontend displays the results.

## How the checkpoints work together

1. Orders and shipments update stock reservations, delivery status and tracking information.
2. Inventory analytics use available stock, demand, lead time and expected inbound supply to identify shortages.
3. Supplier scorecards compare historical delivery performance and product-specific offerings. Missing history is reported rather than assigned a fabricated score.
4. The monitoring scheduler detects risks, records alerts and proposes restocking. Approving a valid recommendation creates a **draft purchase order**, not an automatic dispatch or receipt.
5. The route planner compares delivery alternatives for a selected vehicle. Fuel, toll and driver costs are estimates; unavailable toll information is excluded and approximate routes are labelled.

Monitoring runs without a browser, normally every 30 seconds and sooner after relevant API changes. The frontend polls approximately every five seconds. This is near-real-time polling, not a WebSocket feed.

## Getting started

Prerequisites: Git, JDK 17, a Node.js version supported by Vite 8, npm and (for live mode) PostgreSQL connection details.

```bash
git clone https://github.com/veiledrepo/commit_happens.git
cd commit_happens
git switch main
```

### Option A — Frontend demo

In PowerShell:

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open http://localhost:5173. Use demo mode (`VITE_USE_MOCK=true`) for simulated data without a backend. Demo data resets on reload.

### Option B — Live backend and frontend

In a backend PowerShell terminal:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE="dev"
$env:DB_URL="jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require"
$env:DB_USER="<pooler-username>"
$env:DB_PASSWORD="<database-password>"
$env:LIQUIBASE_ENABLED="true"
.\mvnw.cmd spring-boot:run
```

Enable Liquibase only for an agreed schema migration, including migration 016 for monitoring. Once migrated, restart with `LIQUIBASE_ENABLED=false`. Keep Hibernate schema validation enabled. Never run destructive schema updates against the shared database.

Check http://localhost:8080/api/health.

Create a local `frontend/.env`:

```dotenv
VITE_USE_MOCK=false
VITE_API_URL=http://localhost:8080/api
```

In a separate PowerShell terminal:

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open http://localhost:5173 and confirm the backend-connected indicator. Restart Vite after changing its environment.

### Optional integrations

- Set `TOMTOM_API_KEY` in the backend environment for TomTom routing. OSRM and the labelled approximate fallback do not require this key.
- AI is disabled by default. Configure `AI_ENABLED`, `AI_API_KEY`, `AI_MODEL` and `AI_BASE_URL` as described in [AI integration](backend/AI_INTEGRATION.md).
- Real shipment positions require GPS updates; simulated movement is opt-in and should use a disposable database.

Never commit database passwords, API keys or local environment files.

## API overview

All paths below use the `/api` prefix.

| Method and path | Purpose |
|---|---|
| GET /health | Backend health |
| GET /locations, /products, /inventory | Catalog and stock |
| GET /shipments | Shipment tracking |
| POST /shipments | Create shipment |
| PUT /shipments/{id}/status | Update shipment status |
| PUT /shipments/{id}/location | Record GPS position |
| GET /analytics/dashboard, /analytics/inventory | Operational KPIs and forecasts |
| GET /suppliers/scorecard/view | Filter and rank suppliers |
| GET /suppliers/recommendations | Product and urgency-aware supplier selection |
| GET /monitoring/status, /monitoring/alerts | Monitoring state and alerts |
| GET /monitoring/recommendations | Pending restock proposals |
| POST /monitoring/recommendations/{id}/approve | Create draft purchase order |
| POST /routes/optimize | Compare delivery routes |
| GET /ai/status, POST /ai/ask | Optional read-only AI assistance |

See [OpenAPI contract](backend/openapi.yaml) for request and response schemas.

## Project structure

```text
commit_happens/
├── backend/
│   ├── src/main/java/       Controllers, services, entities, repositories, DTOs
│   ├── src/main/resources/  Configuration and Liquibase migrations
│   ├── src/test/            Unit and integration tests
│   └── openapi.yaml
├── frontend/
│   ├── src/pages/           Application screens
│   ├── src/components/      Maps, forms, tables and charts
│   ├── src/services/        Live API and demo adapters
│   ├── src/lib/             UI helpers and demo calculations
│   └── tests/               Frontend regression tests
├── CHANGES.md
└── README.md
```

## Team workflow and verification

We divided work across frontend, backend/database and integration workstreams, using checkpoint-specific feature branches and pull requests. The final integration used a merge commit to preserve contribution history ([PR #27](https://github.com/veiledrepo/commit_happens/pull/27)).

Run backend tests from `backend`:

```powershell
.\mvnw.cmd clean test
```

Run frontend checks from `frontend`:

```powershell
npm.cmd test
npm.cmd run build
```

Isolated PostgreSQL integration tests are documented in [Backend setup](backend/README.md). Checkpoint-level unit, API and database regression checks were performed during development; a final full production build and live TomTom/LLM provider verification remain pending.

## Sustainability and limitations

The project supports SDG 9 (digital infrastructure), SDG 12 (responsible inventory planning) and SDG 13 (potential reduction of unnecessary rush deliveries). Environmental savings have not been measured.

This is a hackathon prototype, not a production deployment. REST APIs do not yet have authentication or authorization; keep the running backend private. Forecasts, supplier recommendations and route costs support human decisions rather than guarantee outcomes.

## Further documentation

- [Backend setup and testing](backend/README.md)
- [API integration](backend/API_INTEGRATION.md)
- [Business rules](backend/BUSINESS_RULES.md)
- [Analytics](backend/ANALYTICS.md)
- [Automated monitoring](backend/MONITORING.md)
- [Checkpoint 4 frontend integration](frontend/CHECKPOINT4.md)
- [Optional AI integration](backend/AI_INTEGRATION.md)

## Team

**Commit Happens** — Department of Master of Computer Applications.

Built collaboratively for Branch Wars: Code Edition.
