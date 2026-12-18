import StatusBadge from "./StatusBadge.jsx";
import { TYPE } from "../config/statusConfig.js";

export default function ShipmentTable({ shipments, selectedId, onSelect }) {
  if (shipments.length === 0) {
    return <p className="empty">No shipments yet. Create one below to see it on the map.</p>;
  }
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Tracking number</th>
            <th>Route and load</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>
          {shipments.map((s) => (
            <tr
              key={s.id}
              className={s.id === selectedId ? "selected" : ""}
              onClick={() => onSelect(s.id)}
              tabIndex={0}
              onKeyDown={(e) => e.key === "Enter" && onSelect(s.id)}
            >
              <td>
                {s.trackingNumber}
                <small className={`sub type-${s.type}`}>{TYPE[s.type] ?? s.type}</small>
              </td>
              <td>
                {s.origin} to {s.destination}
                <small className="sub">{s.quantity} × {s.productName}</small>
              </td>
              <td>
                <StatusBadge status={s.status} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
