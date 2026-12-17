# API contract (generated from src/modules/index.js)

Base URL: `VITE_API_URL` (default `http://localhost:8080/api`). JSON only.
Every module exposes the same five calls:

| Call | Path | Body | Response |
|---|---|---|---|
| List | GET `/<path>` | - | array of rows |
| Create | POST `/<path>` | row without id | created row (with id) |
| Update | PUT `/<path>/{id}` | partial or full row | updated row |
| Delete | DELETE `/<path>/{id}` | - | 204 No Content |

Errors: `{ "status": 409, "message": "...", "fields": { "name": "must not be blank" } }` (the frontend shows `message` in a toast).

## Customer Orders  `/orders`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| number | string | required |
| customerId | number | required; id of a row in `customers` |
| productId | number | required; id of a row in `products` |
| quantity | number | required |
| date | string |  |
| status | string | one of: Received, On hold, Rejected |

**Status lifecycle:** Received → Verified → Confirmed → Processing → Packed → Dispatched → Delivered; also Cancelled, Rejected, On hold. The backend should reject invalid jumps with 409.

Example row:
```json
{
  "id": 1,
  "number": "SO-2001",
  "customerId": 1,
  "productId": 1,
  "quantity": 40,
  "status": "Dispatched",
  "date": "2026-12-12"
}
```

## Customers  `/customers`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| name | string | required |
| contact | string |  |
| phone | string |  |
| city | string |  |
| status | string | one of: Active, On hold, Inactive |
| email | string |  |
| locationId | number | id of a row in `customerLocations` |

Example row:
```json
{
  "id": 1,
  "name": "Acme Textiles Pvt Ltd",
  "contact": "Ravi Menon",
  "email": "ravi@acmetex.example",
  "phone": "+91 98450 11001",
  "city": "Bengaluru",
  "status": "Active"
}
```

## Products & Stock  `/products`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| sku | string | required |
| name | string | required |
| category | string |  |
| available | number | creation only |
| reserved | number |  |
| incoming | number |  |
| reorderLevel | number |  |
| price | number |  |
| location | string |  |

Example row:
```json
{
  "id": 1,
  "sku": "PAP-A4-001",
  "name": "A4 Paper Ream",
  "category": "Paper",
  "price": 280,
  "available": 220,
  "reserved": 40,
  "incoming": 500,
  "reorderLevel": 150,
  "location": "A-01",
  "unit": "reams"
}
```

## Suppliers  `/suppliers`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| name | string | required |
| contact | string |  |
| city | string |  |
| leadTimeDays | number |  |
| onTimeRate | number |  |
| status | string | one of: Active, Inactive |
| phone | string |  |
| locationId | number | id of a row in `supplierLocations` |

Example row:
```json
{
  "id": 1,
  "name": "Demo Paper Supplier",
  "contact": "P. Kulkarni",
  "phone": "+91 98220 55001",
  "city": "Pune",
  "leadTimeDays": 4,
  "onTimeRate": 92,
  "status": "Active"
}
```

## Purchase Orders  `/purchase-orders`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| number | string | required |
| supplierId | number | required; id of a row in `suppliers` |
| productId | number | required; id of a row in `products` |
| quantity | number | required |
| received | number |  |
| expected | string |  |
| status | string |  |

**Status lifecycle:** Draft → Sent → Shipped → Received; also Partially received, Cancelled. The backend should reject invalid jumps with 409.

Example row:
```json
{
  "id": 1,
  "number": "PO-3001",
  "supplierId": 1,
  "productId": 1,
  "quantity": 500,
  "expected": "2026-12-22",
  "received": 0,
  "status": "Shipped"
}
```

## Drivers  `/drivers`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| name | string | required |
| phone | string |  |
| licence | string |  |
| status | string | one of: Available, Off duty |

Example row:
```json
{
  "id": 1,
  "name": "Suresh Kumar",
  "phone": "+91 90000 10001",
  "licence": "KA01-2019-1111",
  "status": "On delivery"
}
```

## Vehicles  `/vehicles`

| Field | Type | Notes |
|---|---|---|
| id | number | server-generated |
| reg | string | required |
| type | string | one of: Van, Mini truck, Truck |
| capacityKg | number |  |
| maintenanceDue | string |  |
| status | string | one of: Available, Under maintenance |

Example row:
```json
{
  "id": 1,
  "reg": "KA-01-AB-1234",
  "type": "Mini truck",
  "capacityKg": 1000,
  "status": "On delivery",
  "maintenanceDue": "2027-01-15"
}
```

## Business rules the backend must enforce (the frontend only simulates these)
- Order → **Confirmed**: needs `available >= quantity`, else 409; then available −= qty, reserved += qty.
- Order → **Cancelled/Rejected** from Confirmed/Processing/Packed: release the reservation.
- Order → **Dispatched**: reserved −= qty (and create an OUTBOUND shipment).
- Purchase order → **Received** (or partial): add received qty to product `available`, reduce `incoming`.
- `available`, `reserved`, `incoming` are stored/derived by the server; the client never sets them on orders.

## Existing endpoints (already used by Tracker / Inventory pages)
GET/POST `/shipments`, GET `/shipments/tracking-number/{n}`, PUT `/shipments/{id}/status`, DELETE `/shipments/{id}`,
GET `/inventory`, POST `/restock-shipments`, GET `/locations`, GET `/health`.
**Note:** `/products` is shared. The old catalog code needs `id, name, sku, unit`; the Products module needs the fields above. Return one superset row (add `unit`).
