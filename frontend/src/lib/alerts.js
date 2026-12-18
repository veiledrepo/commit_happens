// Inventory alerts (Checkpoint 4: automated inventory monitoring).
// Pure functions: the same forecast numbers the Inventory page shows are turned into alerts, so the bell in the
// top bar, the Inventory page and the dashboard always agree. Demo mode only. Live alerts are adapted in monitoringService.js.
import { DELAY_DAYS, SAFETY_DAYS, formatDate, recommend } from "./inventoryMath.js";

export const SEVERITY = {
  critical: { label: "Critical", color: "#b91c1c", order: 0 },
  warning: { label: "Warning", color: "#b45309", order: 1 },
};

export const KINDS = {
  OUT_OF_STOCK: "Out of stock",
  STOCKOUT_RISK: "Stockout forecast",
  REORDER_POINT: "Reorder point reached",
  RESTOCK_DELAYED: "Restock delayed",
  SHIPMENT_DELAYED: "Shipment delayed",
  INBOUND_ETA_UNCERTAIN: "Inbound ETA uncertain",
  ORDER_OVERDUE: "Customer order overdue",
  PURCHASE_ORDER_OVERDUE: "Purchase order overdue",
  DRIVER_LICENCE_EXPIRED: "Driver licence expired",
  VEHICLE_MAINTENANCE_DUE: "Vehicle maintenance due",
};

const n0 = (n) => Math.round(n).toLocaleString("en-IN");
const days = (n) => `${n} day${n === 1 ? "" : "s"}`;

function facts(item) {
  return [
    { label: "On hand", value: `${n0(item.onHand)} ${item.unit}` },
    { label: "Daily use", value: `${n0(item.dailyUse)} ${item.unit}/day` },
    { label: "Days of cover", value: Number.isFinite(item.daysOfCover) ? `${item.daysOfCover.toFixed(1)} days` : "n/a" },
    { label: "Stockout date", value: item.stockoutDate ?? "None in 30 days" },
    { label: "Supplier lead time", value: days(item.leadTimeDays) },
    { label: "Reorder point", value: `${n0(item.reorderPoint)} ${item.unit}` },
    { label: "Already on the way", value: item.inboundQty > 0 ? `${n0(item.inboundQty)} ${item.unit}` : "Nothing" },
  ];
}

function actionText(rec) {
  if (!rec) return null;
  const when = `arrives in ${days(rec.etaDays)} (${formatDate(rec.etaDays)})`;
  const late = rec.lateByDays > 0 ? ` Even expedited it lands ${days(rec.lateByDays)} after the stockout, so also check other suppliers.` : "";
  return `Order ${n0(rec.quantity)} units${rec.expedite ? ", expedited" : ""}; it ${when}.${late}`;
}

/**
 * items: enriched inventory items from forecast() (risk, stockoutDay, reorderPoint, ...).
 * shipments: all shipments (used for delayed restocks).
 * Returns alerts, most severe first. Alert ids are stable (kind + product or shipment), so they work in URLs.
 */
