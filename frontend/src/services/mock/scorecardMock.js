// Explicitly simulated historical stats, matching the live view structure and weighting.
import { supplierProducts } from "../../data/seeds.js";
import { COMBINED_WEIGHTS, URGENT_WEIGHTS, WEIGHTS } from "../../config/reliabilityConfig.js";
import { averageStats, combinedScore, pickRecommended, ratingOf, reliabilityScore, sortRows } from "../../lib/supplierScore.js";
export function mockScorecard(suppliers, { productId, sortBy, order, needByDays, requiredQuantity }) {
  const rows = [];
  const combinedWeights=needByDays==null?COMBINED_WEIGHTS:URGENT_WEIGHTS;
  for (const s of suppliers.filter(x=>x.status==="Active")) {
    const stats=supplierProducts.filter(p=>p.supplierId===s.id&&(productId==null||p.productId===Number(productId)));
    if (!stats.length && productId != null) continue;
    const merged=stats.length===1?{...stats[0],ordersConsidered:stats[0].orders,productCount:1}:stats.length?averageStats(stats):{leadTimeDays:s.leadTimeDays,onTimeRate:null,fillRate:null,completionRate:null,ordersConsidered:0};
    const score=reliabilityScore(merged);
    const row={...merged,supplierId:s.id,name:s.name,city:s.city,reliabilityScore:score,rating:ratingOf(score),warnings:score==null?["NO_RELIABILITY_HISTORY"]:[]};
    rows.push({...row,combinedScore:combinedScore(row,combinedWeights)});
  }
  const recommendedId=productId==null?null:pickRecommended(rows,needByDays,requiredQuantity);
  return {sortedBy:sortBy,order,productId:productId??null,needByDays:needByDays??null,requiredQuantity:requiredQuantity??null,
    generatedAt:new Date().toISOString(),weights:WEIGHTS,combinedWeights,mode:needByDays==null?"BALANCED":"URGENT",recommendedSupplierId:recommendedId,
    warning:productId!=null&&recommendedId==null?"No supplier meets known requirements; review deadline, quantity and missing history/capacity.":null,
    suppliers:sortRows(rows,sortBy,order).map((r,i)=>({...r,rank:i+1,recommended:r.supplierId===recommendedId}))};
}
