import { Bar, BarChart, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { ratingInfo, sortOption } from "../config/reliabilityConfig.js";

const TICK = { fill: "var(--color-text-2)", fontSize: 12 };

function Tip({ active, payload }) {
  if (!active || !payload?.length) return null;
  const r = payload[0].payload;
  return (
    <div className="tip">
      <strong>{r.name}</strong>
      <span> {ratingInfo(r.rating).label}, reliability {r.reliabilityScore == null ? "—" : `${r.reliabilityScore}/100`}</span>
      <small>On-time {r.onTimeRate == null ? "—" : `${r.onTimeRate}%`} · Fill rate {r.fillRate == null ? "—" : `${r.fillRate}%`} · Lead time {r.leadTimeDays} d</small>
    </div>
  );
}

// One bar per supplier, in the order the server returned. The bar shows the metric that is being sorted
// (score or delivery days); the colour is always the reliability rating.
export default function ReliabilityBarChart({ rows, sortBy }) {
  const opt = sortOption(sortBy);
  const max = sortBy === "DELIVERY_TIME" ? Math.max(8, ...rows.map((r) => Math.ceil(r.leadTimeDays))) : 100;
  const summary = rows.map((r) => `${r.name}: ${r[opt.metric] == null ? "unknown" : `${r[opt.metric]}${opt.unit}`}`).join(". ");
  return (
    <div>
      <div className="chart-head">
        <h3>{opt.chartTitle} by supplier</h3>
        <span className="muted">Bar colour = reliability rating</span>
      </div>
      <div style={{ height: rows.length * 48 + 36 }} role="img" aria-label={`${opt.chartTitle} by supplier. ${summary}`}>
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={rows} layout="vertical" margin={{ top: 4, right: 36, bottom: 4, left: 0 }}>
            <XAxis type="number" domain={[0, max]} tick={TICK} tickLine={false} axisLine={{ stroke: "var(--color-border)" }} />
            <YAxis type="category" dataKey="name" width={150} tick={TICK} tickLine={false} axisLine={false} />
            <Tooltip content={<Tip />} cursor={{ fill: "var(--color-elevated)" }} />
            <Bar dataKey={opt.metric} barSize={22} radius={[0, 4, 4, 0]} isAnimationActive={false}
              label={{ position: "right", fill: "var(--color-text)", fontSize: 12, formatter: (v) => v == null ? "—" : `${v}${opt.unit}` }}>
              {rows.map((r) => <Cell key={r.supplierId} fill={ratingInfo(r.rating).color} />)}
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
