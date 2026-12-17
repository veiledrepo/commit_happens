import { USE_MOCK } from "../services/http.js";
import { DEMO_HOURS_PER_TICK } from "../services/mockBackend.js";
import useShipmentTracker, { POLL_MS } from "../hooks/useShipmentTracker.js";
import StatsBar from "../components/StatsBar.jsx";
import ShipmentTable from "../components/ShipmentTable.jsx";
import ShipmentMap from "../components/ShipmentMap.jsx";
import ShipmentDetail from "../components/ShipmentDetail.jsx";
import NewShipmentForm from "../components/NewShipmentForm.jsx";

const select = (id) => { window.location.hash = `#/tracker/${id}`; };

export default function Dashboard({ focusId }) {
  const t = useShipmentTracker();
  const selected = t.shipments.find((s) => s.id === focusId);

  const handleCreate = async (data) => {
    const created = await t.create(data);
    if (created) select(created.id);
  };
  const handleCancel = async (s) => {
    if (!window.confirm(`Cancel shipment ${s.trackingNumber}? This cannot be undone.`)) return;
    if (await t.cancel(s)) window.location.hash = "#/tracker";
  };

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

      {t.errors[0] && <div className="error">{t.errors[0]}</div>}
      {t.message && <div className={t.message.kind === "error" ? "error" : "success"} role="status">{t.message.text}</div>}

      <StatsBar shipments={t.shipments} />

      <div className="tracker-grid">
        <section className="panel side">
          <h2>Shipments</h2>
          {t.loading ? <p className="empty">Loading shipments...</p> : <ShipmentTable shipments={t.shipments} selectedId={focusId} onSelect={select} />}
          <h2>Details</h2>
          <ShipmentDetail shipment={selected} now={t.now} busy={t.busy} onStatusChange={t.setStatus} onCancel={handleCancel} />
          <h2>New shipment</h2>
          <NewShipmentForm catalog={t.catalog} busy={t.busy} onCreate={handleCreate} />
        </section>
        <section className="panel mapbox">
          <ShipmentMap catalog={t.catalog} shipments={t.shipments} selectedId={focusId} onSelect={select} />
        </section>
      </div>
    </div>
  );
}
