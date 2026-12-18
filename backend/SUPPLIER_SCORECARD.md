# Checkpoint 3: supplier scorecard

Existing purchase-order columns already hold quantities, sent time, promised date and
receipt time. Migration 015 adds supplier-product offers; historical pairs with a
positive receipt are backfilled without invented price, capacity or lead time.
Manage offers explicitly with PUT /api/suppliers/{id}/products/{productId}.
An inactive offering is excluded from product-filtered results. Leaving maxOrderQuantity
null means capacity is unknown. Cost uses the project's existing INR convention.

GET /api/suppliers/scorecard?productId=1&sortBy=reliability&order=desc
(or sortBy=deliveryTime&order=asc). Omit productId for all suppliers and history.
GET /api/suppliers/{id}/scorecard?productId=1
GET /api/suppliers/{id}/products

PUT /api/suppliers/{id}/products/{productId} replaces offering terms:
{"unitCost":42.50,"leadTimeDays":3,"maxOrderQuantity":500,"active":true}
Use active=false to retire an offering rather than delete history.

Rates are percentages 0–100. Reliability = 50% on-time + 30% quantity fulfilment
+ 20% order completion. Eligible history is fully received, cancelled after sending,
or overdue committed orders (UTC dates). Future open commitments and drafts do not
penalize the supplier. After-send cancellations are counted as incomplete because
fault attribution is not recorded; this is an operational score, not a causal
supplier-fault score. Delivery time is elapsed days from sent_at to full receipt.
Missing ETA data is excluded from the on-time denominator; no measurable data
returns null rather than fabricated 0 or 100. Fewer than 3 measured orders is LOW_SAMPLE.
Null sorting values come last in both directions, ties break by supplier ID.
Rank is display order, not a persisted value. All history is purchase-order based;
legacy standalone inbound shipments have no reliable supplier identity and are not scored.
