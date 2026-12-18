# Service-layer contracts (phase 3)

The new services are ready for controllers/DTO adapters in the next phase. The
existing shipment and inventory endpoints still use their previous DTOs.

- **Inventory:** physical on-hand stock minus reserved stock = available.
  Product creation may set initial stock; later changes use signed, reasoned
  `StockService.adjustStock` adjustments. Product updates do not overwrite
  balances from a stale full-row form. The existing inventory upsert records
  physical stock changes and respects reservations.
- **Sales:** Received → Verified → Confirmed → Processing → Packed →
  Dispatched → Delivered. Confirm reserves; dispatch creates a linked outbound
  shipment and consumes the reservation; delivery completes both records.
  Pre-dispatch cancellation/rejection releases reservations. On hold is
  available before confirmation; resume through Received or Verified.
- **Procurement:** Draft → Sent → Shipped → Partially received/Received.
  Shipping creates an inbound shipment. Receipt amounts are cumulative
  (retrying the same quantity is a no-op). Full receipt through either tracker
  or PO completes both and credits only remaining units. Cancelling a partial
  PO preserves received stock, cancels the remainder, and removes the active
  linked shipment while retaining its audit event. Drafts are not incoming.
- **Locations:** map customer/supplier records to existing location IDs; no
  fabricated coordinates. Dispatch/ship requires a valid mapped location and
  configured warehouse. The API phase must expose those optional location IDs.
- **Fleet:** assignment requires both an available driver and vehicle; completed
  shipments retain their assignment IDs but release the resources. Check
  known weight/capacity and expiry/maintenance dates. Reassignment is not
  implemented yet. Fleet statuses cannot be manually set to On delivery.
- **Concurrency:** lock the order/PO owner before the linked shipment, then use
  product locks as the stock lock owner. Fleet assignment locks driver before
  vehicle. No service calls external APIs inside these transactions. Version
  conflicts are returned as 409. The stock and status ledgers are append-only;
  shipment cancellation retains the status audit and ledger snapshot, while
  legacy GPS points are removed as before.
- **Scope:** one product and one shipment per order/PO in this checkpoint.
  Transfer shipments retain existing global-stock behaviour. Real concurrency
  and rollback require PostgreSQL integration tests; unit tests use repositories
  mocked in memory. No new public endpoints in this phase.

