// Turns raw route candidates (distance, time, toll km) into the cost, fuel and time numbers a manager compares.
// Pure functions, so they are unit-tested and the backend can mirror them (see ROUTE_OPTIMIZER_API.md).
import { FUEL_BANDS, RATES, DEFAULT_KM_PER_LITRE } from "../config/routeConfig.js";

const round = (n, d = 0) => { const f = 10 ** d; return Math.round(n * f) / f; };

export const fuelFactor = (avgKmh) => FUEL_BANDS.find((b) => avgKmh <= b.maxKmh).factor;

/** One candidate -> a full route with fuel, toll, driver and total cost. */
export const fuelPriceFor = (fuelType, rates = RATES) =>
  (fuelType === "petrol" ? rates.petrolPricePerLitre : null) ?? rates.dieselPricePerLitre;

export function priceRoute(c, { kmPerLitre = DEFAULT_KM_PER_LITRE, fuelType = "diesel", tollPerKm, rates = RATES } = {}) {
  const hours = c.durationMin / 60;
  const avgSpeedKmh = hours > 0 ? c.distanceKm / hours : 0;
  const fuelLitres = (c.distanceKm / kmPerLitre) * fuelFactor(avgSpeedKmh);
  const fuelCost = fuelLitres * fuelPriceFor(fuelType, rates);
  const tollKnown = c.tollKm != null;
  const tollCost = tollKnown ? c.tollKm * (tollPerKm ?? rates.tollCostPerKm) : null;
  const driverCost = hours * rates.driverCostPerHour;
  const totalCost = fuelCost + (tollCost ?? 0) + driverCost;
  return {
    id: c.id, kind: c.kind, distanceKm: round(c.distanceKm, 1), durationMin: Math.round(c.durationMin),
    trafficDelayMin: Math.round(c.trafficDelayMin ?? 0), avgSpeedKmh: Math.round(avgSpeedKmh),
    tollKm: tollKnown ? round(c.tollKm, 1) : null,
    fuelLitres: round(fuelLitres, 1), fuelCost: Math.round(fuelCost), tollCost: tollKnown ? Math.round(tollCost) : null,
    driverCost: Math.round(driverCost), totalCost: Math.round(totalCost),
    geometry: c.geometry ?? null,
  };
}

// Two candidates that are the same road (provider returned the same route for fastest and eco) are merged.
export function dedupe(candidates) {
  const out = [];
  for (const c of candidates) {
    const same = out.find((o) => Math.abs(o.distanceKm - c.distanceKm) / o.distanceKm < 0.005 && Math.abs(o.durationMin - c.durationMin) / o.durationMin < 0.01);
    if (!same) out.push(c);
  }
  return out;
}

const minBy = (list, f) => list.reduce((best, r) => (f(r) < f(best) || (f(r) === f(best) && r.durationMin < best.durationMin) ? r : best));

/**
 * Prices every candidate and labels the winners:
 *   FASTEST              least travel time (with traffic when the provider knows it)
 *   MOST_FUEL_EFFICIENT  least diesel
 *   CHEAPEST             lowest total cost = fuel + tolls + driver time (so time is already priced in)
 * `recommended` is the CHEAPEST route. One route can carry several labels.
 */
export function rankRoutes(candidates, opts = {}) {
  const priced = dedupe(candidates).map((c) => priceRoute(c, opts));
  if (priced.length === 0) return { routes: [], recommendedRouteId: null };
  const win = { FASTEST: minBy(priced, (r) => r.durationMin), MOST_FUEL_EFFICIENT: minBy(priced, (r) => r.fuelLitres), CHEAPEST: minBy(priced, (r) => r.totalCost) };
  const routes = priced.map((r, i) => ({
    ...r,
    name: `Route ${String.fromCharCode(65 + i)}`,
    labels: Object.entries(win).filter(([, w]) => w === r).map(([k]) => k),
    recommended: win.CHEAPEST === r,
  }));
  return { routes, recommendedRouteId: routes.find((r) => r.recommended).id };
}

/** What the recommended route saves compared with the fastest one (negative = costs more). */
export function savingsVsFastest(routes) {
  const rec = routes.find((r) => r.recommended);
  const fast = routes.find((r) => r.labels.includes("FASTEST"));
  if (!rec || !fast || rec === fast) return null;
  return { cost: fast.totalCost - rec.totalCost, fuelLitres: round(fast.fuelLitres - rec.fuelLitres, 1), minutes: rec.durationMin - fast.durationMin };
}

/**
 * Accepts a backend response that has only raw numbers per route (distanceKm, durationMin, tollKm) or the full
 * thing, and fills in whatever is missing with the same rules. Same idea as the supplier scorecard.
 */
export function completeRoutes(routes, opts) {
  const complete = routes.every((r) => r.totalCost != null && r.fuelLitres != null && Array.isArray(r.labels));
  if (complete) return { routes, recommendedRouteId: routes.find((r) => r.recommended)?.id ?? null };
  return rankRoutes(routes.map((r, i) => ({ id: r.id ?? `r${i + 1}`, kind: r.kind, distanceKm: r.distanceKm, durationMin: r.durationMin, trafficDelayMin: r.trafficDelayMin, tollKm: r.tollKm ?? null, geometry: r.geometry })), opts);
}

export const formatDuration = (min) => { const m = Math.round(min); return `${Math.floor(m / 60)} h ${String(m % 60).padStart(2, "0")} min`; };
