import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { ArrowDownUp, ArrowLeft, Server, X } from "lucide-react";
import useSupplierScorecard from "../hooks/useSupplierScorecard.js";
import { getCatalog } from "../services/catalogService.js";
import { isMockMode } from "../services/inventoryService.js";
import { ORDERS, SORT_OPTIONS, WEIGHTS, ratingInfo, sortOption } from "../config/reliabilityConfig.js";
import ScoreDonut from "./ScoreDonut.jsx";
import ReliabilityBarChart from "./ReliabilityBarChart.jsx";
import "../styles/supplier-reliability.css";

const num = (v) => (v == null || v === "" || !Number.isSafeInteger(Number(v)) || Number(v) < 0 ? null : Number(v));
const show = (v, suffix = "") => v == null ? "—" : `${v}${suffix}`;

function Arrival({ buffer, needBy }) {
  if (buffer == null) return null;
  const text = buffer > 0 ? `Estimated ${buffer} d before stockout`
    : buffer === 0 ? "Estimated arrival on the stockout day"
    : `Estimated ${-buffer} d after stockout`;
  return <p className={buffer >= 0 ? "sr-arrival ok" : "sr-arrival bad"}>{text} (day {needBy})</p>;
}

function SupplierCard({ s, needBy }) {
  const { label, color } = ratingInfo(s.rating);
  return (
    <li className={s.recommended ? "sr-card rec" : "sr-card"}>
      <div className="sr-card-top">
        <span className="sr-rank" aria-label={`Rank ${s.rank}`}>#{s.rank}</span>
        <div className="sr-name">
          <strong>{s.name}</strong>
          <span className="muted">{s.city}{s.productCount > 1 ? ` · average over ${s.productCount} products` : ""}</span>
        </div>
        {s.recommended && <span className="pill ok">Recommended</span>}
      </div>
      <div className="sr-card-body">
        <ScoreDonut score={s.reliabilityScore} rating={s.rating} />
        <div>
          <span className="badge" style={{ "--c": color }}><i /> {label}</span>
          <dl className="sr-stats">
            <div><dt>On-time</dt><dd>{show(s.onTimeRate, "%")}</dd></div>
            <div><dt>Fill rate</dt><dd>{show(s.fillRate, "%")}</dd></div>
            <div><dt>Delivery</dt><dd>{show(s.leadTimeDays, " d")}</dd></div>
            <div><dt>Orders</dt><dd>{show(s.ordersConsidered)}</dd></div>
          </dl>
        </div>
      </div>
      <Arrival buffer={s.bufferDays} needBy={needBy} />
      {s.warnings?.length > 0 && <p className="muted">{s.warnings.map(w => w.toLowerCase().replaceAll("_", " ")).join(" · ")}</p>}
    </li>
  );
}

