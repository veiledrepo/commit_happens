// Data, forecast and restock actions for the Inventory page.
import { useState } from "react";
import { createRestockShipment, simulateRush, resetDemo, isRushActive, isMockMode } from "../services/inventoryService.js";
import { approveRecommendation } from "../services/monitoringService.js";
import { useMonitor } from "../context/InventoryMonitor.jsx";

export default function useInventoryPage() {
  // The live data (polled every 5 s) comes from the shared inventory monitor, so this page, the alert bell
  // and the dashboard always show the same numbers. See context/InventoryMonitor.jsx.
  const page = useMonitor();
  const [message, setMessage] = useState(null); // { kind, text, link }
  const [busyId, setBusyId] = useState(null);
  const [rush, setRush] = useState(() => isMockMode && isRushActive());

  const restock = async (item, rec) => {
    setBusyId(item.id);
    setMessage(null);
    try {
      if (!isMockMode) {
        const result = await approveRecommendation(rec);
        setMessage({ kind: "success", text: `Draft purchase order #${result.purchaseOrderId} created for ${rec.quantity} ${item.unit} of ${item.name}. Review it before sending.`, link: "#/m/purchase-orders", linkLabel: "Open purchase orders" });
        page.reload();
        return;
      }
      const s = await createRestockShipment({ productId: item.id, quantity: rec.quantity, expedite: rec.expedite });
      setMessage({ kind: "success", text: `Restock ${s.trackingNumber} created: ${s.quantity} ${item.unit} of ${item.name} on the way.`, link: `#/tracker/${s.id}` });
      page.reload();
    } catch (e) {
      setMessage({ kind: "error", text: e.message });
      page.reload();
    } finally {
      setBusyId(null);
    }
  };
  const startRush = async () => { await simulateRush(); setRush(true); page.reload(); };
  const reset = async () => { await resetDemo(); setRush(false); setMessage(null); page.reload(); };

  return {
    loading: page.loading, error: page.error, items: page.items, delayedInbound: page.delayedInbound,
    alerts: page.alerts, counts: page.counts, checkedAt: page.checkedAt, status: page.status,
    message, busyId, rush, restock, startRush, reset,
  };
}
