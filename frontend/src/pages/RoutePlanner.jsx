import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { ArrowRightLeft, Clock, Fuel, IndianRupee, Navigation } from "lucide-react";
import usePolling from "../hooks/usePolling.js";
import useRoutePlan from "../hooks/useRoutePlan.js";
import { getRouteOptions, isMockMode } from "../services/routeOptimizerService.js";
import { fuelPriceFor, savingsVsFastest, formatDuration } from "../lib/routeScore.js";
import { LABELS, PROVIDERS, ROUTE_COLORS } from "../config/routeConfig.js";
import RouteMap from "../components/RouteMap.jsx";
import RouteCompareCharts from "../components/RouteCompareCharts.jsx";

const inr = (n) => (n == null ? "n/a" : `₹${Math.round(n).toLocaleString("en-IN")}`);
const num = (v) => (v === "" || v == null ? null : Number(v));
const loadOptions = () => getRouteOptions();

function RouteCard({ route, color, selected, onSelect }) {
  return (
    <li>
      <button className={`rt-card${selected ? " selected" : ""}${route.recommended ? " rec" : ""}`} aria-pressed={selected} onClick={() => onSelect(route.id)}>
        <span className="rt-top">
          <i className="rt-swatch" style={{ background: color }} aria-hidden="true" />
          <strong>{route.name}</strong>
          {route.recommended && <span className="badge" style={{ "--c": "#2f855a" }}><i /> Recommended</span>}
        </span>
        <span className="rt-labels">
          {route.labels.map((l) => <span key={l} className="badge" style={{ "--c": LABELS[l]?.color ?? "#64748b" }}><i /> {LABELS[l]?.text ?? l}</span>)}
          {route.labels.length === 0 && <span className="muted">Alternative</span>}
        </span>
        <dl className="rt-stats">
          <div><dt><Navigation size={13} aria-hidden="true" /> Distance</dt><dd>{Number(route.distanceKm.toFixed(1))} km</dd></div>
          <div><dt><Clock size={13} aria-hidden="true" /> Time</dt><dd>{formatDuration(route.durationMin)}</dd></div>
          <div><dt><Fuel size={13} aria-hidden="true" /> Fuel</dt><dd>{Number(route.fuelLitres.toFixed(1))} L</dd></div>
          <div><dt><IndianRupee size={13} aria-hidden="true" /> Total cost</dt><dd>{inr(route.totalCost)}</dd></div>
        </dl>
        {route.trafficDelayMin > 0 && <span className="muted">Includes {route.trafficDelayMin} min of traffic delay right now.</span>}
      </button>
    </li>
  );
}

