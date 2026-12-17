// Demo mode: an in-memory copy of the Spring Boot backend.
// It returns the same JSON and follows the same stock rules as
// ShipmentService.java and StockService.java, so every screen behaves
// the same way in demo mode and with the real API.
import { forecastDailyUse } from "../predict.js";
import { ApiError } from "./http.js";

const HOUR = 3600 * 1000;
const DAY = 24 * HOUR;
const TICK_MS = 3000;
export const DEMO_HOURS_PER_TICK = 3; // demo time runs 1 hour per real second
const RUSH_FACTOR = 2;

// Same first four locations as the seed migration 005, supplier as in 007.
const LOCATIONS = [
  { id: 1, name: "Bengaluru Warehouse", type: "WAREHOUSE", address: "Peenya Industrial Area, Bengaluru", latitude: 12.9716, longitude: 77.5946 },
  { id: 2, name: "Mysuru Store", type: "STORE", address: "Mysuru, Karnataka", latitude: 12.2958, longitude: 76.6394 },
  { id: 3, name: "Hubballi Distribution Center", type: "DISTRIBUTION_CENTER", address: "Hubballi, Karnataka", latitude: 15.3647, longitude: 75.124 },
  { id: 4, name: "Chennai Warehouse", type: "WAREHOUSE", address: "Chennai, Tamil Nadu", latitude: 13.0827, longitude: 80.2707 },
  { id: 5, name: "Demo Paper Supplier", type: "SUPPLIER", address: "Pune, Maharashtra", latitude: 18.5204, longitude: 73.8567 },
  { id: 6, name: "Mangaluru Store", type: "STORE", address: "Mangaluru, Karnataka", latitude: 12.9141, longitude: 74.856 },
  { id: 7, name: "Hyderabad Store", type: "STORE", address: "Hyderabad, Telangana", latitude: 17.385, longitude: 78.4867 },
  { id: 8, name: "Kochi Store", type: "STORE", address: "Kochi, Kerala", latitude: 9.9312, longitude: 76.2673 },
];

const PRODUCTS = [
  { id: 1, name: "A4 Paper Ream", sku: "PAP-A4-001", unit: "reams" },
  { id: 2, name: "Printer Toner", sku: "TON-BLK-002", unit: "boxes" },
  { id: 3, name: "Legal Pads", sku: "LGL-PAD-003", unit: "packs" },
  { id: 4, name: "Cardstock", sku: "CRD-STK-004", unit: "packs" },
  { id: 5, name: "Envelopes", sku: "ENV-STD-005", unit: "boxes" },
  { id: 6, name: "Letter Paper", sku: "LTR-PAP-006", unit: "reams" },
  { id: 7, name: "Glossy Photo Paper", sku: "PHO-GLS-007", unit: "packs" },
  { id: 8, name: "Sticky Notes", sku: "STK-NTS-008", unit: "packs" },
];

// Last 7 days of use, oldest first. predict.js turns this into daily use.
const week = (base) => [0.88, 0.93, 0.9, 1.0, 0.98, 1.05, 1.04].map((f) => Math.round(base * f));
const STOCK = [
  { productId: 1, onHand: 220, leadTimeDays: 4, history: week(55) },
  { productId: 2, onHand: 30, leadTimeDays: 6, history: week(6) },
  { productId: 3, onHand: 230, leadTimeDays: 6, history: week(30) },
  { productId: 4, onHand: 300, leadTimeDays: 7, history: week(35) },
  { productId: 5, onHand: 1200, leadTimeDays: 5, history: week(60) },
  { productId: 6, onHand: 260, leadTimeDays: 7, history: week(14) },
  { productId: 7, onHand: 400, leadTimeDays: 5, history: week(40) },
  { productId: 8, onHand: 900, leadTimeDays: 3, history: week(25) },
];

// [type, from, to, product, quantity, left how many hours ago, due in how many hours, status]
const SEED = [
  ["OUTBOUND", 1, 2, 1, 40, 10, 14, "IN_TRANSIT"],
  ["OUTBOUND", 1, 3, 2, 5, 6, 30, "IN_TRANSIT"],
  ["OUTBOUND", 1, 6, 3, 60, 20, 10, "DELAYED"],
  ["TRANSFER", 1, 4, 4, 50, 2, 22, "IN_TRANSIT"],
  ["INBOUND", 5, 1, 1, 500, 24, 120, "IN_TRANSIT"],
  ["INBOUND", 5, 1, 7, 300, 48, 72, "IN_TRANSIT"],
];

let state = null;
let timer = null;

const iso = (ms) => (ms == null ? null : new Date(ms).toISOString());
const location = (id) => LOCATIONS.find((l) => l.id === id);
const product = (id) => PRODUCTS.find((p) => p.id === id);

