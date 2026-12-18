import { useSearchParams } from "react-router-dom";
import { ShieldCheck } from "lucide-react";
import useInventoryPage from "../hooks/useInventoryPage.js";
import { isMockMode, RUSH_MULTIPLIER } from "../services/inventoryService.js";
import { DELAY_DAYS } from "../lib/inventoryMath.js";
import InventorySummary from "../components/InventorySummary.jsx";
import InventoryTable from "../components/InventoryTable.jsx";
import StockChart from "../components/StockChart.jsx";
import Recommendations from "../components/Recommendations.jsx";
import InventoryAlerts from "../components/InventoryAlerts.jsx";
import LiveMonitor from "../components/LiveMonitor.jsx";

const select = (id) => { window.location.hash = `#/inventory/${id}`; };

// Opens the Suppliers page already filtered to this product. When a stockout is forecast, its day is passed
// along (needBy) so each supplier can be checked against it. See SupplierReliability.jsx for the URL format.
const checkSuppliers = (item) => {
  const q = new URLSearchParams({ product: item.id, from: "inventory" });
  if (item.stockoutDay != null) q.set("needBy", item.stockoutDay);
  window.location.hash = `#/m/suppliers?${q}`;
};

export default function Inventory({ focusId }) {
  const inv = useInventoryPage();
  const { items, delayedInbound, message, busyId, rush } = inv;
  const focusAlert = useSearchParams()[0].get("alert"); // set by the alert bell: opens that alert expanded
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
            title={selected ? `Find reliable suppliers for ${selected.name}` : "Loading products"}>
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
          {message.text} {message.link && <a href={message.link}>{message.linkLabel ?? "Track it on the map"}</a>}
        </div>
      )}
      {inv.status && (!inv.status.enabled || inv.status.lastRun?.status !== "SUCCESS") && <div className="notice">{!inv.status.enabled ? "Automatic monitoring is disabled on the server." : "Waiting for a successful server monitoring scan; alerts may be stale."}</div>}
      {delayedInbound.length > 0 && (
        <div className="notice">
          Restock {delayedInbound.map((s, n) => (
            <span key={s.id}>{n > 0 && ", "}<a href={`#/tracker/${s.id}`}>{s.trackingNumber}</a></span>
          ))} is delayed{isMockMode ? `, so supplier lead times are extended by ${DELAY_DAYS} days.` : ". Check the server forecast for the impact."}
        </div>
      )}

      {page.loading ? (
        <p className="empty">Loading inventory...</p>
      ) : (
        <>
          <InventorySummary items={items} />
          <InventoryAlerts alerts={inv.alerts} counts={inv.counts} focusId={focusAlert} busyId={busyId}
            onCreate={handleRestock} onFindSuppliers={checkSuppliers} />
          <LiveMonitor items={items} checkedAt={inv.checkedAt} status={inv.status} onSelect={select} />
          <div className="inv-grid">
            <section className="panel">
              <InventoryTable items={items} selectedId={selected?.id} onSelect={select} />
              <p className="legend">Stockout date counts scheduled restocks. Days of cover uses {isMockMode ? "stock on hand" : "available stock after reservations"}.</p>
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
