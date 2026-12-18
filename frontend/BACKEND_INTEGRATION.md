# Adding / connecting a module
1. Edit `src/modules/index.js`: one object per screen (path, columns, fields, optional `flow`).
2. Backend: expose `GET/POST /api/<path>` and `GET/PUT/DELETE /api/<path>/{id}` returning JSON rows with an `id`.
   Field names must match the `key`s in columns/fields (rename in the module file, not in components).
3. Set `VITE_USE_MOCK=false`. Delete the matching seed in `src/data/seeds.js` when its endpoint is live.
Stock/order side effects (`mockEffect`) are demo-only; the backend must apply them in real mode.
Shipments + Inventory forecast keep their existing services (shipmentService, inventoryService).

Live-mode notes:
- Customer/supplier location selectors read the existing `GET /locations` catalog. Set a delivery/pickup location before dispatch or PO shipment.
- Initial product stock is set only during creation; subsequent stock adjustments use the backend stock-movement endpoint. Fleet "On delivery" comes from backend assignment.
- Configure `VITE_USE_MOCK=false` and `VITE_API_URL=http://localhost:8080/api` in your local .env and restart Vite. The checked-in example retains mock mode for offline demos.
- Advanced partial receipt, fleet assignment, analytics and AI screens are not wired in this frontend version; their backend contracts are in `../backend/openapi.yaml`.

Supplier reliability (Suppliers page panel): endpoint `GET /api/suppliers/scorecard/view`, response shape and scoring rules are in `SUPPLIER_RELIABILITY.md`.
