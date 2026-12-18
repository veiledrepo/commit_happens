// Run with: npm.cmd test
import test from "node:test";
import assert from "node:assert/strict";
import * as api from "../src/services/mockBackend.js";
import { mapShipments, showDestination } from "../src/lib/shipmentMapModel.js";

const byId = async (id) => (await api.listShipments()).find((s) => s.id === id);
const stockOf = async (productId) => (await api.listInventory()).find((i) => i.id === productId).onHand;

test("manual delivery moves only the chosen shipment to its destination and stops", async () => {
  await api.resetDemo();
  const other = await byId(2);
  const d = await api.setStatus(1, "DELIVERED");
  assert.equal(d.status, "DELIVERED");
  assert.deepEqual([d.lat, d.lng], [d.destLat, d.destLng]);
  assert.deepEqual(d.path.at(-1), [d.destLat, d.destLng]);
  const after = await byId(2);
  assert.deepEqual([after.lat, after.lng], [other.lat, other.lng]);
  assert.deepEqual((await api.setStatus(1, "DELIVERED")).path, d.path); // delivering again changes nothing
  await assert.rejects(api.setStatus(1, "IN_TRANSIT"), /cannot be reopened/);
});

test("automatic arrival records one exact destination point", async () => {
  await api.resetDemo();
  for (let i = 0; i < 6; i++) api.advanceDemoClock(); // 18 demo hours; DM-1001 is due in 14
  const s = await byId(1);
  assert.equal(s.status, "DELIVERED");
  assert.deepEqual([s.lat, s.lng], [s.destLat, s.destLng]);
  assert.equal(s.path.filter(([a, b]) => a === s.destLat && b === s.destLng).length, 1);
});

test("an inbound restock adds its stock exactly once", async () => {
  await api.resetDemo();
  const before = await stockOf(1);
  await api.setStatus(5, "DELIVERED"); // DM-1005: 500 A4 reams from the supplier
  await api.setStatus(5, "DELIVERED");
  assert.equal(await stockOf(1), before + 500);
});

test("stock never goes below zero", async () => {
  await api.resetDemo();
  const body = { sourceId: 1, destinationId: 2, productId: 2, quantity: 100000, shipmentType: "OUTBOUND" };
  await assert.rejects(api.createShipment(body), /Insufficient stock/);
});

test("selected delivered pin is green without recoloring other shipments or overlapping routes", () => {
  const ship = (id, status) => ({ id, status, lat: 12, lng: 77, destLat: 13, destLng: 78, path: [[12, 77]] });
  const delivered = { ...ship(1, "DELIVERED"), lat: 13, lng: 78, path: [[12, 77], [13, 78]] };
  const [a, b, c] = mapShipments([delivered, ship(2, "IN_TRANSIT"), ship(3, "DELAYED")], 1);
  assert.equal(a.color, "#2f855a");
  assert.equal(b.color, "#1d6fd8");
  assert.equal(c.color, "#c2410c");
  assert.deepEqual(a.route, delivered.path);
  assert.deepEqual(b.route, []);
  assert.deepEqual(c.route, []);
  assert.equal(showDestination(delivered), false);
  assert.equal(showDestination(ship(2, "IN_TRANSIT")), true);
  assert.equal(showDestination({ ...delivered, lat: 12 }), true);
  assert.equal(showDestination(null), false);
});
