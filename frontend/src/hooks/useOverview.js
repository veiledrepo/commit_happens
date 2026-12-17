// Numbers for the "Track a shipment" overview page, plus the tracking-number search.
import { useState } from "react";
import usePolling from "./usePolling.js";
import { getShipments, getShipmentByTracking, currentTime } from "../services/shipmentService.js";
import { getInventory } from "../services/inventoryService.js";
import { forecast } from "../lib/inventoryMath.js";

const loadOverview = async () => {
  const [shipments, inventory] = await Promise.all([getShipments(), getInventory()]);
  return { shipments, inventory, now: currentTime() };
};

export function useOverview() {
  const { data, error, loading } = usePolling(loadOverview, 5000);
  if (!data) return { data: null, error, loading };
  const { items } = forecast(data.inventory, data.shipments);
  const active = data.shipments.filter((s) => s.status !== "DELIVERED");
  return {
    data, error, loading, now: data.now, active,
    delayed: active.filter((s) => s.status === "DELAYED"),
    restocks: active.filter((s) => s.type === "INBOUND"),
    atRisk: items.filter((i) => i.risk === "CRITICAL" || i.risk === "HIGH"),
  };
}

export function useTrackShipment() {
  const [number, setNumber] = useState("");
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const submit = async (e) => {
    e.preventDefault();
    if (!number.trim()) return;
    setBusy(true);
    try {
      setResult({ shipment: await getShipmentByTracking(number), now: currentTime() });
    } catch (err) {
      setResult({ error: err.status === 404 ? `No shipment found with tracking number ${number.trim().toUpperCase()}.` : err.message });
    } finally {
      setBusy(false);
    }
  };
  return { number, setNumber, result, busy, submit };
}
