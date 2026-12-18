import { Bar, BarChart, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";

const TICK = { fill: "var(--color-text-2)", fontSize: 12 };

// One small chart per measure (time, fuel, cost). They have different units, so they never share an axis.
function Mini({ title, unit, rows, valueKey, format }) {
  const best = Math.min(...rows.map((r) => r[valueKey]));
  return (
    <div className="rc-chart">
      <h3>{title}</h3>
      <div style={{ height: rows.length * 34 + 12 }} role="img" aria-label={`${title}: ${rows.map((r) => `${r.name} ${format(r[valueKey])}${unit}`).join(", ")}. Lowest is best.`}>
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={rows} layout="vertical" margin={{ top: 2, right: 76, bottom: 2, left: 0 }}>
            <XAxis type="number" hide domain={[0, "dataMax"]} />
            <YAxis type="category" dataKey="name" width={58} tick={TICK} tickLine={false} axisLine={false} />
            <Tooltip cursor={{ fill: "var(--color-elevated)" }} formatter={(v) => [`${format(v)}${unit}`, title]} />
            <Bar dataKey={valueKey} barSize={18} radius={[0, 4, 4, 0]} isAnimationActive={false}
              label={{ position: "right", fill: "var(--color-text)", fontSize: 12, formatter: (v) => `${format(v)}${unit}` }}>
              {rows.map((r) => <Cell key={r.id} fill={r[valueKey] === best ? "var(--color-success)" : "var(--color-primary)"} fillOpacity={r[valueKey] === best ? 1 : 0.55} />)}
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}

export default function RouteCompareCharts({ routes }) {
  const n = (v) => Math.round(v).toLocaleString("en-IN");
  return (
    <div className="rc-charts">
      <Mini title="Travel time" unit=" min" rows={routes} valueKey="durationMin" format={n} />
      <Mini title="Fuel" unit=" L" rows={routes} valueKey="fuelLitres" format={(v) => v.toFixed(1)} />
      <Mini title="Total cost" unit="" rows={routes.map((r) => ({ ...r, cost: r.totalCost }))} valueKey="cost" format={(v) => `₹${n(v)}`} />
      <p className="legend">Green bar = best (lowest) for that measure.</p>
    </div>
  );
}
