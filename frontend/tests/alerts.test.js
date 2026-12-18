import test from "node:test";
import assert from "node:assert/strict";
import { forecast } from "../src/lib/inventoryMath.js";
import { alertHref, buildAlerts, countAlerts, newAlerts } from "../src/lib/alerts.js";

const raw = (o) => ({ id: 1, sku: "X-1", name: "Paper", unit: "reams", onHand: 100, dailyUse: 10, leadTimeDays: 4, inbound: [], ...o });
const alertsFor = (items, shipments = []) => buildAlerts(forecast(items, shipments).items, shipments);

test("healthy stock raises no alerts", () => {
  assert.deepEqual(alertsFor([raw({ onHand: 1000 })]), []);
});

test("stock that runs out before a restock can arrive is a critical stockout forecast", () => {
  const [a] = alertsFor([raw({ onHand: 25 })]); // 2.5 days of cover, lead time 4
  assert.equal(a.kind, "STOCKOUT_RISK");
  assert.equal(a.severity, "critical");
  assert.equal(a.id, "STOCKOUT_RISK-1");
  assert.ok(a.explanation.join(" ").includes("4 days"));
  assert.ok(a.rec && a.rec.expedite, "critical items get an expedited recommendation");
  assert.ok(a.facts.some((f) => f.label === "Supplier lead time" && f.value === "4 days"));
});

test("zero stock is reported as out of stock", () => {
  const [a] = alertsFor([raw({ onHand: 0 })]);
  assert.equal(a.kind, "OUT_OF_STOCK");
  assert.equal(a.severity, "critical");
});

test("reaching the reorder point is a warning, not critical", () => {
  // lead 4 + 2 safety days x 10/day = reorder point 60; 70 on hand lasts 7 days (> lead time)
  const [a] = alertsFor([raw({ onHand: 60 })]);
  assert.equal(a.kind, "REORDER_POINT");
  assert.equal(a.severity, "warning");
});

test("a delayed restock adds its own alert and critical alerts sort first", () => {
  const items = [raw({ id: 1, name: "Zed", onHand: 25 }), raw({ id: 2, name: "Alpha", onHand: 1000 })];
  const ship = [{ id: 9, trackingNumber: "DM-1009", type: "INBOUND", status: "DELAYED", productId: 2, quantity: 300, origin: "Pune", destination: "Bengaluru", note: null }];
  const alerts = alertsFor(items, ship);
  assert.equal(alerts[0].severity, "critical");
  const delayed = alerts.find((a) => a.kind === "RESTOCK_DELAYED");
  assert.equal(delayed.id, "RESTOCK_DELAYED-9");
  assert.equal(delayed.shipmentId, 9);
  assert.deepEqual(countAlerts(alerts), { critical: alerts.filter((a) => a.severity === "critical").length, warning: alerts.filter((a) => a.severity === "warning").length, total: alerts.length });
});

test("alert links open the Inventory tab with the product and alert in the URL", () => {
  const [a] = alertsFor([raw({ id: 7, onHand: 25 })]);
  assert.equal(alertHref(a), "#/inventory/7?alert=STOCKOUT_RISK-7");
});

test("newAlerts only returns alerts that were not seen before", () => {
  const alerts = alertsFor([raw({ id: 1, onHand: 25 }), raw({ id: 2, onHand: 0 })]);
  const seen = new Set([alerts[0].id]);
  assert.equal(newAlerts(seen, alerts).length, 1);
});
