// Live monitoring and approvals are authoritative on the server. Demo math stays in inventoryMath.js.
import { request } from "./http.js";
import { getInventory } from "./inventoryService.js";
import { getShipments } from "./shipmentService.js";
import { riskOf } from "../config/riskConfig.js";
import { SEVERITY, KINDS } from "../lib/alerts.js";

export function adaptMonitoring({ forecast, inventory, shipments, alerts, recommendations, status }) {
  const pending = new Map(recommendations.filter(r => r.status === "PENDING").map(r => [r.productId, r]));
  const items = forecast.map(f => {
    const raw = inventory.find(i => i.id === f.productId);
    const rec = pending.get(f.productId);
    return {
      ...f, id: f.productId, inbound: (raw?.inbound ?? []).filter(b => b.etaDays != null && b.etaDays >= 0 && b.expectedDeliveryAt && Date.parse(b.expectedDeliveryAt) >= Date.now() && !shipments.some(s => s.id === b.shipmentId && s.status === "DELAYED")).sort((a,b) => a.etaDays-b.etaDays),
      inboundQty: f.incoming, monitoringRecommendation: rec ? {
        approvalId: rec.id, supplierId: rec.supplierId, supplierName: rec.supplierName,
        quantity: rec.quantity, etaDays: rec.estimatedDeliveryDays, warning: rec.warning,
        lateByDays: rec.deadlineDays != null && rec.estimatedDeliveryDays != null ? Math.max(0, rec.estimatedDeliveryDays - rec.deadlineDays) : null,
      } : null,
    };
  }).sort((a,b) => riskOf(a.risk).order-riskOf(b.risk).order || (a.daysOfCover ?? Infinity)-(b.daysOfCover ?? Infinity) || a.id-b.id);
  const mapped = alerts.filter(a => a.status === "OPEN").map(a => {
    const shipment = a.entityType === "SHIPMENT" ? shipments.find(s => s.id === a.entityId) : null;
    const productId = a.entityType === "PRODUCT" ? a.entityId : shipment?.productId;
    const item = items.find(i => i.id === productId);
    const rec = a.entityType === "PRODUCT" ? item?.monitoringRecommendation ?? null : null;
    const kind = a.type === "REORDER_LEVEL" ? "REORDER_POINT" : a.type === "SHIPMENT_DELAYED" && shipment?.type === "INBOUND" ? "RESTOCK_DELAYED" : a.type;
    return {
      id: String(a.id), kind, severity: a.severity === "CRITICAL" ? "critical" : "warning",
      productId: item?.id, productName: item?.name, shipmentId: shipment?.id, item, rec,
      title: `${item?.name ?? a.reference ?? a.entityType}: ${KINDS[kind] ?? kind.replaceAll("_", " ").toLowerCase()}`,
      summary: a.message, explanation: [a.message],
      facts: [{label:"First detected",value:new Date(a.firstSeenAt).toLocaleString()}, ...(item ? [
        {label:"Available stock",value:`${item.available} ${item.unit}`},
        {label:"Days of cover",value:item.daysOfCover == null ? "n/a" : item.daysOfCover.toFixed(1)},
        {label:"Stockout date",value:item.stockoutDate ?? "Not projected"},
      ] : [])],
      actionText: rec ? rec.supplierId != null ? `Review a draft purchase order for ${rec.quantity} units from ${rec.supplierName}.` : rec.warning ?? "No eligible supplier; compare suppliers before ordering." : "Review the affected record before taking action.",
    };
  }).sort((a,b) => SEVERITY[a.severity].order-SEVERITY[b.severity].order || a.title.localeCompare(b.title));
  return { items, alerts: mapped, shipments, delayedInbound: shipments.filter(s => s.type === "INBOUND" && s.status === "DELAYED"),
    checkedAt: status.lastRun?.finishedAt ? Date.parse(status.lastRun.finishedAt) : null, status };
}

export async function getMonitoringSnapshot() {
  const [forecast, inventory, shipments, alerts, recommendations, status] = await Promise.all([
    request("/analytics/inventory"), getInventory(), getShipments(), request("/monitoring/alerts?status=OPEN&limit=500"),
    request("/monitoring/recommendations?status=PENDING&limit=500"), request("/monitoring/status"),
  ]);
  return adaptMonitoring({ forecast, inventory, shipments, alerts, recommendations, status });
}

export function approveRecommendation(rec) {
  if (rec.approvalId == null || rec.supplierId == null) throw new Error("An eligible supplier and a pending recommendation are required.");
  return request(`/monitoring/recommendations/${rec.approvalId}/approve`, { method:"POST", body:{supplierId:rec.supplierId,quantity:rec.quantity} });
}
