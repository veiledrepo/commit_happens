import { recommend, formatDate } from "../lib/inventoryMath.js";
import { USE_MOCK } from "../services/http.js";
import RiskBadge from "./RiskBadge.jsx";

export default function Recommendations({ items, busyId, onCreate, onSelect, onCompare }) {
  const actions = items
    .map((item) => ({ item, rec: USE_MOCK ? recommend(item) : item.monitoringRecommendation }))
    .filter((a) => a.rec);

  if (actions.length === 0) {
    return <p className="empty">No pending restock recommendations.</p>;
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
            {rec.expedite ? ", expedited" : ""}. {rec.etaDays == null ? "ETA unknown." : `Estimated arrival in ${rec.etaDays} days (${formatDate(rec.etaDays)}).`}
            {rec.supplierName && ` Supplier: ${rec.supplierName}.`}
          </p>
          <p className="muted">
            {item.stockoutDate
              ? `Runs out on ${item.stockoutDate}. `
              : "Stock is at the reorder point. "}
            {rec.lateByDays > 0
              ? `The estimated arrival is ${rec.lateByDays} day${rec.lateByDays > 1 ? "s" : ""} after the stockout.`
              : USE_MOCK && item.risk === "CRITICAL"
              ? "Normal lead time is too slow, so this is expedited."
              : ""}
          </p>
          {rec.warning && <p className="notice">{rec.warning}</p>}
          <div className="rec-actions">
            <button
              className="primary"
              disabled={busyId != null || (!USE_MOCK && rec.supplierId == null)}
              onClick={() => onCreate(item, rec)}
            >
              {busyId === item.id ? "Creating..." : USE_MOCK ? "Create restock shipment" : "Create draft purchase order"}
            </button>
            {onCompare && <button onClick={() => onCompare(item)}>Find reliable suppliers</button>}
          </div>
        </li>
      ))}
    </ul>
  );
}
