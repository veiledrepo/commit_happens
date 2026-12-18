# Checkpoint 4 frontend integration

Set VITE_USE_MOCK=false and VITE_API_URL=http://localhost:8080/api for live mode. Apply backend Liquibase migration 016 before enabling monitoring.

- Shared poller refreshes every 5 seconds using /analytics/inventory, /inventory (inbound details), /shipments, /monitoring/status, /monitoring/alerts and /monitoring/recommendations. Live forecasts, alerts, scores and quantities come from the server. Backend scans on relevant changes and periodically; the monitor shows the last completed scan.
- The bell, dashboard and Inventory page share alerts. Open an alert for affected stock, supporting facts and available actions. Approving a pending recommendation submits the exact supplier and quantity and creates a DRAFT purchase order. It does not automatically dispatch or receive stock. Refetch on conflicts.
- Demo mode keeps local rush/reset and simulated restock actions.
- Delivery routes uses POST /api/routes/optimize with location IDs and vehicle type. Live mode never falls back to browser scoring; provider credentials belong solely in the backend environment (TOMTOM_API_KEY). No key is needed for OSRM or the explicitly identified approximate fallback.
- Route cards, comparison charts and map use the server's labels and costs. Unknown tolls are excluded from estimates. A dashed straight line is not a verified road. Demo-only browser routing uses public OSRM or hypothetical estimates.
- Supplier and route request debug banners are removed; provider and error messages remain visible.