function requireLocation(id) {
  const l = location(id);
  if (!l) throw new ApiError(`Location not found: ${id}`, 404);
  return l;
}
function requireProduct(id) {
  const p = product(id);
  if (!p) throw new ApiError(`Product not found: ${id}`, 404);
  return p;
}
function requireShipment(id) {
  const s = state.shipments.find((x) => x.id === Number(id));
  if (!s) throw new ApiError(`Shipment not found: ${id}`, 404);
  return s;
}

// Same rule as StockService.adjust: stock never goes below zero.
function adjust(productId, delta) {
  const row = state.stock.get(productId);
  if (row.onHand + delta < 0) throw new ApiError(`Insufficient stock for product ${productId}`, 409);
  row.onHand += delta;
}

function place(s) {
  const a = location(s.sourceId);
  const b = location(s.destinationId);
  s.lat = a.latitude + (b.latitude - a.latitude) * s.progress;
  s.lng = a.longitude + (b.longitude - a.longitude) * s.progress;
  s.path.push([s.lat, s.lng]);
}

// Same rule as ShipmentService.completeDelivery: a delivered shipment sits
// exactly at its destination, and inbound stock is added once.
function deliver(s) {
  const dest = location(s.destinationId);
  s.lat = dest.latitude;
  s.lng = dest.longitude;
  const last = s.path.at(-1);
  if (last[0] !== s.lat || last[1] !== s.lng) s.path.push([s.lat, s.lng]);
  s.status = "DELIVERED";
  s.deliveredAt = state.now;
  s.updatedAt = state.now;
  if (s.type === "INBOUND") adjust(s.productId, s.quantity);
}

function addShipment({ type, sourceId, destinationId, productId, quantity, eta, departedAt, status = "IN_TRANSIT" }) {
  const id = state.nextId++;
  const src = location(sourceId);
  const s = {
    id, trackingNumber: `DM-${1000 + id}`, type, sourceId, destinationId, productId, quantity, status,
    createdAt: departedAt, updatedAt: state.now, eta, deliveredAt: null, progress: 0,
    lat: src.latitude, lng: src.longitude, path: [[src.latitude, src.longitude]],
  };
  state.shipments.push(s);
  return s;
}

function fresh() {
  const now = Date.now();
  state = { now, nextId: 1, rush: false, shipments: [], stock: new Map(STOCK.map((r) => [r.productId, { ...r, history: [...r.history] }])) };
  for (const [type, sourceId, destinationId, productId, quantity, ago, due, status] of SEED) {
    const s = addShipment({ type, sourceId, destinationId, productId, quantity, status, departedAt: now - ago * HOUR, eta: now + due * HOUR });
    s.progress = ago / (ago + due);
    place(s);
  }
}

// Every tick: move the demo clock forward and move each shipment along its route.
// A shipment marked DELAYED moves at a quarter of its normal speed.
function tick() {
  state.now += DEMO_HOURS_PER_TICK * HOUR;
  for (const s of state.shipments) {
    if (s.status === "DELIVERED") continue;
    const travel = Math.max(HOUR, (s.eta ?? s.createdAt + 2 * DAY) - s.createdAt);
    const speed = s.status === "DELAYED" ? 0.25 : 1;
    s.progress = Math.min(1, s.progress + (speed * DEMO_HOURS_PER_TICK * HOUR) / travel);
    s.updatedAt = state.now;
    if (s.progress >= 1) deliver(s);
    else place(s);
  }
}

function start() {
  if (!state) fresh();
  if (!timer) {
    timer = setInterval(tick, TICK_MS);
    timer.unref?.(); // lets tests in Node finish; does nothing in the browser
  }
}
if (import.meta.hot) import.meta.hot.dispose(() => clearInterval(timer));

// Same JSON as ApiDtos.ShipmentResponse. Overdue shipments show as DELAYED, like the backend.
function dto(s) {
  const src = location(s.sourceId);
  const dest = location(s.destinationId);
  const delayed = s.status === "DELAYED" || (s.status !== "DELIVERED" && s.eta != null && s.eta < state.now);
  return {
    id: s.id, trackingNumber: s.trackingNumber, origin: src.name, destination: dest.name,
    status: delayed ? "DELAYED" : s.status, lat: s.lat, lng: s.lng,
    destLat: dest.latitude, destLng: dest.longitude, updatedAt: iso(s.updatedAt),
    path: s.path.map((p) => [...p]), shipmentType: s.type, sourceId: s.sourceId, destinationId: s.destinationId,
    productId: s.productId, productName: product(s.productId).name, quantity: s.quantity,
    createdAt: iso(s.createdAt), expectedDeliveryAt: iso(s.eta), deliveredAt: iso(s.deliveredAt),
    delayed, customer: dest.name, simulated: true,
  };
}

const leadTime = (productId) => state.stock.get(productId).leadTimeDays;

