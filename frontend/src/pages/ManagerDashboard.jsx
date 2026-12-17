import { api } from "../services/registry.js";
import usePolling from "../hooks/usePolling.js";
import { getShipments, currentTime } from "../services/shipmentService.js";
import { getInventory } from "../services/inventoryService.js";
import { forecast } from "../lib/inventoryMath.js";
import { fromNow } from "../lib/format.js";
import StatusBadge from "../components/StatusBadge.jsx";
import RiskBadge from "../components/RiskBadge.jsx";
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid, Cell } from "recharts";

const load = async () => {
  const [shipments, inventory, orders, products, pos, drivers, vehicles] = await Promise.all([getShipments(), getInventory(), api.orders.list(), api.products.list(), api["purchase-orders"].list(), api.drivers.list(), api.vehicles.list()]);
  return { shipments, inventory, orders, products, pos, drivers, vehicles, now: currentTime() };
};

export default function ManagerDashboard() {
  const { data, error, loading, reload } = usePolling(load, 5000);
  if (loading) return <p className="empty">Loading dashboard...</p>;
  if (!data) return <div className="error">{error} <button onClick={reload}>Retry</button></div>;

  const { shipments, now } = data;
  const { items } = forecast(data.inventory, shipments);
  const active = shipments.filter((s) => s.status !== "DELIVERED");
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
    { name: "Delivered", value: shipments.length - active.length, color: "#64748b" },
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

      <div className="kpi-grid">
        {kpis.map((k) => (
          <a key={k.label} className="stat stat-link" href={k.href} style={{ "--c": k.c }}>
            <strong>{k.value}</strong><span>{k.label}</span>
          </a>
        ))}
      </div>

      <div className="dash-grid">
        <section className="panel">
          <h2>Days of stock cover by product <small className="muted">(calculated from on-hand ÷ forecast daily use)</small></h2>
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

      <section className="panel">
        <h2>Operational alerts</h2>
        {delayed.length === 0 && atRisk.length === 0 ? <p className="empty">No alerts right now.</p> : (
          <ul className="attention">
            {delayed.map((s) => (
              <li key={`s${s.id}`}><a href={`#/tracker/${s.id}`}>
                <StatusBadge status={s.status} />
                <span><strong>{s.trackingNumber}</strong> {s.origin} to {s.destination}
                  <small className="sub">Due {fromNow(s.expectedDeliveryAt, now) ?? "date not set"}</small></span>
              </a></li>
            ))}
            {atRisk.map((i) => (
              <li key={`p${i.id}`}><a href={`#/inventory/${i.id}`}>
                <RiskBadge risk={i.risk} />
                <span><strong>{i.name}</strong>
                  <small className="sub">{i.stockoutDate ? `Forecast to run out ${i.stockoutDate} (estimate)` : "At reorder point"}</small></span>
              </a></li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
