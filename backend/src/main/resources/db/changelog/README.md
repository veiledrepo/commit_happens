# Liquibase changelogs: shipment tracker

Copy `src/main/resources/db` into the Spring Boot backend's `src/main/resources/`.

## pom.xml
```xml
<dependency>
  <groupId>org.liquibase</groupId>
  <artifactId>liquibase-core</artifactId>
</dependency>
```

## application.properties
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/shipment_db
spring.datasource.username=postgres
spring.datasource.password=YOUR_PASSWORD

spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
# Liquibase owns the schema now, so Hibernate must only check it:
spring.jpa.hibernate.ddl-auto=validate
```

Create the empty database first: `CREATE DATABASE shipment_db;`
Tables are created automatically on the next app start.

## Rules
- Never edit a changeset that has already run. Add a new numbered file and include it in the master file.
- Do not remove applied seed migrations from the master changelog.

## Foundation upgrade (008–014)

The new changesets are additive; leave 001–007 and their include entries
unchanged on existing databases. Do not enable Liquibase on a shared database
until the team agrees to apply the migration. Back up and test on an isolated
PostgreSQL database first. No new demo customers, orders or inventory balances
are inserted by these changesets.

| Migration | Scope |
| --- | --- |
| 008 | Catalogue metadata, stock reservations, reorder and safety stock |
| 009 | Customers and suppliers, with optional links to locations |
| 010 | Drivers and vehicles |
| 011 | Customer and purchase orders |
| 012 | Shipment assignment, order links and optional tracking telemetry |
| 013 | Stock movement ledger |
| 014 | Shipment status history |

### Data contract for the service layer

- Keep inventory global per product (the existing primary key). Physical stock is
  `inventory.on_hand`, reserved stock is `inventory.reserved_quantity`, and
  available stock is their difference. Incoming is derived from unreceived
  purchase order quantities and open inbound shipments, counting linked receipts
  only once. No separate cached available/incoming/dispatched counters.
- Map product price to `products.unit_price`, available/reserved and reorder level
  to inventory; warehouse bin text is `inventory.storage_location`. Preserve
  product `unit`. Supplier on-time rate is derived from completed purchase orders,
  not invented or stored as a mutable percentage.
- Sales and purchase order rows each reference a single product as in the current
  API contract. More complex multi-line orders can be added later. Map API
  `number` to `order_number`, sales `date` to `order_date`, purchase `expected` to
  `expected_date`, `received` to cumulative `received_quantity`, vehicle `reg`
  to `registration_number`. Convert DB enum strings (e.g. `ON_HOLD`,
  `PARTIALLY_RECEIVED`, `MINI_TRUCK`) to the frontend's display strings in DTOs.
- A purchase receipt advances cumulative received quantity and credits physical
  stock by the delta exactly once. Shipment arrival and PO receipts must share
  one transactional receipt path. Draft PO quantities are not committed incoming
  stock. Order confirmation reserves stock; dispatch releases reserved stock and
  deducts physical stock once. Direct outbound shipments must check available
  (not just on-hand) stock after reservations are introduced.
- Use a consistent lock order and a transaction for stock, lifecycle, assignment
  and ledger changes. Services must maintain timestamps and version fields
  (defaults only initialise rows; there are no update triggers). Existing
  catalogue rows receive migration-time timestamps, not historical creation times.
- Movement quantities are signed: receipt/reservation positive, release/dispatch
  negative, adjustment either. Store exact deltas and post-event balances in the
  ledger. Do not expose ledger editing/deletion through CRUD. Status history is
  separate from GPS tracking. Both keep references/snapshots when a legacy
  shipment is deleted; no existing deletion code is changed in this phase.
- Shipment assignment links and GPS telemetry are nullable to preserve existing
  records; don't fabricate coordinates, speed or location source. Resolve
  customer/supplier locations explicitly before creating linked shipments.
  Do not assume a vehicle/driver assignment exists for legacy shipments.
- This migration only establishes storage and structural constraints; lifecycle
  transitions, idempotency, allocation, security, API contracts and forecasting
  are implemented in subsequent service/API work. Do not use new modules for
  writes until that work is complete.

### Verification

On a clean test database, apply the master changelog and verify that 008–014
are recorded in `databasechangelog`. On a copy of an existing database that has
001–007, apply only the new changesets and verify existing inventory/shipment
data is preserved. Check that invalid quantities, negative stock, invalid
statuses and missing foreign keys are rejected. Never test destructive rollbacks
on the shared Supabase database.
