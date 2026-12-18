import { useState } from "react";
import { Area, AreaChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { ChevronDown } from "lucide-react";
import { MONITOR_INTERVAL_MS } from "../context/InventoryMonitor.jsx";
import { HORIZON_DAYS, formatDate } from "../lib/inventoryMath.js";
import { riskOf } from "../config/riskConfig.js";
import RiskBadge from "./RiskBadge.jsx";
import useNow from "../hooks/useNow.js";

const n0 = (n) => Math.round(n).toLocaleString("en-IN");
const TICK = { fill: "var(--color-text-2)", fontSize: 12 };
const yMaxOf = (item) => Math.ceil(Math.max(item.reorderPoint, ...item.projection.map((p) => p.stock)) * 1.1) || 1;

// Small trend line on the card: projected stock for the next 30 days, dashed line = reorder point.
function Sparkline({ item, color }) {
  const summary = item.stockoutDate ? `Projected to run out on ${item.stockoutDate}.` : "No stockout projected in 30 days.";
  return (
    <span className="lm-spark" role="img" aria-label={`30-day projected stock for ${item.name}. ${summary}`}>
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={item.projection} margin={{ top: 4, right: 0, bottom: 0, left: 0 }}>
          <XAxis dataKey="day" hide />
          <YAxis hide domain={[0, yMaxOf(item)]} />
          <ReferenceLine y={item.reorderPoint} stroke="var(--color-text-2)" strokeDasharray="3 3" />
          <Area type="linear" dataKey="stock" stroke={color} strokeWidth={2} fill={color} fillOpacity={0.18} dot={false} isAnimationActive={false} />
        </AreaChart>
      </ResponsiveContainer>
    </span>
  );
}

function Tip({ active, payload }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return <div className="tip"><strong>{n0(p.stock)}</strong><span> projected on {p.date}</span><small>Day {p.day}</small></div>;
}

// Opened card: the full 30-day projection with the reorder point, the supplier lead time and the stockout day marked.
function DetailChart({ item, color }) {
  const lead = item.leadTimeDays;
  const out = item.stockoutDay;
  return (
    <div className="lm-bigchart" role="img" aria-label={`Projected stock for ${item.name} over 30 days. Reorder point ${n0(item.reorderPoint)}. Supplier lead time ${lead} days.${item.stockoutDate ? ` Runs out on ${item.stockoutDate}.` : ""}`}>
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={item.projection} margin={{ top: 22, right: 16, bottom: 4, left: 0 }}>
          <CartesianGrid stroke="var(--color-border)" vertical={false} />
          <XAxis dataKey="day" type="number" domain={[0, HORIZON_DAYS]} ticks={[0, 5, 10, 15, 20, 25, 30]} tickFormatter={(d) => formatDate(d)} tick={TICK} tickLine={false} axisLine={{ stroke: "var(--color-border)" }} />
          <YAxis width={48} domain={[0, yMaxOf(item)]} tick={TICK} tickLine={false} axisLine={false} />
          <Tooltip content={<Tip />} cursor={{ stroke: "var(--color-text-2)" }} />
          <ReferenceLine y={item.reorderPoint} stroke="var(--color-warning)" strokeDasharray="5 4" />
          <ReferenceLine x={lead} stroke="var(--color-text-2)" strokeDasharray="2 3" />
          {out != null && <ReferenceLine x={out} stroke="var(--color-danger)" />}
          <Area type="linear" dataKey="stock" stroke={color} strokeWidth={2.5} fill={color} fillOpacity={0.18} dot={false} activeDot={{ r: 5 }} isAnimationActive={false} />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  );
}

// "Stock position": what is on the shelf, what is on the way, and how that compares with the reorder point.
function Position({ item, color }) {
  const rows = [
    { label: "On hand", value: item.onHand, fill: color },
    { label: "On the way", value: item.inboundQty, fill: "var(--color-primary)" },
    { label: "Reorder point", value: item.reorderPoint, fill: "var(--color-warning)" },
  ];
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <div className="lm-pos">
      <h3>Stock position</h3>
      {rows.map((r) => (
        <div className="lm-pos-row" key={r.label}>
          <span>{r.label}</span>
          <span className="lm-pos-track"><i style={{ width: `${(r.value / max) * 100}%`, background: r.fill }} /></span>
          <strong>{n0(r.value)}</strong>
        </div>
      ))}
    </div>
  );
}

