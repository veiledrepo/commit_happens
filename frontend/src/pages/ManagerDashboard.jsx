import { api } from "../services/registry.js";
import usePolling from "../hooks/usePolling.js";
import { currentTime } from "../services/shipmentService.js";
import { fromNow } from "../lib/format.js";
import StatusBadge from "../components/StatusBadge.jsx";
import { useMonitor } from "../context/InventoryMonitor.jsx";
import { alertHref, SEVERITY } from "../lib/alerts.js";
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid, Cell } from "recharts";

const load = async () => {
  const [orders, products, pos, drivers, vehicles] = await Promise.all([api.orders.list(), api.products.list(), api["purchase-orders"].list(), api.drivers.list(), api.vehicles.list()]);
  return { orders, products, pos, drivers, vehicles, now: currentTime() };
};

export default function ManagerDashboard() {
  const { data, error, loading, reload } = usePolling(load, 5000);
  const { alerts, items, shipments, error: monitorError, loading: monitorLoading, status } = useMonitor(); // same live alerts as the bell in the top bar
  const stockAlerts = alerts.filter((a) => !["RESTOCK_DELAYED", "SHIPMENT_DELAYED"].includes(a.kind)); // delayed restocks are listed below as shipments
  if (loading || monitorLoading) return <p className="empty">Loading dashboard...</p>;
  if (!data) return <div className="error">{error} <button onClick={reload}>Retry</button></div>;

  const { now } = data;
  const active = shipments.filter((s) => !["DELIVERED", "CANCELLED"].includes(s.status));
  const delayed = active.filter((s) => s.status === "DELAYED");
  const inbound = active.filter((s) => s.type === "INBOUND");
  const outbound = active.filter((s) => s.type === "OUTBOUND");
  const atRisk = items.filter((i) => i.risk === "CRITICAL" || i.risk === "HIGH");
  const units = items.reduce((n, i) => n + i.onHand, 0);

  const pendingOrders = data.orders.filter((o) => ["Received", "Verified", "On hold"].includes(o.status)).length;
  const lowStock = data.products.filter((p) => p.available <= p.reorderLevel).length;
  const openPOs = data.pos.filter((p) => !["Received", "Cancelled"].includes(p.status)).length;
  const free = `${data.drivers.filter((d) => d.status === "Available").length} drivers / ${data.vehicles.filter((v) => v.status === "Available").length} vehicles`;
  const kpis = [
    { label: "Pending customer orders", value: pendingOrders, href: "#/m/orders", c: "#b45309" },
    { label: "Products at/below reorder level", value: lowStock, href: "#/m/products", c: "#b91c1c" },
    { label: "Open purchase orders", value: openPOs, href: "#/m/purchase-orders", c: "#2f855a" },
    { label: "Available for dispatch", value: free, href: "#/m/drivers", c: "#1d6fd8" },
    { label: "Products tracked", value: items.length, href: "#/inventory", c: "#0f4c81" },
    { label: "Units on hand", value: units.toLocaleString("en-IN"), href: "#/inventory", c: "#0f4c81" },
    { label: "Forecast stockout risk", value: atRisk.length, href: "#/inventory", c: "#b91c1c" },
    { label: "Active shipments", value: active.length, href: "#/tracker", c: "#1d6fd8" },
    { label: "Inbound (restocks)", value: inbound.length, href: "#/tracker", c: "#2f855a" },
    { label: "Delayed", value: delayed.length, href: "#/tracker", c: "#c2410c" },
  ];

  const cover = items.filter((i) => Number.isFinite(i.daysOfCover))
    .map((i) => ({ name: i.name, days: Math.round(i.daysOfCover * 10) / 10, risk: i.risk }));
  const flow = [
    { name: "Inbound", value: inbound.length, color: "#2f855a" },
    { name: "Outbound", value: outbound.length, color: "#1d6fd8" },
    { name: "Delayed", value: delayed.length, color: "#c2410c" },
    { name: "Delivered", value: shipments.filter(s => s.status === "DELIVERED").length, color: "#64748b" },
  ];
  const riskColor = { CRITICAL: "#b91c1c", HIGH: "#b45309", OK: "#2f855a" };

  return (
    <div>
      <div className="page-head">
        <div><h1>Manager Dashboard</h1><p>Live view of stock, shipments and alerts</p></div>
        <div className="actions">
          <a className="button primary" href="#/inventory">Restock products</a>
          <a className="button" href="#/tracker">New shipment</a>
        </div>
      </div>
      {error && <div className="error">{error}</div>}
      {monitorError && <div className="error">{monitorError}</div>}
      {status && (!status.enabled || status.lastRun?.status !== "SUCCESS") && <div className="notice">Server monitoring is paused or has not completed a successful scan.</div>}

      <section className="panel">
        <h2>Operational alerts <small className="muted">(live, most urgent first)</small></h2>
        {delayed.length === 0 && stockAlerts.length === 0 ? <p className="empty">No alerts right now.</p> : (
          <ul className="attention">
            {stockAlerts.filter((a) => a.severity === "critical").map((a) => (
              <li key={a.id}><a href={alertHref(a)}>
                <span className="badge" style={{ "--c": SEVERITY[a.severity].color }}><i /> {SEVERITY[a.severity].label}</span>
                <span><strong>{a.title}</strong><small className="sub">{a.summary}</small></span>
              </a></li>
            ))}
            {delayed.map((s) => (
              <li key={`s${s.id}`}><a href={`#/tracker/${s.id}`}>
                <StatusBadge status={s.status} />
                <span><strong>{s.trackingNumber}</strong> {s.origin} to {s.destination}
                  <small className="sub">Due {fromNow(s.expectedDeliveryAt, now) ?? "date not set"}</small></span>
              </a></li>
            ))}
            {stockAlerts.filter((a) => a.severity !== "critical").map((a) => (
              <li key={a.id}><a href={alertHref(a)}>
                <span className="badge" style={{ "--c": SEVERITY[a.severity].color }}><i /> {SEVERITY[a.severity].label}</span>
                <span><strong>{a.title}</strong><small className="sub">{a.summary}</small></span>
              </a></li>
            ))}
          </ul>
        )}
      </section>

      <div className="kpi-grid">
        {kpis.map((k) => (
          <a key={k.label} className="stat stat-link" href={k.href} style={{ "--c": k.c }}>
            <strong>{k.value}</strong><span>{k.label}</span>
          </a>
        ))}
      </div>

      <div className="dash-grid">
        <section className="panel">
          <h2>Days of stock cover by product <small className="muted">(based on forecast daily use)</small></h2>
          <div style={{ height: 260 }}>
            <ResponsiveContainer>
              <BarChart data={cover} margin={{ left: -10 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="name" tick={{ fontSize: 11 }} interval={0} angle={-20} height={55} textAnchor="end" />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="days" name="Days of cover">
                  {cover.map((c) => <Cell key={c.name} fill={riskColor[c.risk] ?? "#64748b"} />)}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </section>
        <section className="panel">
          <h2>Shipments by direction and status</h2>
          <div style={{ height: 260 }}>
            <ResponsiveContainer>
              <BarChart data={flow} margin={{ left: -20 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="name" tick={{ fontSize: 11 }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="value" name="Shipments">{flow.map((f) => <Cell key={f.name} fill={f.color} />)}</Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </section>
      </div>
    </div>
  );
}
