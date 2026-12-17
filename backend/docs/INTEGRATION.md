# Backend integration — Commit Happens

This bundle adds the backend foundation to the existing Spring Boot 4.2.0 / Java 17 Maven project. The existing Java package is spelled `com.dundermufflin.backend` in the repository; the generated packages deliberately use that spelling.

## 1. Get the code from GitHub

Check that your working tree is clean, then fetch and switch to the feature branch (or merge it via your team's normal PR workflow). Keep the existing project files and frontend. No additional runtime dependency is necessary.

```bash
git fetch origin
git switch --track origin/feature/shipment-inventory-api
```

## 2. Run Liquibase before Hibernate validation

This branch includes the original 001–005 changes, the team's supplied 006-create-inventory.yaml, and the updated master changelog. Existing changesets were not modified.

The configuration keeps migrations opt-in to avoid an unexpected change to the shared Supabase database. Coordinate with your teammate. Then set the migration and validation flags in the same PowerShell session before starting the server:

```powershell
$env:LIQUIBASE_ENABLED="true"
$env:JPA_DDL_AUTO="validate"
```

Check whether any teammate already applied the same inventory changeSet before running it. If it has already been applied under a different file path or changeSet identity, reconcile that migration before executing again.

Set the three existing environment variables DB_URL, DB_USER, DB_PASSWORD in the same PowerShell session. Never commit actual credentials; the application uses your existing Supabase JDBC connection. Coordinate the initial migration with your teammate, since it changes the shared database. For a new database the table order is:
- locations, products
- shipments (references the first two)
- shipment_tracking (references shipments)
- seed locations/products
- inventory (product_id is its primary key and foreign key)

Run from `backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

Then browse `http://localhost:8080/api/health`. This endpoint actually runs SELECT 1. Check the five tables and Liquibase's internal tables in Supabase.

**If the shared DB already has sample data:** do not change previously applied YAML. Use new changeSets for any required DB changes. Existing timestamps without timezone are interpreted as UTC by the app.

## 3. Layer responsibilities

- entity: five JPA entities mapped to the actual existing PostgreSQL schema; foreign-key IDs are scalar Long values to make DTO serialization and data access explicit.
- repository: JpaRepository CRUD, shipment/tracking/stock queries and database locks.
- dto: validated input records and frontend-compatible response records.
- service: stock, location, product, shipment, tracking, alerts behavior.
- controller: REST endpoints (no JPA entities leaked as JSON).
- exception: 400 validation, 404 missing resource, 409 conflict responses.
- config: local frontend CORS and optional demo automation.

## 4. REST API contract

All endpoints are prefixed with `/api`.

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /health | Backend and database connectivity |
| GET | /locations | All source/destination choices |
| GET | /locations/{id} | Single location |
| POST | /locations | Create location |
| PUT | /locations/{id} | Update location |
| DELETE | /locations/{id} | Delete unused location |
| GET | /products | All products |
| GET | /products/{id} | Single product |
| POST | /products | Create product and its empty inventory |
| PUT | /products/{id} | Update product |
| DELETE | /products/{id} | Delete unused product with zero stock |
| GET | /shipments | Shipments with map coordinates/path |
| GET | /shipments/{id} | One shipment |
| GET | /shipments/tracking-number/{number} | Lookup by tracking number |
| POST | /shipments | Create and dispatch shipment |
| PUT or PATCH | /shipments/{id}/status | IN_TRANSIT, DELAYED, DELIVERED |
| PUT, PATCH or POST | /shipments/{id}/location | Store real GPS coordinates |
| GET | /shipments/{id}/tracking | Persisted tracking history |
| DELETE | /shipments/{id} | Cancel/delete non-delivered shipment; restores reserved outbound stock |
| POST | /shipments/{id}/simulate-step | Opt-in demo location update only |
| GET | /inventory | Raw inventory plus inbound ETAs |
| GET | /inventory/{productId} | One inventory row by product ID |
| PUT | /inventory/{productId} | Create/update stock, daily use, lead time |
| POST | /restock-shipments | Create inbound order without increasing current stock |
| GET | /alerts | Current delayed shipments (derived, no extra table) |

Catalog example:
```json
{"name":"Example Supplier","type":"SUPPLIER","address":"Example address","latitude":13.0827,"longitude":80.2707}
```

Product example:
```json
{"name":"A4 Paper","sku":"PAPER-EXAMPLE","unit":"ream"}
```

New shipment (IDs must come from GET /locations and GET /products):
```json
{"sourceId":1,"destinationId":2,"productId":1,"quantity":20,"shipmentType":"OUTBOUND","expectedDeliveryAt":"2027-01-01T12:00:00Z"}
```

`expectedDeliveryAt` is optional for outbound/transfer; inbound defaults to configured inventory lead time. Date must be ISO-8601 with timezone. If provided, choose a future date. Shipment types: INBOUND, OUTBOUND, TRANSFER. Only one product per shipment because the actual DB has product_id and quantity directly on shipments; there is no shipment_items table.

GPS:
```json
{"latitude":12.80,"longitude":77.45}
```

Status:
```json
{"status":"DELIVERED"}
```

Inventory upsert:
```json
{"onHand":500,"dailyUse":35.0,"leadTimeDays":5}
```

Restock:
```json
{"productId":1,"quantity":100,"expedite":false,"sourceId":4,"destinationId":1}
```

If sourceId/destinationId are omitted for restock, the backend looks up locations using APP_SUPPLIER_NAME (default Demo Paper Supplier) and APP_WAREHOUSE_NAME (default Bengaluru Warehouse). Create those actual records first; restock requires SUPPLIER and WAREHOUSE location types. No arbitrary supplier is silently selected.

## 5. Frontend wiring

The most recent frontend inspected in GitHub uses `frontend/frontend/src/services/shipmentService.js` and `inventoryService.js`; older `frontend/src/api.js` is a separate version. Confirm which frontend folder your team is actually running.

For the newer frontend set its .env (beside the correct package.json):
```dotenv
VITE_USE_MOCK=false
VITE_API_URL=http://localhost:8080/api
```

Restart Vite after editing. If using the older frontend version, its API_URL expects a URL **without** /api because it appends /api itself; old status labels differ. Do not mix the two configurations.

The newer shipment adapter already reads id, trackingNumber, origin, destination, status, lat, lng, destLat, destLng, updatedAt, path. These are exactly the JSON keys returned. Server stores UTC timestamps and sends ISO dates. Inventory adapter reads id, sku, name, unit, onHand, dailyUse, leadTimeDays, inbound[{quantity, etaDays}]; all are supplied by the backend.

Important mismatch: the newer form currently sends only `{origin:"HQ", destination:"Mysuru"}`. Real shipment creation needs sourceId, destinationId, productId and quantity. Add dropdowns/quantity to NewShipmentForm and send those fields. Do not silently invent your real warehouse from the browser GPS; it is only a demo HQ marker.

The dashboard already polls every 3 seconds. No SSE/WebSocket dependency is necessary for this version. Call the location endpoint from a consenting GPS device or simulation to persist new locations; polling by itself does not move shipments.

## 6. Optional demo compatibility

For a quick hackathon demo while the frontend form is unchanged, use a separate demo database or coordinate with the team before writing demo stock. Set these environment variables explicitly:
```powershell
$env:APP_DEMO_COMPATIBILITY="true"
$env:APP_DEMO_AUTOMOVE="true"
$env:APP_WAREHOUSE_NAME="Bengaluru Warehouse"
$env:APP_DEMO_PRODUCT_SKU="PAP-A4-001"
$env:APP_DEMO_QUANTITY="1"
$env:APP_SUPPLIER_NAME="Demo Paper Supplier"
```

Both demo flags default to false. The demo adapter resolves the seeded named warehouse and chosen SKU, and only uses predefined city coordinates from the front end to create missing demo destinations. Initialize stock for the selected product via PUT /inventory/{productId} first; products seeded by 005 may not have an inventory row, and inventory starts at zero. Create the explicit demo supplier location if using restock.

With both flags true, shipments created using the incomplete origin/destination payload get a DEMO- tracking number, and their coordinates advance every 3 seconds along a straight line to the destination. A delivered demo shipment is no longer moved. Real DM- shipments are not moved by the scheduler. The response includes simulated=true; expose this field in toShipment() and visibly label simulated data in live mode. The current frontend does not automatically show this label. Avoid enabling this on more than one backend instance; the simulator is for demos only, not actual GPS or road routes.

## 7. Inventory behavior and assumptions

- Current stock is aggregate per product, because the schema has one inventory row per product (not per warehouse).
- Outbound creation represents immediate dispatch: deduct stock once at creation; reject insufficient stock. Canceling an undelivered outbound transaction reverses that deduction. Delivery does not deduct again.
- Inbound restock is pending transit, not physically present; add stock exactly once when status becomes DELIVERED. Repeated DELIVERED requests are idempotent.
- TRANSFER does not change aggregate inventory.
- Only the three existing status values are accepted. DELIVERED cannot be reopened/deleted. Cancellation is a hard delete of undelivered tracking history because the schema has no CANCELLED status; add an explicit cancellation migration later if audit retention is required.
- Inbound arrivals are derived from shipments (INBOUND, not DELIVERED, ETA present); past-due ETA is projected as day 0, which is a simplifying assumption, not a confirmed arrival. The frontend's stock/risk math remains frontend-side.
- Delays are derived when the stored status is DELAYED or ETA is in the past. Resuming a past-ETA shipment does not remove the computed alert.
- Writes use transactions and locks on shipments/products to avoid duplicated stock changes. Tracking updates store the GPS position and time; marking delivered does not fabricate GPS coordinates.
- API is unauthenticated for local hackathon use. Restrict access; do not deploy it publicly or expose real operational data without authentication and authorization.
- Restrict CORS to allowed frontend origins using APP_CORS_ORIGINS, a comma-separated list, if deployed. Local defaults: localhost:5173 and 127.0.0.1:5173.

## 8. Test and commit

From the backend folder (after copying code):
```powershell
.\mvnw.cmd "-Dtest=ShipmentServiceTest,StockServiceTest,UtcTimeTest" test
```

These mock-based unit tests do not need Supabase. The existing generated contextLoads test may need the actual environment and DB. To verify complete runtime integration, run the app and use `docs/requests.http` in IntelliJ HTTP Client or copy its requests into Postman. Use a demo DB with intentional test data. Check every response and table.

From repo root:
```bash
git status
git add backend/src/main/java backend/src/test/java backend/docs
# stage application.properties only after verifying it contains no credentials
git add backend/src/main/resources/application.properties
git commit -m "feat: implement shipment tracking and inventory APIs"
git push -u origin feature/shipment-inventory-api
```

Raise a pull request into the team's actual integration branch. GitHub's default branch was feature/backend-setup at inspection time, not main, so check the PR base carefully.
