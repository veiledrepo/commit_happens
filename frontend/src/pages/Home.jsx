import { useState } from "react";
import usePolling from "../hooks/usePolling.js";
import { getShipments, getShipmentByTracking, currentTime } from "../services/shipmentService.js";
import { getInventory } from "../services/inventoryService.js";
import { forecast } from "../lib/inventoryMath.js";
import { fromNow, isOverdue } from "../lib/format.js";
import { riskOf } from "../config/riskConfig.js";
import { TYPE } from "../config/statusConfig.js";
import StatusBadge from "../components/StatusBadge.jsx";
import RiskBadge from "../components/RiskBadge.jsx";

// One request for shipments and one for inventory, every 5 seconds.
const loadOverview = async () => {
  const [shipments, inventory] = await Promise.all([getShipments(), getInventory()]);
  return { shipments, inventory, now: currentTime() };
};

function TrackBox({ example }) {
  const [number, setNumber] = useState("");
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    if (!number.trim()) return;
    setBusy(true);
    try {
      setResult({ shipment: await getShipmentByTracking(number), now: currentTime() });
    } catch (err) {
      setResult({ error: err.status === 404 ? `No shipment found with tracking number ${number.trim().toUpperCase()}.` : err.message });
    } finally {
      setBusy(false);
    }
  };

  const s = result?.shipment;
  return (
    <section className="panel">
      <h2>Track a shipment</h2>
      <form className="track-form" onSubmit={submit}>
        <label htmlFor="track-number" className="sr-only">Tracking number</label>
        <input id="track-number" value={number} onChange={(e) => setNumber(e.target.value)} placeholder="Tracking number" autoComplete="off" />
        <button className="primary" type="submit" disabled={busy || !number.trim()}>{busy ? "Searching..." : "Track"}</button>
      </form>
      {example && !result && <p className="muted hint">Try {example}.</p>}
      {result?.error && <p className="error-text">{result.error}</p>}
      {s && (
        <div className="detail track-result">
          <div className="detail-head">
            <h3>{s.trackingNumber}</h3>
            <StatusBadge status={s.status} />
          </div>
          <p>{TYPE[s.type] ?? s.type}: {s.quantity} × {s.productName}</p>
          <p className="muted">{s.origin} to {s.destination}. {s.status === "DELIVERED" ? "Delivered." : `Expected ${fromNow(s.expectedDeliveryAt, result.now) ?? "date not set"}.`}</p>
          <a className="link" href={`#/tracker/${s.id}`}>Show on the map</a>
        </div>
      )}
    </section>
  );
}

export default function Home() {
  const { data, error, loading } = usePolling(loadOverview, 5000);

  if (loading) return <p className="empty">Loading overview...</p>;
  if (!data) return <div className="error">{error}</div>;

  const { shipments, now } = data;
  const { items } = forecast(data.inventory, shipments);
  const active = shipments.filter((s) => s.status !== "DELIVERED");
  const delayed = active.filter((s) => s.status === "DELAYED");
  const restocks = active.filter((s) => s.type === "INBOUND");
  const atRisk = items.filter((i) => i.risk === "CRITICAL" || i.risk === "HIGH");

  const cards = [
    { value: active.length, label: "Active shipments", href: "#/tracker", color: "#1d6fd8" },
    { value: delayed.length, label: "Delayed shipments", href: "#/tracker", color: "#c2410c" },
    { value: restocks.length, label: "Restocks on the way", href: "#/tracker", color: "#0f4c81" },
    { value: atRisk.length, label: "Products to restock", href: "#/inventory", color: "#b91c1c" },
  ];

  return (
    <div>
      <section className="hero">
        <h1>Dunder Mifflin Supply Chain</h1>
        <p>Track every paper shipment, see shortages before they happen, and restock in one click.</p>
        <div className="actions">
          <a className="button primary" href="#/tracker">Open Tracker</a>
          <a className="button" href="#/inventory">Open Inventory</a>
        </div>
      </section>

      {error && <div className="error">{error}</div>}

      <div className="stats">
        {cards.map((c) => (
          <a key={c.label} className="stat stat-link" href={c.href} style={{ "--c": c.color }}>
            <strong>{c.value}</strong>
            <span>{c.label}</span>
          </a>
        ))}
      </div>

      <div className="home-grid">
        <section className="panel">
          <h2>Needs attention</h2>
          {delayed.length === 0 && atRisk.length === 0 ? (
            <p className="empty">Nothing needs attention right now.</p>
          ) : (
            <ul className="attention">
              {delayed.map((s) => (
                <li key={`s${s.id}`}>
                  <a href={`#/tracker/${s.id}`}>
                    <StatusBadge status={s.status} />
                    <span>
                      <strong>{s.trackingNumber}</strong> {s.origin} to {s.destination}
                      <small className="sub">
                        {isOverdue(s, now) ? `Was due ${fromNow(s.expectedDeliveryAt, now)}` : "Marked as delayed"}
                      </small>
                    </span>
                  </a>
                </li>
              ))}
              {atRisk.map((i) => (
                <li key={`p${i.id}`}>
                  <a href={`#/inventory/${i.id}`}>
                    <RiskBadge risk={i.risk} />
                    <span>
                      <strong>{i.name}</strong>
                      <small className="sub">
                        {i.stockoutDate ? `Runs out on ${i.stockoutDate}` : `${riskOf(i.risk).label}: at the reorder point`}
                      </small>
                    </span>
                  </a>
                </li>
              ))}
            </ul>
          )}
        </section>
        <TrackBox example={active[0]?.trackingNumber} />
      </div>
    </div>
  );
}
