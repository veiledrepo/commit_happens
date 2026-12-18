// Components consume the server-ranked view; live scores and recommendations are never recomputed.
import { request, USE_MOCK } from "./http.js";
import { api } from "./registry.js";
import { mockScorecard } from "./mock/scorecardMock.js";
import { bufferDays, ratingOf } from "../lib/supplierScore.js";

export function buildScorecardRequest({ productId = null, sortBy, order, needByDays = null, requiredQuantity = null }) {
  const params = { sortBy, order };
  if (productId != null) params.productId = productId;
  if (productId != null && needByDays != null) params.needByDays = needByDays;
  if (productId != null && requiredQuantity != null) params.requiredQuantity = requiredQuantity;
  const path = "/suppliers/scorecard/view";
  return { method: "GET", path, params, url: `${path}?${new URLSearchParams(params)}` };
}

export function toScorecard(raw) {
  if (!raw || !Array.isArray(raw.suppliers)) throw new Error("Invalid supplier scorecard response");
  const needByDays = raw.needByDays ?? null;
  return {
    ...raw,
    suppliers: raw.suppliers.map((r) => ({
      ...r,
      rating: r.reliabilityScore == null ? "NO_DATA" : (r.rating ?? ratingOf(r.reliabilityScore)),
      recommended: r.recommended === true,
      warnings: r.warnings ?? [],
      bufferDays: r.leadTimeDays == null ? null : bufferDays(r.leadTimeDays, needByDays),
    })),
  };
}

export async function getSupplierScorecard(args) {
  const sent = buildScorecardRequest(args);
  const raw = USE_MOCK ? await mockScorecard(await api.suppliers.list(), sent.params) : await request(sent.url);
  return { sent, result: toScorecard(raw) };
}
