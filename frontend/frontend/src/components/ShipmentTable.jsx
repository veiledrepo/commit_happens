import StatusBadge from "./StatusBadge.jsx";

export default function ShipmentTable({ shipments, selectedId, onSelect }) {
  if (shipments.length === 0) {
    return <p className="empty">No shipments yet. Create one to see it on the map.</p>;
  }
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Tracking number</th>
            <th>Route</th>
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
              <td>{s.trackingNumber}</td>
              <td>
                {s.origin} to {s.destination}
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
