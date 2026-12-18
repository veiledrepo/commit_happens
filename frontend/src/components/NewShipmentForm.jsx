import { useState } from "react";
import { Route } from "lucide-react";

const SENDERS = ["WAREHOUSE", "DISTRIBUTION_CENTER"];
const ETA_DAYS = [1, 2, 3, 4, 5, 6, 7];

// Sends stock out of a warehouse: POST /api/shipments with real location and product IDs.
export default function NewShipmentForm({ catalog, busy, onCreate }) {
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [productId, setProductId] = useState("");
  const [quantity, setQuantity] = useState("10");
  const [etaDays, setEtaDays] = useState("2");

  if (!catalog) return <p className="empty">Loading locations and products...</p>;

  const senders = catalog.locations.filter((l) => SENDERS.includes(l.type?.toUpperCase()));
  const source = from || String(catalog.warehouse?.id ?? senders[0]?.id ?? "");
  const receivers = catalog.locations.filter((l) => l.type?.toUpperCase() !== "SUPPLIER" && String(l.id) !== source);
  const destination = receivers.some((l) => String(l.id) === to) ? to : String(receivers[0]?.id ?? "");
  const product = productId || String(catalog.products[0]?.id ?? "");
  const qty = Number(quantity);
  const valid = source && destination && product && Number.isInteger(qty) && qty > 0;

  const submit = (e) => {
    e.preventDefault();
    if (!valid) return;
    onCreate({ sourceId: Number(source), destinationId: Number(destination), productId: Number(product), quantity: qty, etaDays: Number(etaDays) });
  };

  // Hands the chosen From and To to the Delivery routes page (#/routes), which finds the best road between them.
  const planRoute = () => { window.location.hash = `#/routes?${new URLSearchParams({ from: source, to: destination })}`; };

  return (
    <form className="new-form" onSubmit={submit}>
      <label>
        From
        <select value={source} onChange={(e) => setFrom(e.target.value)}>
          {senders.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
        </select>
      </label>
      <label>
        To
        <select value={destination} onChange={(e) => setTo(e.target.value)}>
          {receivers.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
        </select>
      </label>
      <div className="row2">
        <label>
          Product
          <select value={product} onChange={(e) => setProductId(e.target.value)}>
            {catalog.products.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
        </label>
        <label>
          Quantity
          <input type="number" min="1" step="1" value={quantity} onChange={(e) => setQuantity(e.target.value)} />
        </label>
      </div>
      <label>
        Expected delivery
        <select value={etaDays} onChange={(e) => setEtaDays(e.target.value)}>
          {ETA_DAYS.map((d) => <option key={d} value={d}>In {d} day{d > 1 ? "s" : ""}</option>)}
        </select>
      </label>
      {!valid && quantity !== "" && <small>Quantity must be a whole number above 0.</small>}
      <button type="submit" className="primary" disabled={busy || !valid}>
        {busy ? "Sending..." : "Send shipment"}
      </button>
      <button type="button" disabled={!source || !destination} onClick={planRoute}
        title="Open the route planner with this From and To already filled in">
        <Route size={16} aria-hidden="true" /> Plan delivery route
      </button>
    </form>
  );
}
