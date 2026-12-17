import { useState } from "react";
import usePolling from "../hooks/usePolling.js";
import {
  getShipments, createShipment, updateShipmentStatus, cancelShipment, currentTime,
} from "../services/shipmentService.js";
import { getCatalog } from "../services/catalogService.js";
import { USE_MOCK } from "../services/http.js";
import { DEMO_HOURS_PER_TICK } from "../services/mockBackend.js";
import StatsBar from "../components/StatsBar.jsx";
import ShipmentTable from "../components/ShipmentTable.jsx";
import ShipmentMap from "../components/ShipmentMap.jsx";
import ShipmentDetail from "../components/ShipmentDetail.jsx";
import NewShipmentForm from "../components/NewShipmentForm.jsx";

const POLL_MS = 3000;
// GET /api/shipments every 3 seconds. The time is read in the same step, so
// "due in 4 h" is worked out against the moment the data arrived.
const loadShipments = async () => ({ list: await getShipments(), now: currentTime() });
const select = (id) => { window.location.hash = `#/tracker/${id}`; };

export default function Dashboard({ focusId }) {
  const ships = usePolling(loadShipments, POLL_MS);
  const catalog = usePolling(getCatalog, 30000); // cached after the first success
  const [message, setMessage] = useState(null); // { kind: "error" | "success", text }
  const [busy, setBusy] = useState(false);

  const shipments = ships.data?.list ?? [];
  const now = ships.data?.now ?? 0;
  const selected = shipments.find((s) => s.id === focusId);

  // Runs a create/update/cancel call, shows the result, then refreshes the list.
  const act = async (fn, success) => {
    setBusy(true);
    setMessage(null);
    try {
      const result = await fn();
      if (success) setMessage({ kind: "success", text: success(result) });
      ships.reload();
      return result;
    } catch (e) {
      setMessage({ kind: "error", text: e.message });
      return null;
    } finally {
      setBusy(false);
    }
  };

  const handleCreate = async (data) => {
    const created = await act(() => createShipment(data), (s) => `Shipment ${s.trackingNumber} created.`);
    if (created) select(created.id);
  };
  const handleStatus = (id, status) => act(() => updateShipmentStatus(id, status));
  const handleCancel = async (s) => {
    if (!window.confirm(`Cancel shipment ${s.trackingNumber}? This cannot be undone.`)) return;
    const done = await act(() => cancelShipment(s.id).then(() => true), () => `Shipment ${s.trackingNumber} cancelled.`);
    if (done) window.location.hash = "#/tracker";
  };

  // The backend's "Insufficient stock for product 2" becomes a readable message.
  const products = catalog.data?.products ?? [];
  const text = message?.text?.replace(/Insufficient stock for product (\d+)/, (_, id) =>
    `Not enough ${products.find((p) => p.id === Number(id))?.name ?? "stock"} in stock for this shipment`);

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Shipment Tracker</h1>
          <p>Every shipment in and out of our warehouses</p>
        </div>
        <span className="live">
          <i /> Refreshing every {POLL_MS / 1000}s{USE_MOCK && ` · demo time runs ${DEMO_HOURS_PER_TICK / (POLL_MS / 1000)} hour per second`}
        </span>
      </div>

      {ships.error && <div className="error">{ships.error}</div>}
      {catalog.error && !ships.error && <div className="error">{catalog.error}</div>}
      {message && <div className={message.kind === "error" ? "error" : "success"} role="status">{text}</div>}

      <StatsBar shipments={shipments} />

      <div className="tracker-grid">
        <section className="panel side">
          <h2>Shipments</h2>
          {ships.loading ? (
            <p className="empty">Loading shipments...</p>
          ) : (
            <ShipmentTable shipments={shipments} selectedId={focusId} onSelect={select} />
          )}
          <h2>Details</h2>
          <ShipmentDetail shipment={selected} now={now} busy={busy} onStatusChange={handleStatus} onCancel={handleCancel} />
          <h2>New shipment</h2>
          <NewShipmentForm catalog={catalog.data} busy={busy} onCreate={handleCreate} />
        </section>

        <section className="panel mapbox">
          <ShipmentMap catalog={catalog.data} shipments={shipments} selectedId={focusId} onSelect={select} />
        </section>
      </div>
    </div>
  );
}
