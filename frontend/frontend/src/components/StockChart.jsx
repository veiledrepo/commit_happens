import {
  CartesianGrid,
  Line,
  LineChart,
  ReferenceDot,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";

const INK = "#14202b";
const MUTED = "#5b6b7a";
const LINE = "#0f4c81";
const REORDER = "#b45309";

function ChartTooltip({ active, payload }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return (
    <div className="tip">
      <strong>{Math.round(p.stock).toLocaleString("en-IN")}</strong>
      <span> projected on {p.date}</span>
      <small>Day {p.day}</small>
    </div>
  );
}

export default function StockChart({ item }) {
  if (!item) return <p className="empty">Select a product to see its projected stock.</p>;
  const arrivals = item.inbound.filter((b) => b.etaDays <= item.projection.length - 1);
  // Keep the reorder line in view even when stock never gets near it.
  const yMax = Math.ceil(
    Math.max(item.reorderPoint, ...item.projection.map((p) => p.stock)) * 1.1
  );
  const summary = item.stockoutDate
    ? `Projected to run out on ${item.stockoutDate}.`
    : "No stockout projected in the next 30 days.";

  return (
    <div>
      <div className="chart-head">
        <h3>{item.name}</h3>
        <span className="muted">
          Projected stock, next 30 days. Reorder point {item.reorderPoint.toLocaleString("en-IN")} {item.unit}
        </span>
      </div>
      <p className="sr-only">{summary}</p>
      <div className="chart" role="img" aria-label={`Projected stock for ${item.name}. ${summary}`}>
        <ResponsiveContainer width="100%" height="100%">
          <LineChart data={item.projection} margin={{ top: 28, right: 104, bottom: 4, left: 0 }}>
            <CartesianGrid stroke="#e6ebf0" vertical={false} />
            <XAxis
              dataKey="date"
              interval={4}
              tick={{ fill: MUTED, fontSize: 12 }}
              tickLine={false}
              axisLine={{ stroke: "#c9d2db" }}
            />
            <YAxis
              width={48}
              domain={[0, yMax]}
              tick={{ fill: MUTED, fontSize: 12 }}
              tickLine={false}
              axisLine={false}
            />
            <Tooltip content={<ChartTooltip />} cursor={{ stroke: MUTED, strokeWidth: 1 }} />
            <ReferenceLine
              y={item.reorderPoint}
              stroke={REORDER}
              strokeDasharray="5 4"
              label={{ value: "Reorder point", position: "right", fill: INK, fontSize: 12 }}
            />
            <Line
              type="linear"
              dataKey="stock"
              stroke={LINE}
              strokeWidth={2}
              dot={false}
              activeDot={{ r: 5, stroke: "#fff", strokeWidth: 2 }}
              isAnimationActive={false}
            />
            {arrivals.map((b, n) => {
              const pt = item.projection[b.etaDays];
              return (
                <ReferenceDot
                  key={n}
                  x={pt.date}
                  y={pt.stock}
                  r={5}
                  fill={LINE}
                  stroke="#fff"
                  strokeWidth={2}
                  label={{ value: `+${b.quantity.toLocaleString("en-IN")} arrives`, position: "top", fill: INK, fontSize: 12 }}
                />
              );
            })}
          </LineChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
