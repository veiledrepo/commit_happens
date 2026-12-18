# CP4 automated monitoring

The backend scans the existing CP2 stock forecast and CP3 supplier scorecard. No AI key is required. The scheduler runs even without a browser. Successful relevant HTTP mutations mark the next scan due (checked every second); otherwise the default interval is 30 seconds. Direct DB edits and background changes are detected on periodic scans. This is near-real-time polling, not a WebSocket push feed.

## Configuration
Apply Liquibase change 016 once (`LIQUIBASE_ENABLED=true`) before starting monitoring.
- `MONITORING_ENABLED=true` (default) enables automatic scans; false keeps manual scans available.
- `MONITORING_INTERVAL_MS=30000` (minimum 5000).
- The frontend can poll status, alerts and recommendations every 3–5 seconds.
- Existing `/api/alerts` and `/api/analytics/alerts` are unchanged.

## API contract
All timestamps are ISO UTC; IDs are numeric. The three lists return JSON arrays, not wrapped objects. All endpoints use the existing /api base.
| Method | URL | Response |
|---|---|---|
| GET | /monitoring/status | Status below |
| GET | /monitoring/alerts?status=OPEN&limit=100 | Alert[] (OPEN, RESOLVED, ALL) |
| GET | /monitoring/history?limit=30 | Run[], newest first |
| POST | /monitoring/run | Run (manual scan; 409 if another run/approval owns lock) |
| GET | /monitoring/recommendations?status=PENDING&limit=100 | Recommendation[] (PENDING, APPROVED, SUPERSEDED, ALL) |
| POST | /monitoring/recommendations/{id}/approve | Recommendation with APPROVED status and purchaseOrderId |

Status example:
```json
{"enabled":true,"intervalMs":30000,"lastRun":{"id":1,"triggerType":"CHANGE","startedAt":"2026-12-18T05:30:00Z","finishedAt":"2026-12-18T05:30:01Z","status":"SUCCESS","productsChecked":8,"activeAlerts":2,"pendingRecommendations":1,"error":null},"activeAlerts":2,"pendingRecommendations":1}
```

Alert example:
```json
{"id":1,"alertKey":"STOCKOUT_RISK:3","type":"STOCKOUT_RISK","severity":"CRITICAL","entityType":"PRODUCT","entityId":3,"reference":"PAP-A4-001","message":"Estimated stock shortage; review the restock recommendation.","status":"OPEN","firstSeenAt":"2026-12-18T05:30:00Z","lastSeenAt":"2026-12-18T05:30:00Z","resolvedAt":null}
```
Types are STOCKOUT_RISK, REORDER_LEVEL, INBOUND_ETA_UNCERTAIN, SHIPMENT_DELAYED, ORDER_OVERDUE, PURCHASE_ORDER_OVERDUE, DRIVER_LICENCE_EXPIRED and VEHICLE_MAINTENANCE_DUE. Severity = CRITICAL, HIGH, WARNING. Alert id stays stable while open and a new episode is created if the condition recurs after resolution.

Recommendation example:
```json
{"id":2,"productId":3,"productName":"A4 copy paper","supplierId":7,"supplierName":"Paper supplier","quantity":220,"deadlineDays":4,"estimatedDeliveryDays":2,"risk":"CRITICAL","warning":null,"status":"PENDING","createdAt":"2026-12-18T05:30:00Z","updatedAt":"2026-12-18T05:30:00Z","purchaseOrderId":null,"approvedAt":null}
```
Approve with `{"supplierId":7,"quantity":220}` (both required). The submitted values must still match the pending recommendation and the live forecast/ranking. On success it creates a **DRAFT** purchase order, never sends it. Retrying the same approval returns the existing draft reference. A concurrent scan/approval or changed forecast returns 409; refetch or run monitoring again. Supplier/ETA can be null if no supplier is eligible; disable approval in that case. No recommendations are generated from unknown demand, and existing open purchase orders (including drafts) suppress new proposals to avoid duplicate purchases. A stale pending proposal becomes SUPERSEDED when risk clears or an open purchase order exists. User can still manually create a purchase order through the existing UI.

Monitoring is server-wide; PostgreSQL transaction locks and partial unique indexes prevent concurrent scans creating duplicate rows. It does not change inventory on approval. Monitoring history is retained; list limits are 1–500. No automatic history pruning is performed.
