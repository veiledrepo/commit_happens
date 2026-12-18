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

## Recommendations and inventory integration

GET /api/suppliers/recommendations?productId=1&mode=URGENT&requiredQuantity=500&deadlineDays=3
Omitted quantity/deadline use the existing inventory forecast's restock quantity
and stockout day, if available. Modes RELIABLE/BALANCED/URGENT use reliability
weights 80/50/30% and speed weights 20/50/70%. Speed score = 100/(1+estimatedDays).
Estimated days are the greater of configured lead time and rounded-up historical
average. Only active suppliers with active offers and pickup locations qualify.
An unknown or insufficient configured capacity, absent reliability history or
missed deadline prevents automatic recommendation; warnings explain exclusions.
Low sample size and configured-only ETA are visible warnings. None of these
estimates is a guarantee of delivery or real-time capacity.

Use recommendedSupplierId with the existing POST /api/purchase-orders to create
a draft, then follow the existing lifecycle. No automatic purchase takes place.
New partial/full PO receipts create missing mappings without overwriting or
reactivating explicitly managed offerings. Standalone legacy restock remains
backward compatible but does not contribute to supplier-specific scores.
Product-scoped POST /api/ai/ask includes up to five ranked supplier candidates
when AI is enabled. Global AI remains unchanged. No contacts, addresses or keys
are sent in this extra context.

## Frontend scorecard view

GET /api/suppliers/scorecard/view supports the frontend's three sorting modes:
RELIABILITY, DELIVERY_TIME (estimated days), RELIABILITY_AND_TIME; ASC or DESC.
Product, needByDays and requiredQuantity are optional; the latter two need a product.
The wrapper echoes actual sorting, forecast-effective deadline and quantity, scoring
weights, combined score, and recommendedSupplierId. Explicit deadline uses URGENT;
otherwise BALANCED. The combined formula and deadline/capacity gating reuse the
recommendation service. The list preserves unknown scores as null in both directions.
No supplier is recommended in the all-products view. Existing REST contracts are unchanged.
