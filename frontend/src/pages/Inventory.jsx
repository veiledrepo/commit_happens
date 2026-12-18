import { ShieldCheck } from "lucide-react";
import useInventoryPage from "../hooks/useInventoryPage.js";
import { isMockMode, RUSH_MULTIPLIER } from "../services/inventoryService.js";
import { DELAY_DAYS, recommend } from "../lib/inventoryMath.js";
import InventorySummary from "../components/InventorySummary.jsx";
import InventoryTable from "../components/InventoryTable.jsx";
import StockChart from "../components/StockChart.jsx";
import Recommendations from "../components/Recommendations.jsx";

const select = (id) => { window.location.hash = `#/inventory/${id}`; };

// Opens the Suppliers page already filtered to this product. When a stockout is forecast, its day is passed
// along (needBy) so each supplier can be checked against it. See SupplierReliability.jsx for the URL format.
const checkSuppliers = (item) => {
  const q = new URLSearchParams({ product: item.id, from: "inventory" });
  if (item.stockoutDay != null) q.set("needBy", item.stockoutDay);
  const rec = recommend(item);
  if (rec?.quantity > 0) q.set("quantity", rec.quantity);
  window.location.hash = `#/m/suppliers?${q}`;
};

export default function Inventory({ focusId }) {
  const inv = useInventoryPage();
  const { items, delayedInbound, message, busyId, rush } = inv;
  // Show the most at-risk product first until the user picks one.
  const selected = items.find((i) => i.id === focusId) ?? items[0];
  const handleRestock = inv.restock;
  const handleRush = inv.startRush;
  const handleReset = inv.reset;
  const page = { error: inv.error, loading: inv.loading };

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Inventory</h1>
          <p>Stock cover, stockout dates and restock advice</p>
        </div>
        <div className="actions">
          <button className="primary" onClick={() => checkSuppliers(selected)} disabled={!selected}
            title={selected ? `Compare suppliers for ${selected.name}` : "Loading products"}>
            <ShieldCheck size={16} aria-hidden="true" /> Check supplier reliability
          </button>
          {isMockMode && (
            <>
              <button onClick={handleRush} disabled={rush}>
                {rush ? `Rush active (demand x${RUSH_MULTIPLIER})` : "Simulate rush"}
              </button>
              <button onClick={handleReset}>Reset demo data</button>
            </>
          )}
        </div>
      </div>

      {page.error && <div className="error">{page.error}</div>}
      {message && (
        <div className={message.kind === "error" ? "error" : "success"} role="status">
          {message.text} {message.link && <a href={message.link}>Track it on the map</a>}
        </div>
      )}
      {delayedInbound.length > 0 && (
        <div className="notice">
          Restock {delayedInbound.map((s, n) => (
            <span key={s.id}>{n > 0 && ", "}<a href={`#/tracker/${s.id}`}>{s.trackingNumber}</a></span>
          ))} is delayed, so supplier lead times are extended by {DELAY_DAYS} days.
        </div>
      )}

      {page.loading ? (
        <p className="empty">Loading inventory...</p>
      ) : (
        <>
          <InventorySummary items={items} />
          <div className="inv-grid">
            <section className="panel">
              <InventoryTable items={items} selectedId={selected?.id} onSelect={select} />
              <p className="legend">Stockout date counts restocks already on the way. Days of cover uses stock on hand only.</p>
              <StockChart item={selected} />
            </section>
            <section className="panel">
              <h2>Recommendations</h2>
              <Recommendations items={items} busyId={busyId} onCreate={handleRestock} onSelect={select} onCompare={checkSuppliers} />
            </section>
          </div>
        </>
      )}
    </div>
  );
}
