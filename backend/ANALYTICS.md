# Backend analytics (Phase 5)

All endpoints are read-only; no new migrations or frontend changes.

| GET endpoint | Purpose |
| --- | --- |
| /api/analytics/dashboard | One snapshot of KPIs, shipment flow, delivery performance, forecasts and alerts |
| /api/analytics/inventory | Forecasts ordered by risk and cover |
| /api/analytics/inventory/{productId} | One product forecast |
| /api/analytics/alerts | Operational alerts |
| /api/alerts | Existing shipment-only alert contract (unchanged) |

Use the server's forecast once the frontend switches to the analytics endpoints.
Do not combine the old client-side forecast with this forecast.

- Available = on hand minus reservations. Cover uses available stock, so this
  is a conservative forecast of uncommitted demand, not a forecast of actual
  physical depletion or confirmed sales. Demand comes from configured daily
  use, otherwise the weighted gross dispatch volume of the last seven
  completed UTC days (requires at least three days with dispatch activity;
  missing days count as zero). This is not net sales; cancellation adjustments
  are excluded. No usable history/rate means NO_DATA, null cover and no restock advice.
- Projection has days 0–30 (UTC, arrivals scheduled by ceil elapsed days;
  demand is deducted at the end of each day). Past due, explicitly delayed,
  and undated inbound stock is uncertain and excluded from the forecast.
  A date-only purchase order is due by the end of its UTC date. Inbound purchase orders are deduplicated against their linked shipment by
  StockService; a delay does not change unrelated product forecasts.
- Reorder point = max(configured threshold, ceil(daily use × (lead time + 2)
  + safety stock)). CRITICAL means not enough stock to serve a full day's
  estimated demand by the normal lead time, HIGH means available + reliable
  arrivals through lead time is at/below reorder point; otherwise OK.
  stockoutDay/date only report shortages inside the 30-day chart, even if a
  longer lead time produces CRITICAL. Inbound after the risk date cannot
  undo a previous shortage. Unfilled forecast demand is not backlogged.
- Restock advice targets 21 days beyond normal lead time, accounting for
  dependable arrivals in that window, with a minimum of three days of use.
  Quantities round up to packs of 10 and are capped at the largest whole
  pack fitting a database INTEGER. Critical advice suggests expedite using
  the existing half lead-time rule; the forecast does not place orders.
- Alerts are derived, not persisted or acknowledged. Stable IDs use type
  and entity ID. A record can have multiple distinct alerts. Fleet measures
  respect expiry/maintenance eligibility, not just AVAILABLE status.
- Pending orders = Received, Verified, On hold. Open POs exclude Received and
  Cancelled, and include drafts; overdue POs exclude drafts. Delivery on-time
  rate uses only delivered shipments with both actual and expected timestamps.
  Null means no measurable deliveries. Direction counts and delayed counts
  overlap; do not render them as portions of a single pie.
- Dashboard uses a read-only repeatable-read transaction. The global unit
  totals combine product units for operational convenience; they are not
  interchangeable physical units. No location-level stock or currency mixing.

See openapi.yaml for exact response shapes. Validate with the shared PostgreSQL
instance after migrations 008–014 have been applied.
