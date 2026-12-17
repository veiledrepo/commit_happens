// ALL data access lives in this file. Components never call fetch directly.
// When the backend is ready: set VITE_USE_MOCK=false in .env, then adjust
// toShipment() below if the field names differ.
import { cityByName } from "../config/cities.js";

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== "false";
const BASE_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8080/api";

/* ------------------------------------------------------------------ */
/* Adapter: backend JSON  ->  the shape the UI uses                    */
/* Edit ONLY this function when the database columns are finalised.    */
/* ------------------------------------------------------------------ */
export const toShipment = (api) => ({
  id: api.id,
  trackingNumber: api.trackingNumber ?? api.tracking_number,
  origin: api.origin,
  destination: api.destination,
  status: api.status,
  lat: api.lat ?? api.currentLat ?? api.current_lat,
  lng: api.lng ?? api.currentLng ?? api.current_lng,
  destLat: api.destLat ?? api.destination_lat,
  destLng: api.destLng ?? api.destination_lng,
  updatedAt: api.updatedAt ?? api.updated_at,
  // route history: [[lat, lng], ...]
  path: (api.path ?? api.locationUpdates ?? []).map((p) =>
    Array.isArray(p) ? p : [p.lat ?? p.latitude, p.lng ?? p.longitude]
  ),
});

/* ------------------------------------------------------------------ */
/* Real API                                                            */
/* ------------------------------------------------------------------ */
async function request(path, options) {
  const res = await fetch(`${BASE_URL}${path}`, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  if (!res.ok) throw new Error(`Request failed (${res.status})`);
  return res.status === 204 ? null : res.json();
}

const api = {
  list: async () => (await request("/shipments")).map(toShipment),
  create: async ({ destination }) =>
    toShipment(
      await request("/shipments", {
        method: "POST",
        body: JSON.stringify({ origin: "HQ", destination }),
      })
    ),
  setStatus: async (id, status) =>
    request(`/shipments/${id}/status`, {
      method: "PUT",
      body: JSON.stringify({ status }),
    }),
};

/* ------------------------------------------------------------------ */
/* Mock API: fake shipments that leave your HQ and move on their own   */
/* ------------------------------------------------------------------ */
let nextId = 1;
let mockData = [];
let hq = null;
let timer = null;

function makeMock(destName, status, progress = 0) {
  const d = cityByName(destName);
  const lat = hq.lat + (d.lat - hq.lat) * progress;
  const lng = hq.lng + (d.lng - hq.lng) * progress;
  const id = nextId++;
  return {
    id,
    trackingNumber: `DM-${1000 + id}`,
    origin: hq.name,
    destination: destName,
    status,
    lat,
    lng,
    destLat: d.lat,
    destLng: d.lng,
    updatedAt: new Date().toISOString(),
    path: [[hq.lat, hq.lng], [lat, lng]],
  };
}

function tick() {
  mockData = mockData.map((s) => {
    if (s.status === "DELIVERED") return s;
    const step = s.status === "DELAYED" ? 0.03 : 0.12; // degrees per tick
    const dLat = s.destLat - s.lat;
    const dLng = s.destLng - s.lng;
    const dist = Math.hypot(dLat, dLng);
    const arrived = dist <= step;
    const lat = arrived ? s.destLat : s.lat + (dLat / dist) * step;
    const lng = arrived ? s.destLng : s.lng + (dLng / dist) * step;
    return {
      ...s,
      lat,
      lng,
      status: arrived ? "DELIVERED" : s.status,
      updatedAt: new Date().toISOString(),
      path: [...s.path, [lat, lng]],
    };
  });
}

// Called once the browser has told us where "here" is.
export function setHeadquarters(location) {
  if (!USE_MOCK || hq) return;
  hq = location;
  mockData = [
    makeMock("Mysuru", "IN_TRANSIT", 0.3),
    makeMock("Hubballi", "IN_TRANSIT", 0.1),
    makeMock("Mangaluru", "DELAYED", 0.4),
    makeMock("Chennai", "IN_TRANSIT", 0.05),
  ];
  timer = setInterval(tick, 3000);
}

const mockApi = {
  list: async () => mockData.map((s) => ({ ...s })),
  create: async ({ destination }) => {
    const s = makeMock(destination, "IN_TRANSIT", 0);
    mockData = [s, ...mockData];
    return s;
  },
  setStatus: async (id, status) => {
    mockData = mockData.map((s) => (s.id === id ? { ...s, status } : s));
    return null;
  },
};

/* ------------------------------------------------------------------ */
/* What the UI imports                                                 */
/* ------------------------------------------------------------------ */
const impl = USE_MOCK ? mockApi : api;
export const getShipments = () => impl.list();
export const createShipment = (data) => impl.create(data);
export const updateShipmentStatus = (id, status) => impl.setStatus(id, status);
export const isMockMode = USE_MOCK;