export default function RoutePlanner() {
  const [params, setParams] = useSearchParams();
  const options = usePolling(loadOptions, 0);
  const opt = options.data;

  // The chosen route comes from the URL (so a plan can be bookmarked or linked); defaults are supplier -> our warehouse.
  const sourceId = num(params.get("from")) ?? opt?.defaults.from ?? null;
  const destinationId = num(params.get("to")) ?? opt?.defaults.to ?? null;
  const vehicleType = params.get("vehicle") ?? opt?.defaults.vehicleType ?? null;
  const [form, setForm] = useState(null); // edits made in the form, applied on "Find best route"
  const f = form ?? { from: sourceId ?? "", to: destinationId ?? "", vehicle: vehicleType ?? "" };
  const [picked, setPicked] = useState(null);

  const plan = useRoutePlan({ sourceId, destinationId, vehicleType });
  const res = plan.data?.response;
  const routes = res?.routes ?? [];
  const selectedId = routes.some((r) => r.id === picked) ? picked : res?.recommendedRouteId;

  useEffect(() => { document.title = "Delivery routes"; }, []);

  const same = f.from !== "" && f.from === f.to;
  const submit = (e) => {
    e.preventDefault();
    if (f.from === "" || f.to === "" || same) return;
    const q = new URLSearchParams({ from: f.from, to: f.to });
    if (f.vehicle !== "") q.set("vehicle", f.vehicle);
    setPicked(null);
    setForm(null);
    setParams(q);
  };
  const swap = () => setForm({ ...f, from: f.to, to: f.from });
  const saving = routes.length ? savingsVsFastest(routes) : null;
  const rec = routes.find((r) => r.recommended);

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Delivery routes</h1>
          <p>Fastest, most fuel-efficient and cheapest road from a pickup point to where we deliver</p>
        </div>
      </div>

      {options.error && <div className="error">{options.error}</div>}
      {!opt && !options.error && <p className="empty">Loading locations...</p>}

      {opt && (
        <form className="panel rt-form" onSubmit={submit}>
          <label>From
            <select value={f.from} onChange={(e) => setForm({ ...f, from: e.target.value })}>
              <option value="" disabled>Choose a location</option>
              {opt.locations.map((l) => <option key={l.id} value={l.id}>{l.name} ({l.type?.toLowerCase().replace("_", " ")})</option>)}
            </select>
          </label>
          <button type="button" className="icon-btn" onClick={swap} aria-label="Swap from and to" title="Swap"><ArrowRightLeft size={16} aria-hidden="true" /></button>
          <label>To (delivery point)
            <select value={f.to} onChange={(e) => setForm({ ...f, to: e.target.value })}>
              <option value="" disabled>Choose a location</option>
              {opt.locations.map((l) => <option key={l.id} value={l.id}>{l.name} ({l.type?.toLowerCase().replace("_", " ")})</option>)}
            </select>
          </label>
          <label>Vehicle type
            <select value={f.vehicle} onChange={(e) => setForm({ ...f, vehicle: e.target.value })}>
              {opt.vehicleTypes.map((t) => <option key={t} value={t}>{t}</option>)}
            </select>
          </label>
          <button className="primary" type="submit" disabled={same || f.from === "" || f.to === ""}>Find best route</button>
          {same && <span className="error-text" role="alert">Pick two different places.</span>}
        </form>
      )}

      {res && !plan.loading && <p className="muted">Routing source: {PROVIDERS[res.provider] ?? res.provider}{isMockMode ? " · demo mode" : ""}.</p>}

      {plan.error && <div className="error">{plan.error} <button onClick={plan.reload}>Try again</button></div>}
      {plan.loading && !plan.data && <p className="empty">Finding the best route...</p>}

      {res && routes.length > 0 && (
        <div className={plan.loading ? "rt-body busy" : "rt-body"}>
          {rec && (
            <div className="success rt-reco" role="status">
              <strong>Take {rec.name}</strong> from {res.source.name} to {res.destination.name}: {inr(rec.totalCost)} estimated cost, {formatDuration(rec.durationMin)}, {Number(rec.fuelLitres.toFixed(1))} L of fuel, {Number(rec.distanceKm.toFixed(1))} km.
              {saving && (() => {
                const parts = [];
                if (saving.cost > 0) parts.push(`saves ${inr(saving.cost)}`);
                if (saving.fuelLitres > 0) parts.push(`uses ${saving.fuelLitres} L less fuel`);
                if (saving.minutes > 0) parts.push(`takes ${saving.minutes} min longer`);
                return parts.length ? ` Compared with the fastest route it ${parts.join(", ")}.` : null;
              })()}
              {saving == null && routes.length > 1 && " It is also the fastest."}
              {routes.length === 1 && " Only one route estimate is available."}
            </div>
          )}

          <div className="tracker-grid rt-layout">
            <div className="rt-left">
              <ul className="rt-cards">
                {routes.map((r, i) => <RouteCard key={r.id} route={r} color={ROUTE_COLORS[i % ROUTE_COLORS.length]} selected={r.id === selectedId} onSelect={setPicked} />)}
              </ul>
              <section className="panel">
                <h2>Compare</h2>
                <RouteCompareCharts routes={routes} />
              </section>
            </div>
            <section className="panel mapbox rt-mapbox">
              <RouteMap source={res.source} destination={res.destination} routes={routes} selectedId={selectedId} />
            </section>
          </div>

          <section className="panel">
            <h2>Cost breakdown</h2>
            <div className="table-wrap">
              <table>
                <thead><tr><th>Route</th><th className="num">Fuel</th><th className="num">Tolls</th><th className="num">Driver time</th><th className="num">Total</th></tr></thead>
                <tbody>
                  {routes.map((r) => (
                    <tr key={r.id} className={r.id === selectedId ? "selected" : ""}>
                      <td>{r.name}{r.recommended ? " (recommended)" : ""}</td>
                      <td className="num">{inr(r.fuelCost)}</td>
                      <td className="num">{inr(r.tollCost)}</td>
                      <td className="num">{inr(r.driverCost)}</td>
                      <td className="num"><strong>{inr(r.totalCost)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="legend">
              Recommended = lowest total cost (fuel + tolls + driver time), so a faster road only wins if the time it saves is worth the extra cost.
              Assumptions for a {res.vehicle?.type ?? "truck"}: {res.assumptions.fuelType ?? "diesel"} {inr(fuelPriceFor(res.assumptions.fuelType, res.assumptions))}/L at {res.assumptions.kmPerLitre} km/L,
              {" "}driver {inr(res.assumptions.driverCostPerHour)}/h, tolls ₹{res.assumptions.tollPerKm ?? res.assumptions.tollCostPerKm}/km on toll roads.
              {routes.some((r) => r.tollCost == null) && " This provider gives no toll data, so tolls are not included."}
              {" "}These are estimating assumptions, not actual charges.
            </p>
            {res.notes?.length > 0 && <ul className="rt-notes">{res.notes.map((n) => <li key={n} className="muted">{n}</li>)}</ul>}
          </section>
        </div>
      )}
    </div>
  );
}
