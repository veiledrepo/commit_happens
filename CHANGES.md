# Checkpoint 2 changes: what, why and how to show it

Each change below says **what** changed, **why**, **where** in the code, and **how to show it** in the demo.

---

## 1. Restock orders now appear on the Tracker

- **What:** "Create restock shipment" on the Inventory page creates an inbound shipment from the supplier to our warehouse. It appears on the Tracker map as a dashed line. When it is delivered, its stock is added to inventory.
- **Why:** Checkpoint 2 must build on Checkpoint 1. The prediction now creates real shipments that are tracked in the Checkpoint 1 tracker.
- **Where:** `services/inventoryService.js` (`createRestockShipment` calls `POST /api/restock-shipments`), `pages/Inventory.jsx` (success message links to the shipment), `components/InventoryTable.jsx` (each "+500 in 5d" links to its shipment).
- **Show it:** Inventory → Create restock shipment → click "Track it on the map" → Mark delivered → back to Inventory, where stock has gone up.

## 2. A delayed restock changes the forecast

- **What:** If a restock (inbound) shipment is delayed on the Tracker, every supplier lead time is extended by 2 days and the risk levels update. A yellow notice names the delayed shipment.
- **Why:** It connects the two checkpoints the other way, from tracking back to prediction. Before, any delayed shipment extended lead times, even an outbound one to a store, which does not affect suppliers.
- **Where:** `lib/inventoryMath.js` (`forecast()`), used by `pages/Inventory.jsx` and `pages/Home.jsx`.
- **Show it:** Tracker → pick an "Inbound restock" → Mark delayed → Inventory shows the notice.

## 3. The frontend uses the backend's real API

- **What:** All data goes through one API client, `services/http.js`. The new shipment form now sends real IDs (`sourceId`, `destinationId`, `productId`, `quantity`, `expectedDeliveryAt`), which the backend requires. Before, it sent only a city name, which works only with the backend's demo switch.
- **Why:** So the same screens work with the real backend. Backend error messages are shown to the user (for example "Not enough A4 Paper Ream in stock for this shipment").
- **Where:** `services/http.js`, `services/shipmentService.js`, `services/inventoryService.js`, `services/catalogService.js`, `components/NewShipmentForm.jsx`.
- **Efficient use of the API:**
  - Locations and products are fetched once and cached.
  - Simple GET requests send no extra headers, so the browser skips the CORS preflight.
  - `/api/alerts` and `/api/shipments/{id}/tracking` are not called, because delays and route history already come with each shipment.
  - The full list of endpoints and how often each is called is in the README.
- **Show it:** The header pill shows "Live: backend connected" when `VITE_USE_MOCK=false` and the backend is running.

## 4. Demo mode follows the backend's rules

- **What:** `services/mockBackend.js` is an in-memory copy of the backend. It returns the same JSON and follows the same rules:
  - Sending stock deducts it straight away, and stock can never go below zero.
  - A restock adds stock only when delivered.
  - Delivered shipments cannot be reopened.
  - A shipment past its expected time shows as delayed.
  - Cancelling an outbound shipment returns its stock.
- **Why:** The demo must not show behaviour the real system wouldn't have. Demo time runs 1 hour per second, so shipments move and arrive during the demo and the "expected in" times stay true.
- **Where:** `services/mockBackend.js`, with comments pointing to the matching Java methods.
- **Show it:** Try to send more stock than exists: the app refuses it, just as the backend would.

## 5. Home page, header and footer

- **Home page** (`pages/Home.jsx`):
  - Four counts: active shipments, delayed, restocks on the way, products to restock. Each card links to its page.
  - A "Needs attention" list of delayed shipments and at-risk products. Each item opens that shipment or product.
  - Tracking-number search using `GET /api/shipments/tracking-number/{n}`.
- **Header** (`components/Header.jsx`): logo, navigation, and a data-source pill.
  - The pill reads "Demo data", "Live: backend connected" or "Backend offline".
  - With the backend, it calls `GET /api/health` every 30 s. That endpoint runs `SELECT 1`, so it checks the database too.
- **Footer** (`components/Footer.jsx`): team and hackathon name, where the data comes from, and a link to the GitHub repository.
- Every button and link does something real. There are no placeholder links.
- **Links you can share:** each page and selection lives in the address, for example `#/tracker/5` or `#/inventory/2`. The browser Back button works, and you can open a specific shipment directly.

## 6. Tracker improvements

- The table and details show the **type** (outbound, inbound restock, transfer), **product and quantity**, **expected delivery** ("in 14 h", or overdue) and last update. Before, a shipment showed only its route.
- The new **Cancel shipment** button uses `DELETE /api/shipments/{id}` and asks for confirmation.
- The map shows our warehouse (HQ), the supplier (S), other warehouses (W) and stores. Only the selected shipment's route is drawn (dashed for restocks), so overlapping routes don't get mixed up.
- "Resume transit" is hidden for shipments past their expected time. The backend keeps those marked as delayed, so the button would do nothing.

