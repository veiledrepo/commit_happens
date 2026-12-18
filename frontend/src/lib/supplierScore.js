// Demo-only scoring helpers. Live business decisions are made by Spring Boot.
import { COMBINED_WEIGHTS, MIN_BUFFER_DAYS, RATINGS, WEIGHTS, sortOption } from "../config/reliabilityConfig.js";
const round = n => Math.round(n * 100) / 100;
export const reliabilityScore = ({ onTimeRate, fillRate, completionRate }, weights = WEIGHTS) =>
  [onTimeRate,fillRate,completionRate].some(v=>v==null) ? null : round(weights.onTime*onTimeRate + weights.fillRate*fillRate + weights.completion*completionRate);
export const speedScore = days => 100 / (1 + days);
export const combinedScore = ({ reliabilityScore: rel, leadTimeDays }, w = COMBINED_WEIGHTS) =>
  rel == null ? null : round(w.reliability*rel + w.speed*speedScore(leadTimeDays));
export const ratingOf = score => score == null ? "NO_DATA" : (Object.entries(RATINGS).find(([,band])=>score>=band.min)?.[0] ?? "POOR");
export const bufferDays = (lead, deadline) => lead == null || deadline == null ? null : round(deadline-lead);
export function sortRows(rows, sortBy, order) {
  const { metric } = sortOption(sortBy);
  const dir = order === "ASC" ? 1 : -1;
  return [...rows].sort((a,b)=>{
    if (a[metric]==null || b[metric]==null) return a[metric]==null && b[metric]==null ? a.supplierId-b.supplierId : a[metric]==null ? 1 : -1;
    return (a[metric]-b[metric])*dir || a.supplierId-b.supplierId;
  });
}
export function pickRecommended(rows, deadline, quantity = null) {
  const eligible=rows.filter(r=>r.reliabilityScore!=null && (deadline==null || bufferDays(r.leadTimeDays,deadline)>=MIN_BUFFER_DAYS)
      && (quantity==null || r.maxOrderQuantity>=quantity));
  return [...eligible].sort((a,b)=>b.combinedScore-a.combinedScore || a.leadTimeDays-b.leadTimeDays || a.supplierId-b.supplierId)[0]?.supplierId ?? null;
}
export function averageStats(stats) {
  const total=stats.reduce((sum,s)=>sum+s.orders,0);
  const avg=key=>round(stats.reduce((sum,s)=>sum+s[key]*s.orders,0)/total);
  return {leadTimeDays:Math.ceil(avg("leadTimeDays")),onTimeRate:avg("onTimeRate"),fillRate:avg("fillRate"),completionRate:avg("completionRate"),ordersConsidered:total,productCount:stats.length};
}