// The supplier reliability check: filter by product, sort by reliability or delivery time, see ratings as charts.
// All state lives in the URL (#/m/suppliers?product=3&sort=RELIABILITY&order=DESC&needBy=7), so the Inventory page
// can open it pre-filtered and a manager can bookmark or share a view.
export default function SupplierReliability() {
  const [sp, setSp] = useSearchParams();
  const productId = num(sp.get("product"));
  const needByDays = num(sp.get("needBy"));
  const requiredQuantity = num(sp.get("quantity"));
  const sortBy = sortOption(sp.get("sort")).key;
  const opt = sortOption(sortBy);
  const order = ORDERS.includes(sp.get("order")) ? sp.get("order") : opt.defaultOrder;
  const fromInventory = sp.get("from") === "inventory";

  const update = (patch) => setSp((prev) => {
    const next = new URLSearchParams(prev);
    for (const [k, v] of Object.entries(patch)) (v == null || v === "" ? next.delete(k) : next.set(k, v));
    return next;
  }, { replace: true });

  const [products, setProducts] = useState([]);
  useEffect(() => { getCatalog().then((c) => setProducts(c.products ?? []), () => setProducts([])); }, []);
  const productName = products.find((p) => p.id === productId)?.name;

  const { data, error, loading, reload } = useSupplierScorecard({ productId, sortBy, order, needByDays, requiredQuantity });
  // data = { sent: the request we made, result: the server's ranked answer }
  const sent = data?.sent;
  const result = data?.result;
  const rows = result?.suppliers ?? [];
  const confirmed = result && result.sortedBy === sent.params.sortBy && result.order === sent.params.order;
  const weights = result?.weights ?? WEIGHTS;
  const combinedWeights = result?.combinedWeights ?? { reliability: .5, speed: .5 };

  return (
    <section className="panel sr" aria-labelledby="sr-title">
      <div className="sr-head">
        <div>
          <h2 id="sr-title">Supplier reliability check</h2>
          <p className="muted">Rate suppliers for a product by how reliably and how fast they deliver.</p>
        </div>
        {fromInventory && <a className="button sr-back" href="#/inventory"><ArrowLeft size={14} aria-hidden="true" /> Back to Inventory</a>}
      </div>

      <div className="toolbar sr-controls">
        <label>Product
          <select value={productId ?? ""} onChange={(e) => update({ product: e.target.value, needBy: null, quantity: null })}>
            <option value="">All products</option>
            {products.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
        </label>
        <label>Rank by
          <select value={sortBy} onChange={(e) => update({ sort: e.target.value, order: null })}>
            {SORT_OPTIONS.map((o) => <option key={o.key} value={o.key}>{o.label}</option>)}
          </select>
        </label>
        <button type="button" onClick={() => update({ order: order === "ASC" ? "DESC" : "ASC" })} aria-label="Reverse the sort order">
          <ArrowDownUp size={14} aria-hidden="true" /> {opt.orderLabels[order]}
        </button>
        {needByDays != null && (
          <span className="pill" title="Taken from the Inventory forecast">
            Stockout in {needByDays} d
            <button type="button" className="sr-x" aria-label="Clear stockout date" onClick={() => update({ needBy: null, quantity: null })}><X size={12} aria-hidden="true" /></button>
          </span>
        )}
      </div>

      {sent && (
        <div className={confirmed ? "sr-sent" : "sr-sent warn"} role="status">
          <Server size={16} aria-hidden="true" />
          <div>
            <p>
              <strong>Ranked by {sortOption(sent.params.sortBy).describe(sent.params.order)}</strong>
              {sent.params.productId != null ? ` for ${products.find((p) => p.id === sent.params.productId)?.name ?? "this product"}` : " across all products"}.
              {" "}{confirmed ? "The server confirmed this sorting." : "The server returned a different sorting than requested."}
            </p>
            <p className="muted">
              Sent to the {isMockMode ? "demo" : "live"} server: <code>{sent.method} {sent.path}</code>{" "}
              {Object.entries(sent.params).map(([k, v]) => <code key={k}>{k}={v}</code>)}
              {" "}· server applied <code>sortedBy={result.sortedBy}</code> <code>order={result.order}</code>
            </p>
          </div>
        </div>
      )}

      {result?.warning && <div className="notice">{result.warning}</div>}
      {result?.needByDays != null && <p className="muted">Deadline: {result.needByDays} days{result.requiredQuantity != null ? ` · Required: ${result.requiredQuantity} units` : ""}. Estimates are not guarantees.</p>}
      {error && <div className="error">{error} <button onClick={reload}>Retry</button></div>}
      {loading && !data && <p className="empty">Checking suppliers...</p>}
      {result && rows.length === 0 && <p className="empty">No active supplier is set up for {productName ?? "this product"} yet.</p>}

      {rows.length > 0 && (
        <div className={loading ? "sr-body busy" : "sr-body"} aria-busy={loading}>
          <div className="sr-chart"><ReliabilityBarChart rows={rows} sortBy={sortBy} /></div>
          <ul className="sr-cards">
            {rows.map((s) => <SupplierCard key={s.supplierId} s={s} needBy={result?.needByDays} />)}
          </ul>
          <p className="legend">
            Reliability score = {Math.round(weights.onTime * 100)}% on-time delivery + {Math.round(weights.fillRate * 100)}% fill rate + {Math.round(weights.completion * 100)}% completion rate.
            Excellent 85+, Good 70+, Fair 55+, Poor below 55. Delivery time is the conservative estimate using the configured lead time and measured average when available. Unknown scores are not ranked as zero.
            {sortBy === "RELIABILITY_AND_TIME" && ` Combined score = ${Math.round(combinedWeights.reliability * 100)}% reliability + ${Math.round(combinedWeights.speed * 100)}% speed (100 / (1 + estimated days)).`}
          </p>
        </div>
      )}
    </section>
  );
}