export function buildAlerts(items, shipments = []) {
  const alerts = [];
  for (const item of items) {
    const rec = recommend(item);
    const base = { productId: item.id, productName: item.name, sku: item.sku, unit: item.unit, item, rec, facts: facts(item), actionText: actionText(rec) };
    const cover = Number.isFinite(item.daysOfCover) ? item.daysOfCover.toFixed(1) : null;
    const onTheWay = item.inbound.length > 0
      ? ` A restock of ${n0(item.inboundQty)} ${item.unit} is already on the way (first arrival in ${days(item.inbound[0].etaDays)}).`
      : " Nothing is on the way yet.";

    if (item.risk === "CRITICAL" && item.onHand <= 0) {
      alerts.push({
        ...base, id: `OUT_OF_STOCK-${item.id}`, kind: "OUT_OF_STOCK", severity: "critical",
        title: `${item.name} is out of stock`,
        summary: item.inbound.length > 0 ? `Shelves are empty. Restock arrives in ${days(item.inbound[0].etaDays)}.` : "Shelves are empty and nothing is on the way.",
        explanation: [
          `There are no ${item.unit} of ${item.name} on hand, and demand is about ${n0(item.dailyUse)} ${item.unit} a day, so orders for it cannot be served.`,
          onTheWay.trim(),
        ],
      });
    } else if (item.risk === "CRITICAL") {
      alerts.push({
        ...base, id: `STOCKOUT_RISK-${item.id}`, kind: "STOCKOUT_RISK", severity: "critical",
        title: `${item.name} will run out ${item.stockoutDay === 0 ? "today" : `on ${item.stockoutDate}`}`,
        summary: `${cover ?? "?"} days of cover left, but a normal restock takes ${days(item.leadTimeDays)}.`,
        explanation: [
          `At about ${n0(item.dailyUse)} ${item.unit} a day, the ${n0(item.onHand)} ${item.unit} on hand last ${cover} days. The forecast shows stock running out on day ${item.stockoutDay} (${item.stockoutDate}).`,
          `The supplier needs ${days(item.leadTimeDays)} to deliver, which is longer than the stock lasts, so an order placed now would arrive too late unless it is expedited.${onTheWay}`,
        ],
      });
    } else if (item.risk === "HIGH") {
      alerts.push({
        ...base, id: `REORDER_POINT-${item.id}`, kind: "REORDER_POINT", severity: "warning",
        title: `${item.name} has reached its reorder point`,
        summary: `${n0(item.onHand + item.inboundQty)} ${item.unit} in stock and inbound, reorder point is ${n0(item.reorderPoint)}.`,
        explanation: [
          `Stock plus restocks already on the way (${n0(item.onHand + item.inboundQty)} ${item.unit}) is at or below the reorder point of ${n0(item.reorderPoint)} ${item.unit}. The reorder point is daily use x (lead time of ${days(item.leadTimeDays)} + ${days(SAFETY_DAYS)} safety stock).`,
          `Stock is not critical yet${item.stockoutDate ? `, but it is forecast to run out on ${item.stockoutDate}` : ""}. Ordering now keeps it that way.${onTheWay}`,
        ],
      });
    }
  }

  // A late restock matters even when the product itself is not yet at risk.
  for (const s of shipments) {
    if (s.type !== "INBOUND" || s.status !== "DELAYED") continue;
    const item = items.find((i) => i.id === s.productId);
    if (!item) continue;
    alerts.push({
      id: `RESTOCK_DELAYED-${s.id}`, kind: "RESTOCK_DELAYED", severity: "warning",
      productId: item.id, productName: item.name, sku: item.sku, unit: item.unit, item, rec: null, shipmentId: s.id,
      title: `Restock ${s.trackingNumber} is delayed`,
      summary: `${n0(s.quantity)} ${item.unit} of ${item.name} from ${s.origin} is running late.`,
      explanation: [
        `Restock ${s.trackingNumber} (${n0(s.quantity)} ${item.unit} of ${item.name}, ${s.origin} to ${s.destination}) is marked delayed${s.note ? `: ${s.note}` : ""}.`,
        `While a restock is delayed, supplier lead times are extended by ${days(DELAY_DAYS)} in the forecast, so stockout dates can move earlier.`,
      ],
      facts: facts(item), actionText: null,
    });
  }

  return alerts.sort((a, b) => SEVERITY[a.severity].order - SEVERITY[b.severity].order || a.productName.localeCompare(b.productName));
}

export const countAlerts = (alerts) => ({
  critical: alerts.filter((a) => a.severity === "critical").length,
  warning: alerts.filter((a) => a.severity === "warning").length,
  total: alerts.length,
});

/** Where an alert opens: the Inventory tab, product selected, alert expanded. */
export const alertHref = (alert) => `#/inventory${alert.productId == null ? "" : "/" + alert.productId}?alert=${encodeURIComponent(alert.id)}`;

/** Alerts that were not in the previous set (for toast notifications). */
export const newAlerts = (previousIds, alerts) => alerts.filter((a) => !previousIds.has(a.id));
