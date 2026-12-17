// All shipment data goes through this file. Components never call fetch directly.
import { request, USE_MOCK } from "./http.js";
import * as mock from "./mockBackend.js";

const HOUR = 3600 * 1000;

// Backend JSON (ApiDtos.ShipmentResponse) -> the shape the screens use.
export const toShipment = (api) => ({
  id: api.id,
  trackingNumber: api.trackingNumber,
  type: api.shipmentType ?? "OUTBOUND",
  origin: api.origin,
  destination: api.destination,
  status: api.status,
  delayed: Boolean(api.delayed),
  productId: api.productId,
  productName: api.productName,
  quantity: api.quantity,
  lat: api.lat,
  lng: api.lng,
  destLat: api.destLat,
  destLng: api.destLng,
  createdAt: api.createdAt,
  updatedAt: api.updatedAt,
  expectedDeliveryAt: api.expectedDeliveryAt,
  deliveredAt: api.deliveredAt,
  simulated: Boolean(api.simulated),
  heading: api.heading ?? null, // degrees, 0 = north
  speedKmh: api.speedKmh ?? 0,
  paused: api.paused ?? null, // e.g. "Weigh station stop"
  note: api.note ?? null,
  routed: Boolean(api.routed), // true when the position follows a road route
  plan: api.plan ?? [], // planned road line [[lat,lng],...] (optional)
  path: (api.path ?? []).map((p) => (Array.isArray(p) ? p : [p.lat ?? p.latitude, p.lng ?? p.longitude])),
});

// Current time: the demo clock in demo mode, the real clock with the API.
export const currentTime = () => (USE_MOCK ? mock.demoNow() : Date.now());

// GET /api/shipments (newest first, with route history in "path")
export const getShipments = async () =>
  (await (USE_MOCK ? mock.listShipments() : request("/shipments"))).map(toShipment);

// GET /api/shipments/tracking-number/{number}
export const getShipmentByTracking = async (number) => {
  const n = number.trim().toUpperCase();
  return toShipment(await (USE_MOCK ? mock.shipmentByTracking(n) : request(`/shipments/tracking-number/${encodeURIComponent(n)}`)));
};

// POST /api/shipments. Sending stock out deducts it from inventory straight away.
export const createShipment = async ({ sourceId, destinationId, productId, quantity, etaDays }) => {
  const body = {
    sourceId, destinationId, productId, quantity,
    shipmentType: "OUTBOUND",
    expectedDeliveryAt: new Date(currentTime() + etaDays * 24 * HOUR).toISOString(),
  };
  return toShipment(await (USE_MOCK ? mock.createShipment(body) : request("/shipments", { method: "POST", body })));
};

// PUT /api/shipments/{id}/status. Delivering an inbound shipment adds its stock.
export const updateShipmentStatus = async (id, status) =>
  toShipment(await (USE_MOCK ? mock.setStatus(id, status) : request(`/shipments/${id}/status`, { method: "PUT", body: { status } })));

// DELETE /api/shipments/{id}. Cancelling an outbound shipment returns its stock.
export const cancelShipment = (id) =>
  USE_MOCK ? mock.cancelShipment(id) : request(`/shipments/${id}`, { method: "DELETE" });
