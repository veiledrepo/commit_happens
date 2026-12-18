// Demo-only public OSRM routing and an illustrative offline estimate. Live provider credentials are server-only.
import { distance } from "../lib/geo.js";

const env = import.meta.env ?? {};
const OSRM_BASE = (env.VITE_ROUTING_URL ?? "https://router.project-osrm.org").replace(/\/$/, "");


const TIMEOUT_MS = 9000;
async function getJson(url) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), TIMEOUT_MS);
  try {
    const res = await fetch(url, { signal: ctrl.signal });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

// ---------- TomTom ----------
const norm = (s) => String(s ?? "").toLowerCase().replace(/[^a-z]/g, "");

/** TomTom calculateRoute JSON -> one candidate. Pure, so it is tested with a sample response. */
export function parseTomTomRoute(json, kind) {
  const r = json?.routes?.[0];
  if (!r?.summary) return null;
  const pts = (r.legs ?? []).flatMap((l) => l.points ?? []);
  const geometry = pts.map((p) => [p.latitude, p.longitude]);
  // Toll distance: add up the length of every section marked as a toll road.
  let tollMeters = 0;
  for (const s of r.sections ?? []) {
    if (norm(s.sectionType) !== "tollroad") continue;
    for (let i = s.startPointIndex; i < s.endPointIndex && i + 1 < geometry.length; i++) tollMeters += distance(geometry[i], geometry[i + 1]);
  }
  const sum = r.summary;
  return {
    id: kind, kind, distanceKm: sum.lengthInMeters / 1000, durationMin: sum.travelTimeInSeconds / 60,
    trafficDelayMin: (sum.trafficDelayInSeconds ?? 0) / 60, tollKm: tollMeters / 1000, geometry,
  };
}

// ---------- OSRM ----------
/** OSRM route JSON -> candidates (up to 3 alternatives). No traffic and no toll data. */
export function parseOsrm(json) {
  return (json?.routes ?? []).slice(0, 3).map((r, i) => ({
    id: i === 0 ? "fastest" : `alt${i}`, kind: i === 0 ? "fastest" : "alternative",
    distanceKm: r.distance / 1000, durationMin: r.duration / 60, trafficDelayMin: 0, tollKm: null,
    geometry: (r.geometry?.coordinates ?? []).map(([lng, lat]) => [lat, lng]),
  }));
}
async function osrm([la1, lo1], [la2, lo2]) {
  const found = parseOsrm(await getJson(`${OSRM_BASE}/route/v1/driving/${lo1},${la1};${lo2},${la2}?alternatives=3&overview=full&geometries=geojson`));
  if (found.length === 0) throw new Error("OSRM returned no routes");
  return found;
}

// ---------- Built-in estimate ----------
// No network: great-circle distance x a road factor, three typical road choices. Numbers are rough but consistent,
// so the screen still works in a demo with no internet. The page labels this as an estimate.
const ESTIMATE_PROFILES = [
  { id: "fastest", kind: "fastest", roadFactor: 1.28, avgKmh: 58, tollShare: 0.7 }, // highway: longer, quicker, tolled
  { id: "shortest", kind: "shortest", roadFactor: 1.17, avgKmh: 42, tollShare: 0.05 }, // state roads: shorter, slower
  { id: "eco", kind: "eco", roadFactor: 1.22, avgKmh: 52, tollShare: 0.4 }, // steady mixed route
];
export function estimateRoutes(from, to) {
  const crow = distance(from, to) / 1000;
  return ESTIMATE_PROFILES.map((p) => {
    const km = crow * p.roadFactor;
    return { id: p.id, kind: p.kind, distanceKm: km, durationMin: (km / p.avgKmh) * 60, trafficDelayMin: 0, tollKm: km * p.tollShare, geometry: null };
  });
}

/** Tries TomTom, then OSRM, then the estimate. Always resolves; `note` says why a fallback was used. */
export async function getCandidates(from, to) {
  const notes = ["Demo routes use a public driving profile without live traffic, toll data or vehicle restrictions."];
  try { return { provider: "osrm", candidates: await osrm(from, to), notes }; }
  catch { notes.push("OpenStreetMap routing could not be reached; the alternatives are hypothetical estimates, not actual roads."); }
  return { provider: "estimate", candidates: estimateRoutes(from, to), notes };
}
