import RiskBadge from "./RiskBadge.jsx";

const fmt = (n) => Math.round(n).toLocaleString("en-IN");

export default function InventoryTable({ items, selectedId, onSelect }) {
  if (items.length === 0) return <p className="empty">No inventory items yet.</p>;
  return (
    <div className="table-wrap tall">
      <table>
        <thead>
          <tr>
            <th>Product</th>
            <th className="num">On hand</th>
            <th className="num">Daily use</th>
            <th className="num">Days of cover</th>
            <th>Stockout date</th>
            <th>Inbound</th>
            <th>Risk</th>
          </tr>
        </thead>
        <tbody>
          {items.map((i) => (
            <tr
              key={i.id}
              className={i.id === selectedId ? "selected" : ""}
              onClick={() => onSelect(i.id)}
              tabIndex={0}
              onKeyDown={(e) => e.key === "Enter" && onSelect(i.id)}
            >
              <td>
                {i.name}
                <small className="sub">{i.sku}</small>
              </td>
              <td className="num">{fmt(i.onHand)}</td>
              <td className="num">{fmt(i.dailyUse)}/day</td>
              <td className="num">
                {Number.isFinite(i.daysOfCover) ? i.daysOfCover.toFixed(1) : "n/a"}
              </td>
              <td>{i.stockoutDate ?? <span className="muted">None in 30 days</span>}</td>
              <td>
                {i.inbound.length === 0 ? (
                  <span className="muted">{i.uncertainIncoming > 0 ? "ETA uncertain" : "None"}</span>
                ) : (
                  i.inbound.map((b, n) => b.shipmentId == null ? <span key={n} className="inb">+{fmt(b.quantity)} in {b.etaDays}d</span> : (
                    <a key={n} className="inb" href={`#/tracker/${b.shipmentId}`} onClick={(e) => e.stopPropagation()}>
                      +{fmt(b.quantity)} in {b.etaDays}d
                    </a>
                  ))
                )}
              </td>
              <td>
                <RiskBadge risk={i.risk} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
