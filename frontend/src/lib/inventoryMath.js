import { riskOf } from "../config/riskConfig.js";

// All inventory calculations live here so the rules are easy to read and change.
// The backend only needs to send raw numbers (onHand, dailyUse, leadTimeDays, inbound).
// Everything else (days of cover, stockout date, risk, recommendation) is derived below.

export const HORIZON_DAYS = 30; // how far the projection looks ahead
export const SAFETY_DAYS = 2; // extra days of stock kept on top of the supplier lead time
export const TARGET_DAYS = 21; // a restock should cover this many days after it arrives
export const PACK_SIZE = 10; // order quantities are rounded up to a multiple of this

const addDays = (offset) => {
  const d = new Date();
  d.setHours(0, 0, 0, 0);
  d.setDate(d.getDate() + offset);
  return d;
};

export const formatDate = (offset) =>
  addDays(offset).toLocaleDateString("en-IN", { day: "numeric", month: "short" });

/**
 * Day-by-day projection.
 * Day 0 is today. Stock shown for day d is the stock at the start of that day,
 * after any inbound shipment due that day has arrived. Demand that cannot be
 * served is lost, so stock never goes below zero.
 */
export function project(item, days = HORIZON_DAYS) {
  const points = [];
  let stock = item.onHand;
  let stockoutDay = null;
  for (let d = 0; d <= days; d++) {
    for (const inb of item.inbound) if (inb.etaDays === d) stock += inb.quantity;
    points.push({ day: d, date: formatDate(d), stock: Math.round(stock) });
    if (stockoutDay === null && stock - item.dailyUse < 0) stockoutDay = d;
    stock = Math.max(0, stock - item.dailyUse);
  }
  return { points, stockoutDay };
}

/**
 * Risk rules:
 *  CRITICAL  stock runs out before a normal restock order could arrive
 *            (stockout day <= supplier lead time), counting inbound already on the way.
 *  HIGH      not critical yet, but stock plus inbound has dropped to the reorder point,
 *            so an order should go out now.
 *  OK        otherwise.
 */
export function enrich(item) {
  const inboundQty = item.inbound.reduce((sum, i) => sum + i.quantity, 0);
  const reorderPoint = Math.ceil(item.dailyUse * (item.leadTimeDays + SAFETY_DAYS));
  const daysOfCover = item.dailyUse > 0 ? item.onHand / item.dailyUse : Infinity;
  const { points, stockoutDay } = project(item);
  const position = item.onHand + inboundQty;

  let risk = "OK";
  if (!(item.dailyUse > 0)) risk = "NO_DATA"; // no usage recorded yet, so nothing to forecast
  else if (stockoutDay !== null && stockoutDay <= item.leadTimeDays) risk = "CRITICAL";
  else if (position <= reorderPoint) risk = "HIGH";

  return {
    ...item,
    inboundQty,
    reorderPoint,
    daysOfCover,
    stockoutDay,
    stockoutDate: stockoutDay === null ? null : formatDate(stockoutDay),
    risk,
    projection: points,
  };
}

/** Restock advice for an enriched item that needs action, or null if none is needed. */
export function recommend(item) {
  if (item.risk !== "CRITICAL" && item.risk !== "HIGH") return null;
  const target = item.dailyUse * (item.leadTimeDays + TARGET_DAYS);
  const gap = Math.max(target - (item.onHand + item.inboundQty), item.dailyUse * 3);
  const quantity = Math.ceil(gap / PACK_SIZE) * PACK_SIZE;

  const expedite = item.risk === "CRITICAL";
  const etaDays = expedite ? Math.max(1, Math.ceil(item.leadTimeDays / 2)) : item.leadTimeDays;
  const lateByDays = item.stockoutDay === null ? 0 : Math.max(0, etaDays - item.stockoutDay);

  return { quantity, expedite, etaDays, lateByDays };
}

const bySeverity = (a, b) => riskOf(a.risk).order - riskOf(b.risk).order || (a.daysOfCover - b.daysOfCover || 0);

export const prepare = (rawItems) => rawItems.map(enrich).sort(bySeverity);

export const DELAY_DAYS = 2; // extra lead time while a supplier delivery is late

/**
 * Links Checkpoint 1 to Checkpoint 2: if a restock (INBOUND) shipment from a
 * supplier is delayed on the Tracker, every supplier lead time is extended by
 * DELAY_DAYS before the forecast runs.
 */
export function forecast(rawItems, shipments) {
  const delayedInbound = shipments.filter((s) => s.type === "INBOUND" && s.status === "DELAYED");
  const extra = delayedInbound.length > 0 ? DELAY_DAYS : 0;
  const items = prepare(rawItems.map((i) => ({ ...i, leadTimeDays: i.leadTimeDays + extra })));
  return { items, delayedInbound };
}