// Same checks, in the same order, as ShipmentService.createInternal.
function createInternal({ sourceId, destinationId, productId, quantity, type, eta }) {
  if (sourceId === destinationId) throw new ApiError("Source and destination must differ", 400);
  if (!(quantity > 0)) throw new ApiError("Quantity must be positive", 400);
  requireLocation(sourceId);
  requireLocation(destinationId);
  requireProduct(productId);
  if (eta != null && eta < state.now - 5000) throw new ApiError("Expected delivery cannot be in the past", 400);
  if (type === "INBOUND" && eta == null) eta = state.now + leadTime(productId) * DAY;
  if (type === "OUTBOUND") adjust(productId, -quantity);
  return addShipment({ type, sourceId, destinationId, productId, quantity, eta, departedAt: state.now });
}

/* ---- The "endpoints" (same names as the real API calls in the services) ---- */

export async function listLocations() { start(); return LOCATIONS.map((l) => ({ ...l })); }
export async function listProducts() { start(); return PRODUCTS.map((p) => ({ ...p })); }
export function demoNow() { start(); return state.now; }

export async function listShipments() {
  start();
  return [...state.shipments].sort((a, b) => b.id - a.id).map(dto);
}

export async function shipmentByTracking(number) {
  start();
  const s = state.shipments.find((x) => x.trackingNumber === number);
  if (!s) throw new ApiError("Tracking number not found", 404);
  return dto(s);
}

export async function createShipment({ sourceId, destinationId, productId, quantity, shipmentType, expectedDeliveryAt }) {
  start();
  if (sourceId == null || destinationId == null || productId == null || quantity == null) {
    throw new ApiError("sourceId, destinationId, productId and quantity are required", 400);
  }
  const eta = expectedDeliveryAt ? Date.parse(expectedDeliveryAt) : null;
  return dto(createInternal({ sourceId, destinationId, productId, quantity, type: shipmentType ?? "OUTBOUND", eta }));
}

export async function setStatus(id, next) {
  start();
  if (!["IN_TRANSIT", "DELAYED", "DELIVERED"].includes(next)) throw new ApiError("Invalid JSON or enum/date value", 400);
  const s = requireShipment(id);
  if (s.status === "DELIVERED") {
    if (next === "DELIVERED") return dto(s);
    throw new ApiError("Delivered shipments cannot be reopened", 409);
  }
  if (s.status === next) return dto(s);
  if (next === "DELIVERED") deliver(s);
  else { s.status = next; s.updatedAt = state.now; }
  return dto(s);
}

export async function cancelShipment(id) {
  start();
  const s = requireShipment(id);
  if (s.status === "DELIVERED") throw new ApiError("Delivered shipment history must be retained", 409);
  if (s.type === "OUTBOUND") adjust(s.productId, s.quantity);
  state.shipments = state.shipments.filter((x) => x !== s);
  return null;
}

// Same rules as ShipmentService.restock.
export async function restock({ productId, quantity, expedite, sourceId, destinationId }) {
  start();
  requireProduct(productId);
  if (requireLocation(sourceId).type !== "SUPPLIER") throw new ApiError("Restock source must be a SUPPLIER", 400);
  if (requireLocation(destinationId).type !== "WAREHOUSE") throw new ApiError("Restock destination must be a WAREHOUSE", 400);
  const lead = leadTime(productId);
  const days = expedite ? Math.max(1, Math.ceil(lead / 2)) : lead;
  return dto(createInternal({ sourceId, destinationId, productId, quantity, type: "INBOUND", eta: state.now + days * DAY }));
}

// Same JSON as ApiDtos.InventoryResponse. Inbound stock comes from INBOUND
// shipments that are not delivered yet, exactly like StockService.list.
export async function listInventory() {
  start();
  return PRODUCTS.map((p) => {
    const row = state.stock.get(p.id);
    const inbound = state.shipments
      .filter((s) => s.type === "INBOUND" && s.status !== "DELIVERED" && s.productId === p.id && s.eta != null)
      .sort((a, b) => a.eta - b.eta)
      .map((s) => ({ shipmentId: s.id, quantity: s.quantity, etaDays: Math.max(0, Math.ceil((s.eta - state.now) / DAY)), expectedDeliveryAt: iso(s.eta) }));
    const forecast = Math.round(forecastDailyUse(row.history));
    return {
      id: p.id, sku: p.sku, name: p.name, unit: p.unit, onHand: row.onHand,
      dailyUse: state.rush ? forecast * RUSH_FACTOR : forecast,
      leadTimeDays: row.leadTimeDays, inbound, updatedAt: iso(state.now),
    };
  });
}

// Demo-only controls (the Inventory page hides them when the real API is used).
export const RUSH_MULTIPLIER = RUSH_FACTOR;
export function isRushActive() { start(); return state.rush; }
export async function simulateRush() { start(); state.rush = true; }
export async function resetDemo() { fresh(); }
// Moves the demo clock one tick straight away. Used by the tests.
export const advanceDemoClock = () => { start(); tick(); };
