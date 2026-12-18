# Frontend integration

Run migrations 001–014 before starting this backend. Base URL:
`http://localhost:8080/api`. Set `VITE_USE_MOCK=false` and
`VITE_API_URL=http://localhost:8080/api` in the frontend environment.

All seven modules (`customers`, `suppliers`, `products`, `orders`,
`purchase-orders`, `drivers`, `vehicles`) support GET collection/ID,
POST (201), PUT/PATCH (full or partial), DELETE (204). Read-only fields
echoed from the form are ignored; status strings use the frontend's display
labels. See [openapi.yaml](openapi.yaml) for the complete HTTP contract.
Status/stock transition errors are 409 with the existing JSON error shape.

**Frontend follow-ups**
- Customer/supplier forms should expose optional `locationId` using
  `GET /locations`. Set this before dispatch/shipping. Example:
  `PUT /customers/3` with `{"locationId":2}` (use real IDs).
- Product `available` is editable on creation only; later adjustments use
  `POST /stock-movements` with `{"productId":1,"quantity":-5,"reason":"Stock count"}`.
  Reserved and incoming are server-derived, never sent as authoritative data.
- Partial PO receipt: `POST /purchase-orders/{id}/receive` with
  `{"received":25}` (cumulative quantity, safe to retry).
- Assign a driver and vehicle using `PUT /shipments/{id}/assignment` with
  `{"driverId":1,"vehicleId":1}`; use `GET /drivers/available` and
  `GET /vehicles/available` for selectors.
- Ledger and GPS/status history are read-only apart from manual stock
  adjustments; an audit row cannot be edited/deleted. Stock ledger defaults
  to the first 100 events with optional page/size/productId filters.
- Tracker fields remain backward compatible. GPS updates can include speed,
  heading, accuracy and note; missing telemetry remains null. No real routing
  or telemetry source is invented. Forecast and dashboard endpoints are documented in [ANALYTICS.md](ANALYTICS.md); optional AI is documented in [AI_INTEGRATION.md](AI_INTEGRATION.md).

The service logic requires the documented lifecycle; don't send manual On
delivery driver/vehicle statuses or attempt to delete completed orders.
The frontend ZIP has not been changed. No authentication has been added;
keep the hackathon instance private until access control is implemented.

See [README.md](README.md) for supported profiles and isolated integration tests.
The optional restock `expedite` flag defaults to false when omitted.

Checkpoint 3 supplier scorecards, product offering management, and deadline-aware
recommendations are documented in [SUPPLIER_SCORECARD.md](SUPPLIER_SCORECARD.md).
The existing shipment, inventory, purchase-order and supplier CRUD contracts remain intact.
