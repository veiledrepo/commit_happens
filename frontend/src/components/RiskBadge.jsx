import { riskOf } from "../config/riskConfig.js";

export default function RiskBadge({ risk }) {
  const { label, color } = riskOf(risk);
  return (
    <span className="badge" style={{ "--c": color }}>
      <i /> {label}
    </span>
  );
}
