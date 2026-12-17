import { STATUS } from "../config/statusConfig.js";

export default function StatsBar({ shipments }) {
  const count = (k) => shipments.filter((s) => s.status === k).length;
  return (
    <div className="stats">
      <div className="stat">
        <strong>{shipments.length}</strong>
        <span>Total shipments</span>
      </div>
      {Object.entries(STATUS).map(([key, { label, color }]) => (
        <div className="stat" key={key} style={{ "--c": color }}>
          <strong>{count(key)}</strong>
          <span>{label}</span>
        </div>
      ))}
    </div>
  );
}
