# Dunder Mifflin Supply Chain

Team **Commit Happens**, Branch Wars: Code Edition hackathon, **Path 4: The Dunder Mifflin Supply Chain Disaster**.

A web app that tracks every paper shipment on a live map and predicts stock shortages, then restocks them in one click. A restock order becomes a shipment on the tracker, and its stock is added when it is delivered.

## What it does

| Checkpoint | Memo | What we built |
|---|---|---|
| 1. The Shipment Tracker | Real-time shipment tracking | Live map, shipment list, details, create, delay, deliver and cancel shipments, search by tracking number |
| 2. The Inventory Predictor | Predict shortages and recommend restocking | Daily-use forecast, stockout dates, risk levels, 30-day stock chart, restock recommendations that create tracked shipments |

### Pages

- **Home**: counts of active, delayed and incoming shipments and products to restock, a "Needs attention" list, and tracking-number search.
- **Tracker**: the shipment list, map, details and a form to send stock.
- **Inventory**: stock, forecast, chart and restock recommendations.

The header shows where data comes from (demo data, live backend or backend offline). The footer links to this repository.

## Tech stack

| Part | Technology |
|---|---|
| Frontend | React 19, Vite, Leaflet (map), Recharts (chart) |
| Backend | Java 17, Spring Boot 4.2, REST API |
| Database | PostgreSQL (Supabase), Liquibase migrations, Spring Data JPA |
| Teamwork | Git, GitHub, feature branches, pull requests |

## Run the frontend (demo data, no backend needed)

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open http://localhost:5173. Demo mode is an in-memory copy of the backend: the same JSON and the same stock rules. Demo time runs 1 hour per second, so shipments move and arrive while you watch. Data resets when the page reloads.

## Run with the real backend

1. Agree with the team before changing the shared database. Migration 007 adds a supplier and starting stock only if they are missing.
2. In `backend`, in PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://<host>:5432/postgres?sslmode=require"
$env:DB_USER="<user>"
$env:DB_PASSWORD="<password>"
$env:LIQUIBASE_ENABLED="true"   # only when the team agrees to run migrations
.\mvnw.cmd spring-boot:run
```

3. Check http://localhost:8080/api/health shows `"status":"UP"`.
4. Create `frontend/.env` (never commit it):

```
VITE_USE_MOCK=false
VITE_API_URL=http://localhost:8080/api
```

5. Restart `npm.cmd run dev`. The header should say **Live: backend connected**.

## API endpoints the frontend uses

| Endpoint | Used for | How often |
|---|---|---|
| `GET /api/health` | Header status | Every 30 s |
| `GET /api/locations`, `GET /api/products` | Map places and form choices | Once, then cached |
| `GET /api/shipments` | Tracker, Home, Inventory delay check | Every 3 s on Tracker, 5 s elsewhere |
| `GET /api/shipments/tracking-number/{n}` | Home search | On search |
| `POST /api/shipments` | Send stock (deducts it straight away) | On submit |
| `PUT /api/shipments/{id}/status` | Mark delayed, resume, delivered | On click |
| `DELETE /api/shipments/{id}` | Cancel (outbound stock is returned) | On click |
| `GET /api/inventory` | Inventory and Home | Every 5 s |
| `POST /api/restock-shipments` | Create restock shipment | On click |

Not called by the frontend: `/api/alerts` (delays are already in each shipment), `/api/shipments/{id}/tracking` (the route is already in `path`), location and product editing, `PUT /api/inventory/{id}`, `/location` GPS updates (for tracking devices), and `/simulate-step`.

## How the forecast works

All rules are in `frontend/src/lib/inventoryMath.js`.

- **Daily use**: in demo mode, a weighted average of the last 7 days (`predict.js`), recent days counting more. With the backend it is the `daily_use` stored for each product.
- **Lead time**: from the database. If a restock from a supplier is delayed on the tracker, every lead time gets 2 extra days.
- **Critical**: stock runs out before a normal order could arrive (restocks on the way are counted).
- **High risk**: stock plus restocks on the way is at or below the reorder point, daily use × (lead time + 2 days).
- **Order quantity**: enough for the lead time plus 21 days, rounded up to packs of 10. Critical orders are expedited, arriving in half the lead time.
- Products with no recorded daily use show **No usage data** instead of a guess.

## How it supports the SDGs

- **SDG 12, Responsible consumption and production**: ordering what the forecast says avoids both empty shelves and over-ordering paper that goes to waste.
- **SDG 9, Industry, innovation and infrastructure**: one shared, live view of shipments and stock for every warehouse and store.
- **SDG 13, Climate action**: planned orders made in time need fewer expedited rush deliveries.

## Current status and limits

- The frontend has been tested against the API's JSON format. A full run against the Spring Boot server and Supabase is still to be done on a team laptop.
- With the real backend, shipments move only when a GPS device sends updates to `/api/shipments/{id}/location`. In demo mode they move on their own.
- The API has no login yet, so it is for local use only.

## Project structure

```text
commit_happens/
├── backend/            Spring Boot API (controller, service, repository, entity, dto)
│   └── src/main/resources/db/changelog/   Liquibase migrations 001 to 007
├── frontend/
│   └── src/
│       ├── pages/      Home, Dashboard (Tracker), Inventory
│       ├── components/ Header, Footer, map, tables, forms, chart
│       ├── services/   http.js (API), mockBackend.js (demo), shipment, inventory, catalog
│       ├── lib/        inventoryMath.js (forecast rules), format.js
│       └── hooks/      usePolling.js
│   └── tests/          npm.cmd test (delivery, stock and map rules)
├── CHANGES.md          What changed in Checkpoint 2 and why
└── README.md
```

## Development workflow

- Separate feature branches, meaningful commit messages, pull requests before merging.
- Never commit credentials or `.env` files.

## Team

**Commit Happens**, Branch Wars Hackathon, Department of Master of Computer Applications.
