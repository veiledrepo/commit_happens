import StatusBadge from "./StatusBadge.jsx";

export default function ShipmentDetail({ shipment, onStatusChange }) {
  if (!shipment) {
    return <p className="empty">Select a shipment to see its details.</p>;
  }
  const time = shipment.updatedAt
    ? new Date(shipment.updatedAt).toLocaleTimeString()
    : "n/a";
  return (
    <div className="detail">
      <div className="detail-head">
        <h3>{shipment.trackingNumber}</h3>
        <StatusBadge status={shipment.status} />
      </div>
      <dl>
        <dt>From</dt>
        <dd>{shipment.origin}</dd>
        <dt>To</dt>
        <dd>{shipment.destination}</dd>
        <dt>Position</dt>
        <dd>
          {Number(shipment.lat).toFixed(3)}, {Number(shipment.lng).toFixed(3)}
        </dd>
        <dt>Last update</dt>
        <dd>{time}</dd>
      </dl>
      {shipment.status !== "DELIVERED" && (
        <div className="actions">
          {shipment.status === "DELAYED" ? (
            <button onClick={() => onStatusChange(shipment.id, "IN_TRANSIT")}>
              Resume transit
            </button>
          ) : (
            <button onClick={() => onStatusChange(shipment.id, "DELAYED")}>
              Mark delayed
            </button>
          )}
          <button onClick={() => onStatusChange(shipment.id, "DELIVERED")}>
            Mark delivered
          </button>
        </div>
      )}
    </div>
  );
}
