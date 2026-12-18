import { recommend, formatDate } from "../lib/inventoryMath.js";
import RiskBadge from "./RiskBadge.jsx";

export default function Recommendations({ items, busyId, onCreate, onSelect, onCompare }) {
  const actions = items
    .map((item) => ({ item, rec: recommend(item) }))
    .filter((a) => a.rec);

  if (actions.length === 0) {
    return <p className="empty">Nothing needs restocking right now.</p>;
  }

  return (
    <ul className="recs">
      {actions.map(({ item, rec }) => (
        <li key={item.id}>
          <div className="rec-head">
            <button className="link" onClick={() => onSelect(item.id)}>
              {item.name}
            </button>
            <RiskBadge risk={item.risk} />
          </div>
          <p>
            Order <strong>{rec.quantity.toLocaleString("en-IN")} {item.unit}</strong>
            {rec.expedite ? ", expedited" : ""}. Arrives in {rec.etaDays} days
            ({formatDate(rec.etaDays)}).
          </p>
          <p className="muted">
            {item.stockoutDate
              ? `Runs out on ${item.stockoutDate}. `
              : "Stock is at the reorder point. "}
            {rec.lateByDays > 0
              ? `Even expedited, it lands ${rec.lateByDays} day${rec.lateByDays > 1 ? "s" : ""} after the stockout.`
              : item.risk === "CRITICAL"
              ? "Normal lead time is too slow, so this is expedited."
              : ""}
          </p>
          <div className="rec-actions">
            <button
              className="primary"
              disabled={busyId === item.id}
              onClick={() => onCreate(item, rec)}
            >
              {busyId === item.id ? "Creating..." : "Create restock shipment"}
            </button>
            {onCompare && <button onClick={() => onCompare(item)}>Compare suppliers</button>}
          </div>
        </li>
      ))}
    </ul>
  );
}
