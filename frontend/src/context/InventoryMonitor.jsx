/* eslint-disable react-refresh/only-export-components */
// Shared monitoring poller. Live mode reads authoritative backend forecasts and alerts; demo mode computes locally.
import { createContext, useContext, useEffect, useMemo, useRef } from "react";
import usePolling from "../hooks/usePolling.js";
import { getInventory } from "../services/inventoryService.js";
import { getShipments } from "../services/shipmentService.js";
import { forecast } from "../lib/inventoryMath.js";
import { buildAlerts, countAlerts, newAlerts } from "../lib/alerts.js";
import { USE_MOCK } from "../services/http.js";
import { getMonitoringSnapshot } from "../services/monitoringService.js";
import { useToast } from "./Toast.jsx";

export const MONITOR_INTERVAL_MS = 5000;

const loadSnapshot = async () => {
  if (!USE_MOCK) return getMonitoringSnapshot();
  const [inventory, shipments] = await Promise.all([getInventory(), getShipments()]);
  return { inventory, shipments, checkedAt: Date.now() };
};

const Ctx = createContext(null);
export const useMonitor = () => {
  const v = useContext(Ctx);
  if (!v) throw new Error("useMonitor must be used inside <InventoryMonitorProvider>");
  return v;
};

export function InventoryMonitorProvider({ children }) {
  const page = usePolling(loadSnapshot, MONITOR_INTERVAL_MS);
  const toast = useToast();

  const value = useMemo(() => {
    const demo = USE_MOCK && page.data ? forecast(page.data.inventory, page.data.shipments) : null;
    const { items, delayedInbound } = demo ?? page.data ?? { items: [], delayedInbound: [] };
    const alerts = demo ? buildAlerts(items, page.data.shipments) : page.data?.alerts ?? [];
    return {
      loading: page.loading, error: page.error, reload: page.reload,
      items, delayedInbound, shipments: page.data?.shipments ?? [],
      alerts, counts: countAlerts(alerts), status: page.data?.status, checkedAt: page.data?.checkedAt ?? null,
    };
  }, [page.data, page.loading, page.error, page.reload]);

  // Pop a toast when a NEW alert appears while the manager is working. The first load only records what is
  // already there (otherwise every page refresh would shout about old alerts).
  const seen = useRef(null);
  useEffect(() => {
    if (!page.data) return;
    const ids = new Set(value.alerts.map((a) => a.id));
    if (seen.current) {
      for (const a of newAlerts(seen.current, value.alerts)) {
        toast(a.severity === "critical" ? "error" : "success", `${a.severity === "critical" ? "Critical alert" : "New alert"}: ${a.title}`);
      }
    }
    seen.current = ids;
  }, [value.alerts, page.data, toast]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