function Card({ item, open, onToggle }) {
  const { color } = riskOf(item.risk);
  const known = Number.isFinite(item.daysOfCover);
  const next = item.inbound[0];
  const facts = [
    ["Days of cover", known ? `${item.daysOfCover.toFixed(1)} days` : "n/a"],
    ["Daily use", `${n0(item.dailyUse)} ${item.unit}/day`],
    ["Supplier lead time", `${item.leadTimeDays} days`],
    ["Stockout date", item.stockoutDate ?? "None in 30 days"],
    ["Next arrival", next ? `+${n0(next.quantity)} in ${next.etaDays}d` : item.uncertainIncoming > 0 ? "Arrival date uncertain" : "Nothing on the way"],
  ];
  return (
    <li className={open ? "lm-item open" : "lm-item"}>
      <div className={`lm-card${open ? " open" : ""}`} style={{ "--c": color }}>
        <button className="lm-tile" aria-expanded={open} onClick={onToggle}>
          <span className="lm-top"><strong>{item.name}</strong><RiskBadge risk={item.risk} /><ChevronDown size={16} className="chev" aria-hidden="true" /></span>
          <span className="lm-big">{known ? <>{item.daysOfCover.toFixed(1)}<small> days of cover</small></> : <small>No usage data yet</small>}</span>
          {!open && <Sparkline item={item} color={color} />}
          <span className="lm-meta">{n0(item.onHand)} {item.unit} on hand · {n0(item.dailyUse)}/day</span>
          {!open && <span className="lm-meta muted">{next ? `+${n0(next.quantity)} arriving in ${next.etaDays}d` : item.stockoutDate ? `Runs out ${item.stockoutDate}` : "No stockout in 30 days"}</span>}
        </button>
        {open && (
          <div className="lm-detail">
            <div>
              <h3>Projected stock, next {HORIZON_DAYS} days</h3>
              <DetailChart item={item} color={color} />
              <ul className="lm-key">
                <li><i className="k-line" style={{ background: color }} /> Projected stock</li>
                <li><i className="k-dash" style={{ borderColor: "var(--color-warning)" }} /> Reorder point ({n0(item.reorderPoint)})</li>
                <li><i className="k-dot" style={{ borderColor: "var(--color-text-2)" }} /> A restock ordered today arrives (day {item.leadTimeDays})</li>
                {item.stockoutDay != null && <li><i className="k-line" style={{ background: "var(--color-danger)" }} /> Runs out ({item.stockoutDate})</li>}
              </ul>
            </div>
            <div className="lm-side">
              <Position item={item} color={color} />
              <dl className="lm-facts">{facts.map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}</dl>
            </div>
          </div>
        )}
      </div>
    </li>
  );
}

// Live view of every product. Each card has a mini chart; click one to open its full chart and numbers.
export default function LiveMonitor({ items, checkedAt, status, onSelect }) {
  const now = useNow(1000);
  const [openId, setOpenId] = useState(null);
  const secs = checkedAt ? Math.max(0, Math.round((now - checkedAt) / 1000)) : null;
  const toggle = (id) => { setOpenId((cur) => (cur === id ? null : id)); onSelect?.(id); };
  return (
    <section className="panel live-monitor" aria-label="Live stock monitor">
      <div className="lm-head">
        <h2>Live stock monitor</h2>
        <span className="live-chip"><i aria-hidden="true" />{status && (!status.enabled || status.lastRun?.status !== "SUCCESS") ? "STALE / PAUSED" : "LIVE"}</span>
        <span className="muted lm-sub">
          {secs == null ? "Waiting for data..." : `Checked ${secs === 0 ? "just now" : `${secs}s ago`}`} · refreshes every {MONITOR_INTERVAL_MS / 1000}s{status?.enabled && ` · server scans every ${status.intervalMs / 1000}s or after changes`}
        </span>
      </div>
      <ul className="lm-grid">{items.map((i) => <Card key={i.id} item={i} open={openId === i.id} onToggle={() => toggle(i.id)} />)}</ul>
      <p className="legend">Each card plots the projected stock for the next {HORIZON_DAYS} days (dashed line = reorder point). Click a card to open the full chart.</p>
    </section>
  );
}
