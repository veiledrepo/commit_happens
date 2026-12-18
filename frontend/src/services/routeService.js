// Road geometry for the truck simulation (demo mode). With the real backend, the server
// sends lat/lng/path itself, so this file is not used.
// Default: public OSRM demo server (fine for development, not for production).
// Self-host OSRM or point VITE_ROUTING_URL at another OSRM-compatible service.
import { buildRoute } from "../lib/geo.js";

const env = import.meta.env ?? {};
const BASE = (env.VITE_ROUTING_URL ?? "https://router.project-osrm.org").replace(/\/$/, "");
const cache = new Map();

async function fetchRoute([la1, lo1], [la2, lo2]) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 8000);
  try {
    const res = await fetch(`${BASE}/route/v1/driving/${lo1},${la1};${lo2},${la2}?overview=full&geometries=geojson`, { signal: ctrl.signal });
    if (!res.ok) return null;
    const coords = (await res.json()).routes?.[0]?.geometry?.coordinates;
    return coords?.length > 1 ? buildRoute(coords.map(([lng, lat]) => [lat, lng])) : null;
  } catch {
    return null; // offline or blocked: the caller falls back to a straight line
  } finally {
    clearTimeout(timer);
  }
}

// Resolves to a route object, or null (then the shipment moves in a straight line).
export function getRoadRoute(from, to) {
  if (typeof window === "undefined") return Promise.resolve(null); // plain-Node tests
  const key = `${from}|${to}`;
  if (!cache.has(key)) cache.set(key, fetchRoute(from, to).then((r) => { if (!r) cache.delete(key); return r; }));
  return cache.get(key);
}
