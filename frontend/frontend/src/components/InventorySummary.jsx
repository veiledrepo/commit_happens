import { RISK } from "../config/riskConfig.js";

export default function InventorySummary({ items }) {
  const count = (k) => items.filter((i) => i.risk === k).length;
  return (
    <div className="stats stats-3">
      {Object.entries(RISK).map(([key, { label, color }]) => (
        <div className="stat" key={key} style={{ "--c": color }}>
          <strong>{count(key)}</strong>
          <span>{label}</span>
        </div>
      ))}
    </div>
  );
}
