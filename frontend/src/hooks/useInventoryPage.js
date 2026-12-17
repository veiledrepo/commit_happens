// Data, forecast and restock actions for the Inventory page.
import { useMemo, useState } from "react";
import usePolling from "./usePolling.js";
import { getInventory, createRestockShipment, simulateRush, resetDemo, isRushActive, isMockMode } from "../services/inventoryService.js";
import { getShipments } from "../services/shipmentService.js";
import { forecast } from "../lib/inventoryMath.js";

// Stock changes when a restock is delivered, and a delayed restock changes the forecast.
const loadPage = async () => {
  const [inventory, shipments] = await Promise.all([getInventory(), getShipments()]);
  return { inventory, shipments };
};

export default function useInventoryPage() {
  const page = usePolling(loadPage, 5000);
  const [message, setMessage] = useState(null); // { kind, text, link }
  const [busyId, setBusyId] = useState(null);
  const [rush, setRush] = useState(() => isMockMode && isRushActive());

  const { items, delayedInbound } = useMemo(
    () => (page.data ? forecast(page.data.inventory, page.data.shipments) : { items: [], delayedInbound: [] }),
    [page.data]
  );

  const restock = async (item, rec) => {
    setBusyId(item.id);
    setMessage(null);
    try {
      const s = await createRestockShipment({ productId: item.id, quantity: rec.quantity, expedite: rec.expedite });
      setMessage({ kind: "success", text: `Restock ${s.trackingNumber} created: ${s.quantity} ${item.unit} of ${item.name} on the way.`, link: `#/tracker/${s.id}` });
      page.reload();
    } catch (e) {
      setMessage({ kind: "error", text: e.message });
    } finally {
      setBusyId(null);
    }
  };
  const startRush = async () => { await simulateRush(); setRush(true); page.reload(); };
  const reset = async () => { await resetDemo(); setRush(false); setMessage(null); page.reload(); };

  return { loading: page.loading, error: page.error, items, delayedInbound, message, busyId, rush, restock, startRush, reset };
}