## 7. HQ is now our warehouse, not the browser's location

- **What:** The map's HQ is the first WAREHOUSE from `GET /api/locations` (Bengaluru Warehouse). We removed the browser location prompt (`hooks/useHeadquarters.js`) and the hard-coded city list (`config/cities.js`).
- **Why:** Shipments leave from real warehouses in the database, and the backend notes say not to treat the browser's location as a warehouse. It also removes the location permission prompt during the demo.

## 8. Forecast fix: products with no usage data

- **What:** A product with daily use 0 now shows **No usage data** instead of "High risk" with an order of 0.
- **Why:** New products created through the API start with daily use 0 (`CatalogService.emptyInventory`).
- **Where:** `lib/inventoryMath.js`, `config/riskConfig.js`.

## 9. Database migration 007: supplier and starting stock

- **What:** `backend/src/main/resources/db/changelog/changes/007-seed-supplier-and-stock.yaml` adds:
  - one SUPPLIER location, "Demo Paper Supplier" in Pune (the name the backend uses by default)
  - stock rows for the two seeded products
- **Why:** On a fresh database, restock failed with "Create location first: Demo Paper Supplier", and every outbound shipment failed with "Insufficient stock", because migrations 001 to 006 add no supplier and no stock.
- **Safe:** Each part runs only if that data is missing (Liquibase preconditions). It never overwrites existing rows.
- **Tested** with the Liquibase CLI on a local PostgreSQL 16:
  - All seven migrations applied cleanly, and a second run changed nothing.
  - On a database that already had stock, the stock part was skipped (MARK_RAN).
- **Team leader:** run it on Supabase only after agreeing, with `LIQUIBASE_ENABLED=true`.

## 10. Combined with Vinayak's delivery fix (branch `fix/delivery-tracking-markers`)

- **What:** His fix makes a delivered shipment move to its destination, in the backend and on the map. It also draws only the selected shipment's route, and puts the selected pin on top. This update includes his `lib/shipmentMapModel.js` and uses it in `ShipmentMap.jsx`. Demo mode now delivers to the exact destination too, the same as his backend change.
- **Why:** Both changes edit the same map files, so they had to be combined to avoid conflicts and to keep his fix.
- **Tests:** `npm.cmd test` runs 5 tests: delivery moves only the chosen shipment and stops, automatic arrival records one exact destination point, a restock adds its stock exactly once, stock never goes below zero, and his map test.

## 11. Code quality

- `npm run lint` now passes with 0 problems (it had 6 errors).
- Data loading uses one shared hook, `hooks/usePolling.js`, instead of repeating the same loading code on every page.

---

## Backend review notes (for the team leader)

Checked: every controller, service, repository, entity, DTO, exception handler, config file and Liquibase changelog.

- **Good:**
  - The entities match the database columns exactly. We checked this by running the migrations.
  - Stock changes are transactional and lock rows.
  - Errors return a clear `{status, message, fields}`.
- **Fixed by migration 007:** there was no supplier and no stock on a fresh database.
- **Fixed in the frontend:**
  - Outbound shipments without `expectedDeliveryAt` could never show as late, so the form now always sends one.
  - The form sends real IDs, so `APP_DEMO_COMPATIBILITY` is no longer needed.
- **Worth knowing:**
  - With the real backend, shipments move only when a device calls `PUT /api/shipments/{id}/location`.
  - `BackendApplicationTests.contextLoads` needs a database, so run the unit tests by name: `.\mvnw.cmd "-Dtest=ShipmentServiceTest,StockServiceTest,UtcTimeTest" test`.
  - The API has no login. Keep it local.
- **Not verified:** we could not compile or run the Spring Boot app in our test environment, because Maven Central was blocked there. Please run `.\mvnw.cmd spring-boot:run` once on a laptop with the database details.

## How this was tested

- **Demo mode, in a real browser:**
  - Home counts and search, including an unknown number.
  - Create a shipment, and get refused when there isn't enough stock.
  - Mark delayed and cancel.
  - Restock: it appears on the Tracker, and its delay shows on Inventory. Delivery raised stock from 220 to 880.
  - Rush, reset, shipments arriving on their own, and the phone layout.
- **Live mode, against a stand-in server** that returns the same JSON as the Java DTOs, seeded with the real rows from the local database:
  - The request bodies were checked: for example `POST /api/restock-shipments {"productId":1,"quantity":1150,"expedite":false,"sourceId":5,"destinationId":1}`.
  - After the server was stopped, the header showed "Backend offline" and the pages showed a clear error.
