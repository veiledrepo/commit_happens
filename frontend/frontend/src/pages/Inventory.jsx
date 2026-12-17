import { useCallback, useEffect, useMemo, useState } from "react";
import {
  getInventory,
  createRestockShipment,
  simulateRush,
  resetInventory,
  isRushActive,
  isMockMode,
  RUSH_MULTIPLIER,
} from "../services/inventoryService.js";
import { getShipments } from "../services/shipmentService.js";
import { prepare } from "../lib/inventoryMath.js";
import InventorySummary from "../components/InventorySummary.jsx";
import InventoryTable from "../components/InventoryTable.jsx";
import StockChart from "../components/StockChart.jsx";
import Recommendations from "../components/Recommendations.jsx";

const DELAY_DAYS = 2;

export default function Inventory() {
  const [raw, setRaw] = useState([]);
  const [hasDelays, setHasDelays] = useState(false);
  const [selectedId, setSelectedId] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [rush, setRush] = useState(isRushActive());

  const load = useCallback(async () => {
    try {
      setRaw(await getInventory());
      const shipments = await getShipments();
      setHasDelays(shipments.some((s) => s.status === "DELAYED"));
      setError(null);
    } catch {
      setError("Can't reach the server. Check that the backend is running and VITE_API_URL is correct.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  // A delayed shipment on the Tracker adds days to every supplier lead time.
  const items = useMemo(
    () => prepare(raw.map((i) => ({ ...i, leadTimeDays: i.leadTimeDays + (hasDelays ? DELAY_DAYS : 0) }))),
    [raw, hasDelays]
  );

  // Show the most at-risk product first until the user picks one.
  const selected = items.find((i) => i.id === selectedId) ?? items[0];

  const handleRestock = async (item, rec) => {
    setBusyId(item.id);
    try {
      await createRestockShipment({
        productId: item.id,
        quantity: rec.quantity,
        expedite: rec.expedite,
      });
      await load();
      setSelectedId(item.id);
    } catch {
      setError("Couldn't create the restock shipment. Try again.");
    } finally {
      setBusyId(null);
    }
  };

  const handleRush = async () => {
    await simulateRush();
    setRush(true);
    await load();
  };

  const handleReset = async () => {
    await resetInventory();
    setRush(false);
    setSelectedId(null);
    await load();
  };

  return (
    <div>
      <header>
        <div>
          <h1>Inventory</h1>
          <p>Stock cover, stockout dates and restock advice</p>
        </div>
        {isMockMode && (
          <div className="actions">
            <button onClick={handleRush} disabled={rush}>
              {rush ? `Rush active (demand x${RUSH_MULTIPLIER})` : "Simulate rush"}
            </button>
            <button onClick={handleReset}>Reset</button>
          </div>
        )}
      </header>

      {error && <div className="error">{error}</div>}
      {hasDelays && (
        <div className="notice">A shipment is delayed, so lead times are extended by {DELAY_DAYS} days.</div>
      )}

      {loading ? (
        <p className="empty">Loading inventory...</p>
      ) : (
        <>
          <InventorySummary items={items} />
          <div className="inv-grid">
            <section className="panel">
              <InventoryTable items={items} selectedId={selected?.id} onSelect={setSelectedId} />
              <p className="legend">Stockout date counts inbound shipments. Days of cover uses stock on hand only.</p>
              <StockChart item={selected} />
            </section>
            <section className="panel">
              <h2>Recommendations</h2>
              <Recommendations
                items={items}
                busyId={busyId}
                onCreate={handleRestock}
                onSelect={setSelectedId}
              />
            </section>
          </div>
        </>
      )}
    </div>
  );
}
