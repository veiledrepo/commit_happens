import test from "node:test";
import assert from "node:assert/strict";
import { bufferDays, combinedScore, speedScore, pickRecommended, ratingOf, reliabilityScore, sortRows } from "../src/lib/supplierScore.js";
import { buildScorecardRequest, getSupplierScorecard, toScorecard } from "../src/services/supplierService.js";

test("score weights 50% punctuality, 30% fulfilment and 20% completion, rating bands follow the score", () => {
  assert.equal(reliabilityScore({ onTimeRate: 91, fillRate: 96, completionRate: 94 }), 93.1);
  assert.equal(reliabilityScore({ onTimeRate: 58, fillRate: 74, completionRate: 65 }), 64.2);
  assert.deepEqual([93, 72, 60, 40].map(ratingOf), ["EXCELLENT", "GOOD", "FAIR", "POOR"]);
});

test("reliability sort and delivery-time sort give different orders", async () => {
  const byScore = (await getSupplierScorecard({ productId: 3, sortBy: "RELIABILITY", order: "DESC" })).result;
  const byTime = (await getSupplierScorecard({ productId: 3, sortBy: "DELIVERY_TIME", order: "ASC" })).result;
  assert.deepEqual(byScore.suppliers.map((s) => s.supplierId), [4, 1, 3]);
  assert.deepEqual(byTime.suppliers.map((s) => s.supplierId), [3, 1, 4]);
});

test("the server echoes the sorting it applied, and the request carries it", async () => {
  const { sent, result } = await getSupplierScorecard({ productId: 3, sortBy: "DELIVERY_TIME", order: "DESC", needByDays: 7 });
  assert.equal(sent.url, "/suppliers/scorecard/view?sortBy=DELIVERY_TIME&order=DESC&productId=3&needByDays=7");
  assert.equal(result.sortedBy, "DELIVERY_TIME");
  assert.equal(result.order, "DESC");
  assert.deepEqual(result.suppliers.map((s) => s.rank), [1, 2, 3]);
});

test("empty filters are left out of the request", () => {
  assert.equal(buildScorecardRequest({ sortBy: "RELIABILITY", order: "DESC" }).url, "/suppliers/scorecard/view?sortBy=RELIABILITY&order=DESC");
});

test("recommended supplier balances reliability and speed within deadline", async () => {
  // Urgent weighting favours Demo Paper, which meets the deadline.
  const { result } = await getSupplierScorecard({ productId: 3, sortBy: "RELIABILITY", order: "DESC", needByDays: 7 });
  assert.equal(result.suppliers.find((s) => s.recommended).supplierId, 1);
  assert.equal(bufferDays(7, 7), 0);
  const free = (await getSupplierScorecard({ productId: 3, sortBy: "RELIABILITY", order: "DESC" })).result;
  assert.equal(free.suppliers.find((s) => s.recommended).supplierId, 1);
  assert.equal(free.suppliers.find((s) => s.supplierId === 3).recommended, false);
});

test("nobody is recommended when no supplier can meet the quantity, or when no product is chosen", async () => {
  // All demo offers have a capacity of 1000 units.
  const a4 = (await getSupplierScorecard({ productId: 1, sortBy: "RELIABILITY", order: "DESC", needByDays: 4, requiredQuantity: 2000 })).result;
  assert.ok(a4.suppliers.every((s) => !s.recommended));
  const all = (await getSupplierScorecard({ sortBy: "RELIABILITY", order: "DESC" })).result;
  assert.ok(all.suppliers.every((s) => !s.recommended));
});

test("all products: one averaged row per supplier; inactive suppliers are skipped", async () => {
  const { result } = await getSupplierScorecard({ sortBy: "RELIABILITY", order: "DESC" });
  assert.equal(result.suppliers.length, 4);
  assert.ok(result.suppliers.every((s) => s.productCount >= 4));
});

test("sortRows breaks ties by supplier ID", () => {
  const rows = [
    { name: "B", supplierId: 2, reliabilityScore: 80, leadTimeDays: 5 },
    { name: "A", supplierId: 1, reliabilityScore: 80, leadTimeDays: 5 },
    { name: "C", supplierId: 3, reliabilityScore: 80, leadTimeDays: 3 },
  ];
  assert.deepEqual(sortRows(rows, "RELIABILITY", "DESC").map((r) => r.name), ["A", "B", "C"]);
  assert.equal(pickRecommended([], 5), null);
});

test("combined sort blends reliability and speed", async () => {
  assert.equal(speedScore(1), 50);
  assert.equal(speedScore(9), 10);
  assert.equal(combinedScore({ reliabilityScore: 93, leadTimeDays: 5 }), 54.83);
  const { sent, result } = await getSupplierScorecard({ productId: 3, sortBy: "RELIABILITY_AND_TIME", order: "DESC" });
  assert.equal(result.sortedBy, "RELIABILITY_AND_TIME");
  assert.match(sent.url, /sortBy=RELIABILITY_AND_TIME/);
  // Demo Paper (93, 5 d) beats Kaveri (97, 7 d) and Deccan (64, 3 d) once speed counts.
  assert.deepEqual(result.suppliers.map((s) => s.supplierId), [1, 4, 3]);
});

test("live adapter preserves unknown scores and server recommendations", () => {
  const result=toScorecard({sortedBy:"RELIABILITY",order:"DESC",suppliers:[
    {supplierId:1,name:"New supplier",reliabilityScore:null,combinedScore:null,onTimeRate:null,fillRate:null,recommended:false,leadTimeDays:3,rank:1}
  ]});
  assert.equal(result.suppliers[0].rating,"NO_DATA");
  assert.equal(result.suppliers[0].reliabilityScore,null);
  assert.equal(result.suppliers[0].combinedScore,null);
  assert.equal(result.suppliers[0].recommended,false);
  assert.throws(()=>toScorecard([]),/Invalid supplier scorecard/);
});
test("combined sorting carries requested quantity and deadline", () => {
  const sent=buildScorecardRequest({productId:3,sortBy:"RELIABILITY_AND_TIME",order:"DESC",needByDays:0,requiredQuantity:500});
  assert.match(sent.url,/needByDays=0&requiredQuantity=500/);
});
