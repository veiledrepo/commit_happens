# Supplier reliability check

Inventory page -> **Check supplier reliability** (or **Find reliable suppliers** on a restock recommendation) opens the
Suppliers page with a reliability panel above the table. The manager filters by product, sorts by reliability score or
delivery time, and sees each supplier rated with a bar chart and a score donut.

The sorting is **sent to the server** and the server **echoes what it applied**. The panel shows both, so the manager
and the server always agree on which sorting was used (the banner turns amber if the echo does not match the request).

## Screen URL (state lives in the URL, so views can be bookmarked)

`#/m/suppliers?product=3&sort=RELIABILITY&order=DESC&needBy=7&from=inventory`

| param | meaning |
| --- | --- |
| `product` | product id to filter by. Missing = all products (one averaged row per supplier) |
| `sort` | `DELIVERY_TIME` ("Reliability by time"), `RELIABILITY` ("Reliability by score", default) or `RELIABILITY_AND_TIME` ("Reliability by score and time") |
| `order` | `ASC` or `DESC` (default: `DESC` for reliability, `ASC` for delivery time) |
| `needBy` | days until the product stocks out, set by the Inventory page. Optional |
| `from` | `inventory` shows a "Back to Inventory" link |

## API the screen calls

```
GET /api/suppliers/scorecard?productId=3&sortBy=RELIABILITY&order=DESC&needByDays=7
```

All parameters are optional except `sortBy` and `order` (the frontend always sends them). Unknown `sortBy`/`order`
values should return 400 in the usual `ApiExceptionHandler` shape, never silently fall back to another sorting.

```json
{
  "sortedBy": "RELIABILITY",
  "order": "DESC",
  "productId": 3,
  "needByDays": 7,
  "generatedAt": "2026-12-18T04:26:17Z",
  "weights": { "onTime": 0.6, "fillRate": 0.4 },
  "suppliers": [
    {
      "supplierId": 4, "name": "Kaveri Stationery Co.", "city": "Mysuru",
      "leadTimeDays": 7, "onTimeRate": 96, "fillRate": 98, "ordersConsidered": 10,
      "productCount": 1, "reliabilityScore": 97, "rating": "EXCELLENT", "rank": 1, "recommended": false
    }
  ]
}
```

* `sortedBy` / `order` must be what the server **actually applied**. The panel compares them with what was sent.
* The list must already be sorted. The frontend shows it in the order received and does not re-sort.
* Required per supplier: `supplierId`, `name`, `leadTimeDays`, `onTimeRate`, `fillRate`. Everything else is optional:
  if `reliabilityScore`, `rating`, `rank` or `recommended` are missing the frontend fills them in with the same rules
  (`src/lib/supplierScore.js`), so the backend can start with raw stats only and add the rest later.
* `weights` is optional. When sent, the legend and the score use it. `productCount` is only needed for the all-products view.
* Only include suppliers with at least one completed purchase order for the product. Do not invent a rate
  (this matches `PartnerService.supplierOnTimeRate`, which returns null when there is no history).

## Rules (one place: `src/config/reliabilityConfig.js`)

* Reliability score (0-100) = `0.6 x on-time % + 0.4 x fill rate %`, rounded.
* Ratings: Excellent 85+, Good 70+, Fair 55+, Poor below 55.
* Sort by `RELIABILITY` uses `reliabilityScore`, by `DELIVERY_TIME` uses `leadTimeDays`, by `RELIABILITY_AND_TIME` uses `combinedScore`. Ties: lead time (or, for `DELIVERY_TIME`, reliability score), then name.
* `combinedScore` = `0.7 x reliabilityScore + 0.3 x speedScore`. `speedScore` = 100 for a 1-day lead time, minus 12.5 per extra day, never below 0 (so 9+ days = 0). The server may send `combinedScore`; if missing the frontend computes it.
* Recommended (only when `productId` is given): the most reliable supplier with score >= 70 that arrives at least 1 day
  before the stockout (`needByDays - leadTimeDays >= 1`). With no `needByDays`, the most reliable supplier with score >= 70.
  If nobody qualifies nobody is recommended, and the screen says so.

## Where the numbers come from in the backend

Everything can be derived from `purchase_orders`, which already has `supplier_id`, `product_id`, `quantity`,
`received_quantity`, `order_date`, `expected_date`, `received_at` and `status`:

* **on-time %** = RECEIVED orders with `received_at <= expected_date`, divided by all RECEIVED orders (same rule as `supplierOnTimeRate`).
* **fill rate** = `sum(received_quantity) / sum(quantity)` over those orders.
* **leadTimeDays** = average of `received_at - order_date` in days over those orders. Fall back to `suppliers.lead_time_days` if you want suppliers without history to show up (then also send `ordersConsidered: 0`).
* **supplier-product mapping** = the distinct `(supplier_id, product_id)` pairs in `purchase_orders`. This needs no new table.
  If suppliers must be listed before their first order, add a `supplier_products(supplier_id, product_id, lead_time_days)` table in a new Liquibase changeset (015).
* Suggested place: `SupplierScorecardService` (new) used by a `GET /api/suppliers/scorecard` method in `SupplierController`.
  Keep `/scorecard` declared before `/{id}` or Spring will try to parse "scorecard" as an id.

## Switching from demo data to the real endpoint

1. Build the endpoint above.
2. Set `VITE_USE_MOCK=false` in `.env`. `src/services/supplierService.js` then calls the API; nothing else changes.
3. Delete `src/services/mock/scorecardMock.js` and `supplierProducts` (plus the two extra suppliers) in `src/data/seeds.js` when no longer needed.
4. Check: change the sorting on the screen and confirm the banner says "The server confirmed this sorting".

## Files

* `src/config/reliabilityConfig.js` weights, bands, sort options
* `src/lib/supplierScore.js` pure scoring, sorting and recommendation functions
* `src/services/supplierService.js` the only place that builds the request / adapts the response
* `src/services/mock/scorecardMock.js` demo server returning the same JSON as the API
* `src/hooks/useSupplierScorecard.js`, `src/components/SupplierReliability.jsx`, `ReliabilityBarChart.jsx`, `ScoreDonut.jsx`, `src/styles/supplier-reliability.css`
* `src/pages/ResourcePage.jsx` shows the panel for any module with `panel: "supplier-reliability"`; `src/modules/index.js` sets it on Suppliers
* `src/pages/Inventory.jsx`, `src/components/Recommendations.jsx` the buttons
* `tests/supplierScore.test.js`
