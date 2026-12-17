// All data + actions for the Shipments page. The page only composes components.
import { useState } from "react";
import usePolling from "./usePolling.js";
import { getShipments, createShipment, updateShipmentStatus, cancelShipment, currentTime } from "../services/shipmentService.js";
import { getCatalog } from "../services/catalogService.js";

export const POLL_MS = 3000;
// GET /api/shipments; the time is read in the same step, so "due in 4 h" matches the data.
const loadShipments = async () => ({ list: await getShipments(), now: currentTime() });

export default function useShipmentTracker() {
  const ships = usePolling(loadShipments, POLL_MS);
  const catalog = usePolling(getCatalog, 30000);
  const [message, setMessage] = useState(null); // { kind: "error" | "success", text }
  const [busy, setBusy] = useState(false);

  const act = async (fn, success) => {
    setBusy(true);
    setMessage(null);
    try {
      const result = await fn();
      if (success) setMessage({ kind: "success", text: success(result) });
      ships.reload();
      return result;
    } catch (e) {
      setMessage({ kind: "error", text: e.message });
      return null;
    } finally {
      setBusy(false);
    }
  };

  const products = catalog.data?.products ?? [];
  // The backend's "Insufficient stock for product 2" becomes a readable message.
  const text = message?.text?.replace(/Insufficient stock for product (\d+)/, (_, id) =>
    `Not enough ${products.find((p) => p.id === Number(id))?.name ?? "stock"} in stock for this shipment`);

  return {
    shipments: ships.data?.list ?? [],
    now: ships.data?.now ?? 0,
    loading: ships.loading,
    errors: [ships.error, catalog.error].filter(Boolean).slice(0, 1),
    catalog: catalog.data,
    message: message && { ...message, text },
    busy,
    create: (data) => act(() => createShipment(data), (s) => `Shipment ${s.trackingNumber} created.`),
    setStatus: (id, status) => act(() => updateShipmentStatus(id, status)),
    cancel: (s) => act(() => cancelShipment(s.id).then(() => true), () => `Shipment ${s.trackingNumber} cancelled.`),
  };
}
