import test from "node:test";
import assert from "node:assert/strict";
import { completeRoutes, dedupe, fuelFactor, priceRoute, rankRoutes, savingsVsFastest } from "../src/lib/routeScore.js";
import { estimateRoutes, parseOsrm, parseTomTomRoute } from "../src/services/routeProviders.js";
import { describeRequest } from "../src/services/routeOptimizerService.js";
import { VEHICLE_TYPES, findVehicleType, vehicleProfile } from "../src/config/routeConfig.js";

const RATES = { dieselPricePerLitre: 100, petrolPricePerLitre: 110, driverCostPerHour: 100, tollCostPerKm: 2 };
const cand = (id, km, min, tollKm = 0) => ({ id, kind: id, distanceKm: km, durationMin: min, trafficDelayMin: 0, tollKm, geometry: null });

test("fuel factor rises when stuck in slow traffic", () => {
  assert.equal(fuelFactor(60), 1.0);
  assert.ok(fuelFactor(20) > fuelFactor(60));
});

test("priceRoute: fuel, tolls, driver time and total add up", () => {
  const r = priceRoute(cand("a", 120, 120, 50), { kmPerLitre: 10, rates: RATES }); // 60 km/h, factor 1.0
  assert.equal(r.fuelLitres, 12);
  assert.equal(r.fuelCost, 1200);
  assert.equal(r.tollCost, 100);
  assert.equal(r.driverCost, 200);
  assert.equal(r.totalCost, 1500);
});

test("unknown toll data is reported as null and left out of the total", () => {
  const r = priceRoute(cand("a", 100, 100, null), { kmPerLitre: 10, rates: RATES });
  assert.equal(r.tollCost, null);
  assert.equal(r.totalCost, r.fuelCost + r.driverCost);
});

test("rankRoutes labels the fastest, most fuel-efficient and cheapest, and recommends the cheapest", () => {
  const { routes, recommendedRouteId } = rankRoutes(
    [cand("fast", 150, 120, 100), cand("short", 120, 170, 0), cand("mid", 135, 140, 30)],
    { kmPerLitre: 10, rates: RATES }
  );
  const by = (id) => routes.find((r) => r.id === id);
  assert.ok(by("fast").labels.includes("FASTEST"));
  assert.ok(by("short").labels.includes("MOST_FUEL_EFFICIENT"));
  const cheapest = routes.reduce((a, b) => (b.totalCost < a.totalCost ? b : a));
  assert.ok(cheapest.labels.includes("CHEAPEST"));
  assert.equal(recommendedRouteId, cheapest.id);
  assert.equal(routes.filter((r) => r.recommended).length, 1);
});

test("identical roads from different route types are merged", () => {
  assert.equal(dedupe([cand("fastest", 100, 90), cand("eco", 100.2, 90.3), cand("shortest", 80, 120)]).length, 2);
});

test("savingsVsFastest compares the recommended route with the fastest", () => {
  const { routes } = rankRoutes([cand("fast", 150, 120, 100), cand("short", 120, 170, 0)], { kmPerLitre: 10, rates: RATES });
  const s = savingsVsFastest(routes);
  const rec = routes.find((r) => r.recommended);
  if (rec.labels.includes("FASTEST")) assert.equal(s, null);
  else { assert.ok(s.cost > 0); assert.ok(s.minutes > 0); }
});

test("completeRoutes fills in a backend answer that only has raw numbers", () => {
  const out = completeRoutes([{ id: "r1", distanceKm: 100, durationMin: 100, tollKm: 10 }, { id: "r2", distanceKm: 120, durationMin: 90, tollKm: 40 }], { kmPerLitre: 10, rates: RATES });
  assert.equal(out.routes.length, 2);
  assert.ok(out.recommendedRouteId);
  assert.ok(out.routes.every((r) => Array.isArray(r.labels) && r.totalCost > 0));
});

test("TomTom response is parsed: distance, time with traffic, delay and toll km", () => {
  const sample = {
    routes: [{
      summary: { lengthInMeters: 142300, travelTimeInSeconds: 9000, trafficDelayInSeconds: 600 },
      legs: [{ points: [{ latitude: 12.97, longitude: 77.59 }, { latitude: 12.9, longitude: 77.1 }, { latitude: 12.3, longitude: 76.64 }] }],
      sections: [{ startPointIndex: 1, endPointIndex: 2, sectionType: "TOLL_ROAD" }, { startPointIndex: 0, endPointIndex: 2, sectionType: "TRAVEL_MODE" }],
    }],
  };
  const c = parseTomTomRoute(sample, "fastest");
  assert.equal(c.distanceKm, 142.3);
  assert.equal(c.durationMin, 150);
  assert.equal(c.trafficDelayMin, 10);
  assert.equal(c.geometry.length, 3);
  assert.ok(c.tollKm > 50 && c.tollKm < 120, `toll km ${c.tollKm}`);
  assert.equal(parseTomTomRoute({ routes: [] }, "eco"), null);
});

test("OSRM response is parsed with lat/lng order fixed and no toll data", () => {
  const [r] = parseOsrm({ routes: [{ distance: 100000, duration: 6000, geometry: { coordinates: [[77.5, 12.9], [76.6, 12.3]] } }] });
  assert.deepEqual(r.geometry[0], [12.9, 77.5]);
  assert.equal(r.tollKm, null);
  assert.equal(r.durationMin, 100);
});

test("the built-in estimate always gives three different roads", () => {
  const out = rankRoutes(estimateRoutes([12.9716, 77.5946], [12.2958, 76.6394]), { kmPerLitre: 12, rates: RATES });
  assert.equal(out.routes.length, 3);
  assert.ok(out.routes.every((r) => r.distanceKm > 100 && r.distanceKm < 250));
});

test("the request shown on screen matches what is sent", () => {
  assert.deepEqual(describeRequest({ sourceId: 5, destinationId: 1, vehicleType: "Van" }), { method: "POST", path: "/api/routes/optimize", body: { sourceId: 5, destinationId: 1, vehicleType: "Van" } });
  assert.deepEqual(describeRequest({ sourceId: 5, destinationId: 1 }).body, { sourceId: 5, destinationId: 1 });
});

test("vehicle types: only types are offered, each with fuel economy, fuel and toll class", () => {
  assert.deepEqual(VEHICLE_TYPES.map((v) => v.type), ["Bike", "Goods carrier", "Van", "Mini truck", "Truck"]);
  assert.ok(VEHICLE_TYPES.every((v) => v.kmPerLitre > 0 && ["diesel", "petrol"].includes(v.fuel) && v.travelMode));
  assert.equal(findVehicleType("Hovercraft"), undefined);
  assert.equal(vehicleProfile("Hovercraft").type, "Truck", "unknown types fall back to the default");
});

test("a bike burns petrol and pays no toll, a truck burns diesel and pays its own toll rate", () => {
  const c = cand("a", 120, 120, 50); // 60 km/h
  const bike = priceRoute(c, { kmPerLitre: 40, fuelType: "petrol", tollPerKm: 0, rates: RATES });
  assert.equal(bike.fuelLitres, 3);
  assert.equal(bike.fuelCost, 330); // petrol price
  assert.equal(bike.tollCost, 0);
  const truck = priceRoute(c, { kmPerLitre: 6, fuelType: "diesel", tollPerKm: 3.8, rates: RATES });
  assert.equal(truck.fuelCost, 2000); // 20 L x 100
  assert.equal(truck.tollCost, 190);
});
