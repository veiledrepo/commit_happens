import test from "node:test";
import assert from "node:assert/strict";
import { applyMockStatus, advanceMockShipment } from "../src/lib/mockShipmentMovement.js";
import { mapShipments, showDestination } from "../src/lib/shipmentMapModel.js";

const shipment = (id, status = "IN_TRANSIT") => ({
  id, status, lat: 12, lng: 77, destLat: 13, destLng: 78,
  path: [[12, 77]], updatedAt: "initial",
});

test("manual delivery moves only the chosen shipment to its destination and stops", () => {
  const a = shipment(1);
  const b = shipment(2, "DELAYED");
  const result = [a, b].map((s) => s.id === 1 ? applyMockStatus(s, "DELIVERED", "now") : s);
  assert.deepEqual(result[0], {
    ...a, status: "DELIVERED", lat: 13, lng: 78, path: [[12, 77], [13, 78]], updatedAt: "now",
  });
  assert.equal(result[1], b);
  assert.equal(advanceMockShipment(result[0]), result[0]);
  assert.equal(applyMockStatus(result[0], "DELIVERED"), result[0]);
  assert.equal(applyMockStatus(result[0], "IN_TRANSIT"), result[0]);
});

test("automatic arrival records one exact destination, even if already there", () => {
  for (const current of [{lat: 12.95, lng: 77.95}, {lat: 13, lng: 78}]) {
    const a = { ...shipment(1), ...current, path: [[12, 77], [current.lat, current.lng]] };
    const result = advanceMockShipment(a, "now");
    assert.equal(result.status, "DELIVERED");
    assert.deepEqual(result.path.at(-1), [13, 78]);
    assert.equal(result.path.filter(([lat, lng]) => lat === 13 && lng === 78).length, 1);
    assert.equal(advanceMockShipment(result), result);
  }
});

test("selected delivered pin is green without recoloring other shipments or overlapping routes", () => {
  const delivered = applyMockStatus(shipment(1), "DELIVERED");
  const transit = shipment(2);
  const delayed = shipment(3, "DELAYED");
  const [a, b, c] = mapShipments([delivered, transit, delayed], 1);
  assert.equal(a.color, "#2f855a");
  assert.equal(b.color, "#1d6fd8");
  assert.equal(c.color, "#c2410c");
  assert.deepEqual(a.route, delivered.path);
  assert.deepEqual(b.route, []);
  assert.deepEqual(c.route, []);
  assert.equal(showDestination(delivered), false);
  assert.equal(showDestination(transit), true);
  assert.equal(showDestination({ ...delivered, lat: 12 }), true);
  assert.equal(showDestination(null), false);
});
