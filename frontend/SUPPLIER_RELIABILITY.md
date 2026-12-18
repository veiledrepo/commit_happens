# Supplier reliability panel
Inventory → Compare suppliers opens the Supplier tab with the product, stockout deadline
and required quantity where available. The panel displays server ordering, ranks,
scores, and recommendation eligibility; it does not calculate live business metrics.

GET /api/suppliers/scorecard/view?productId=3&sortBy=RELIABILITY_AND_TIME&order=DESC&needByDays=7&requiredQuantity=500
- sortBy: RELIABILITY, DELIVERY_TIME, RELIABILITY_AND_TIME
- order: ASC, DESC
- productId optional; needByDays and requiredQuantity require a product.
- Response: sortedBy, order, productId, needByDays, requiredQuantity, mode, weights,
  combinedWeights, recommendedSupplierId, warning, generatedAt, suppliers.
- Supplier rows include name, supplierId, leadTimeDays (estimated), averageDeliveryDays,
  onTimeRate, fillRate, completionRate, ordersConsidered, reliabilityScore, combinedScore,
  confidence, rank, recommended and warnings. Unknown metrics remain null.
- Reliability weights 50/30/20; mode BALANCED 50/50, explicit deadline URGENT 30/70.
  Speed = 100/(1+estimated days). Same-day arrival meets the deadline; no arrival is guaranteed.
- A supplier must have an active offer and known eligible capacity if a required quantity
  is supplied or forecast. Missing history/capacity and invalid pickup location are shown
  as warnings. Use PUT /api/suppliers/{id}/products/{productId} to configure offer terms;
  historical purchases automatically map suppliers when received.
- Existing array GET /api/suppliers/scorecard and GET /api/suppliers/recommendations
  remain supported. See backend/SUPPLIER_SCORECARD.md and backend/openapi.yaml.
- The demo fixtures intentionally simulate purchase history; live mode never uses them.
  Set VITE_USE_MOCK=false and VITE_API_URL=http://localhost:8080/api then restart Vite.
