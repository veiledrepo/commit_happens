// Delivery route optimizer (Checkpoint 4). The screen sends a SOURCE and a DESTINATION (and optionally the vehicle);
// the answer is the fastest, most fuel-efficient and cheapest road, plus which one to take.
//
//   Live API : POST /api/routes/optimize   { sourceId, destinationId, vehicleType? }    (see ROUTE_OPTIMIZER_API.md)
//   Only demo mode computes an illustrative result in the browser.
import { ApiError, request, USE_MOCK } from "./http.js";
import { getCatalog } from "./catalogService.js";
import { rankRoutes } from "../lib/routeScore.js";
import { DEFAULT_VEHICLE, RATES, VEHICLE_TYPES, findVehicleType, vehicleProfile } from "../config/routeConfig.js";
import { getCandidates } from "./routeProviders.js";

export const isMockMode = USE_MOCK;
const ENDPOINT = "/routes/optimize";

// Build the request body for the server.
export const describeRequest = ({ sourceId, destinationId, vehicleType }) => ({
  method: "POST", path: `/api${ENDPOINT}`, body: { sourceId, destinationId, ...(vehicleType ? { vehicleType } : {}) },
});

const cache = new Map(); // same pair + vehicle within 10 minutes reuses the provider answer (saves API quota)
const CACHE_MS = 10 * 60 * 1000;

/** Locations, vehicle types and sensible defaults (supplier -> our warehouse, truck) for the form. */
export async function getRouteOptions() {
  const catalog = await getCatalog();
  return {
    locations: catalog.locations, vehicleTypes: VEHICLE_TYPES.map((v) => v.type),
    defaults: { from: catalog.supplier?.id ?? null, to: catalog.warehouse?.id ?? null, vehicleType: DEFAULT_VEHICLE },
  };
}

async function computeHere(body) {
  const { locations } = await getCatalog();
  const from = locations.find((l) => l.id === body.sourceId);
  const to = locations.find((l) => l.id === body.destinationId);
  if (!from || !to) throw new ApiError("Pick a source and a destination from the list.", 400);
  if (from.id === to.id) throw new ApiError("Source and destination must differ.", 400);
  if (body.vehicleType && !findVehicleType(body.vehicleType)) throw new ApiError(`Unknown vehicle type: ${body.vehicleType}`, 400);
  const profile = vehicleProfile(body.vehicleType);

  const key = `${from.id}|${to.id}|${profile.travelMode}`;
  let found = cache.get(key);
  if (!found || Date.now() - found.at > CACHE_MS) {
    found = { at: Date.now(), ...(await getCandidates([from.latitude, from.longitude], [to.latitude, to.longitude], { travelMode: profile.travelMode })) };
    if (found.provider !== "estimate") cache.set(key, found);
  }
  const vehicle = { type: profile.type, kmPerLitre: profile.kmPerLitre, fuelType: profile.fuel, tollPerKm: profile.tollPerKm };
  const { routes, recommendedRouteId } = rankRoutes(found.candidates, { kmPerLitre: vehicle.kmPerLitre, fuelType: vehicle.fuelType, tollPerKm: vehicle.tollPerKm, rates: RATES });
  return {
    provider: found.provider, generatedAt: new Date().toISOString(), source: from, destination: to,
    vehicle, assumptions: { ...RATES, kmPerLitre: vehicle.kmPerLitre, fuelType: vehicle.fuelType, tollPerKm: vehicle.tollPerKm }, routes, recommendedRouteId, notes: found.notes,
  };
}

// The live API owns all ranking, costs and provider choices. Adapt presentation only.
export function adaptServerRoute(resp, locations, body) {
  const source = locations.find(l => l.id === (resp.sourceId ?? body.sourceId));
  const destination = locations.find(l => l.id === (resp.destinationId ?? body.destinationId));
  if (!source || !destination) throw new Error("The route references an unknown location.");
  if (!Array.isArray(resp.routes) || !resp.routes.length || !resp.assumptions) throw new Error("The server returned no usable routes.");
  const routes = resp.routes.map((r,i) => ({
    ...r, name: r.name ?? `Route ${String.fromCharCode(65+i)}`,
    labels: r.labels ?? [], recommended: r.id === resp.recommendedRouteId,
  }));
  return { ...resp, source, destination, routes };
}
async function fromServer(resp, body) {
  const { locations } = await getCatalog();
  return adaptServerRoute(resp, locations, body);
}

/** -> { request, response, via: "server" | "browser", note? } */
export async function optimizeRoute({ sourceId, destinationId, vehicleType }) {
  const req = describeRequest({ sourceId, destinationId, vehicleType });
  const body = req.body;
  if (!USE_MOCK) {
    return { request: req, response: await fromServer(await request(ENDPOINT, { method: "POST", body }), body), via: "server" };
  }
  return { request: req, response: await computeHere(body), via: "browser" };
}
