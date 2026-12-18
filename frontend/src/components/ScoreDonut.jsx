import { Cell, Pie, PieChart } from "recharts";
import { ratingInfo } from "../config/reliabilityConfig.js";

// Ring that fills to the reliability score (0-100). The rating label sits beside it in the card,
// so colour is never the only signal.
export default function ScoreDonut({ score, rating, size = 84 }) {
  const { color, label } = ratingInfo(rating);
  const data = [{ name: "score", value: score ?? 0 }, { name: "rest", value: Math.max(0, 100 - (score ?? 0)) }];
  return (
    <div className="sr-donut" style={{ width: size, height: size }} role="img" aria-label={score == null ? "Insufficient reliability data" : `Reliability score ${score} out of 100, rated ${label}`}>
      <PieChart width={size} height={size}>
        <Pie data={data} dataKey="value" innerRadius={size * 0.34} outerRadius={size * 0.48} startAngle={90} endAngle={-270} stroke="none" isAnimationActive={false}>
          <Cell fill={color} />
          <Cell fill="var(--color-border)" />
        </Pie>
      </PieChart>
      <span className="sr-donut-num"><strong>{score ?? "—"}</strong>{score != null && <small>/100</small>}</span>
    </div>
  );
}
