import StatusBadge from "./StatusBadge.jsx";
import { TYPE } from "../config/statusConfig.js";
import { fromNow, isOverdue } from "../lib/format.js";

export default function ShipmentDetail({ shipment: s, now, busy, onStatusChange, onCancel }) {
  if (!s) {
    return <p className="empty">Select a shipment in the list or on the map to see its details.</p>;
  }
  const overdue = isOverdue(s, now);
  const delivered = s.status === "DELIVERED";
  return (
    <div className="detail">
      <div className="detail-head">
        <h3>{s.trackingNumber}</h3>
        <StatusBadge status={s.status} />
      </div>
      <dl>
        <dt>Type</dt>
        <dd>{TYPE[s.type] ?? s.type}</dd>
        <dt>Load</dt>
        <dd>{s.quantity} × {s.productName}</dd>
        <dt>From</dt>
        <dd>{s.origin}</dd>
        <dt>To</dt>
        <dd>{s.destination}</dd>
        <dt>{delivered ? "Delivered" : "Expected"}</dt>
        <dd>
          {delivered ? fromNow(s.deliveredAt, now) : fromNow(s.expectedDeliveryAt, now) ?? "No date set"}
          {overdue && <strong className="late"> (overdue)</strong>}
        </dd>
        <dt>Last update</dt>
        <dd>{fromNow(s.updatedAt, now)}</dd>
        <dt>Position</dt>
        <dd>{Number(s.lat).toFixed(3)}, {Number(s.lng).toFixed(3)}</dd>
        {!delivered && (<><dt>Route</dt><dd>{s.routed ? "Road route" : "Straight line (no road data)"}</dd></>)}
        {!delivered && s.heading != null && (<><dt>Heading</dt><dd>{s.heading}° · {s.paused ? "stopped" : `${s.speedKmh} km/h`}</dd></>)}
      </dl>
      {s.paused && !delivered && <p className="notice">Stopped: {s.paused}.</p>}
      {s.note && !delivered && <p className="notice">{s.note}</p>}
      {overdue && <p className="muted">Past its expected delivery time, so it stays marked as delayed until it is delivered.</p>}
      {s.type === "INBOUND" && !delivered && <p className="muted">Restock: its stock is added to inventory when it is delivered.</p>}
      {!delivered && (
        <div className="actions">
          {s.status === "DELAYED" && !overdue ? (
            <button disabled={busy} onClick={() => onStatusChange(s.id, "IN_TRANSIT")}>Resume transit</button>
          ) : s.status !== "DELAYED" ? (
            <button disabled={busy} onClick={() => onStatusChange(s.id, "DELAYED")}>Mark delayed</button>
          ) : null}
          <button disabled={busy} onClick={() => onStatusChange(s.id, "DELIVERED")}>Mark delivered</button>
          <button disabled={busy} className="danger" onClick={() => onCancel(s)}>Cancel shipment</button>
        </div>
      )}
    </div>
  );
}
