import { statusOf } from "../config/statusConfig.js";

export default function StatusBadge({ status }) {
  const { label, color } = statusOf(status);
  return (
    <span className="badge" style={{ "--c": color }}>
      <i /> {label}
    </span>
  );
}
