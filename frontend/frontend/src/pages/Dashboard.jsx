import { useCallback, useEffect, useState } from "react";
import {
  getShipments,
  createShipment,
  updateShipmentStatus,
  setHeadquarters,
  isMockMode,
} from "../services/shipmentService.js";
import StatsBar from "../components/StatsBar.jsx";
import ShipmentTable from "../components/ShipmentTable.jsx";
import ShipmentMap from "../components/ShipmentMap.jsx";
import ShipmentDetail from "../components/ShipmentDetail.jsx";
import NewShipmentForm from "../components/NewShipmentForm.jsx";
import useHeadquarters from "../hooks/useHeadquarters.js";

const POLL_MS = 3000;

export default function Dashboard() {
  const [shipments, setShipments] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const hq = useHeadquarters();

  const load = useCallback(async () => {
    try {
      setShipments(await getShipments());
      setError(null);
    } catch (e) {
      setError("Can't reach the server. Check that the backend is running and VITE_API_URL is correct.");
    } finally {
      setLoading(false);
    }
  }, []);

  // Live updates without refreshing: poll every few seconds.
  useEffect(() => {
    if (!hq) return;
    setHeadquarters(hq);
    load();
    const timer = setInterval(load, POLL_MS);
    return () => clearInterval(timer);
  }, [hq, load]);

  const handleCreate = async (data) => {
    try {
      const created = await createShipment(data);
      await load();
      if (created?.id != null) setSelectedId(created.id);
    } catch {
      setError("Couldn't create the shipment. Try again.");
    }
  };

  const handleStatus = async (id, status) => {
    try {
      await updateShipmentStatus(id, status);
      await load();
    } catch {
      setError("Couldn't update the status. Try again.");
    }
  };

  const selected = shipments.find((s) => s.id === selectedId);

  if (!hq) {
    return (
      <div>
        <p className="empty">Finding your location. Allow location access when your browser asks.</p>
      </div>
    );
  }

  return (
    <div>
      <header>
        <div>
          <h1>Dunder Mifflin Shipment Tracker</h1>
          <p>Shipments leaving your HQ, tracked live</p>
        </div>
        <span className="live">
          <i /> {isMockMode ? "Demo data" : "Live"}, refreshing every {POLL_MS / 1000}s
        </span>
      </header>

      {hq.source === "default" && (
        <div className="notice">
          Location access was blocked, so HQ is set to a default point in Bengaluru. Allow location for this site and reload to use where you are now.
        </div>
      )}
      {error && <div className="error">{error}</div>}

      <StatsBar shipments={shipments} />

      <main>
        <section className="panel side">
          <h2>Shipments</h2>
          {loading ? (
            <p className="empty">Loading shipments...</p>
          ) : (
            <ShipmentTable
              shipments={shipments}
              selectedId={selectedId}
              onSelect={setSelectedId}
            />
          )}
          <h2>Details</h2>
          <ShipmentDetail shipment={selected} onStatusChange={handleStatus} />
          <h2>New shipment</h2>
          <NewShipmentForm onCreate={handleCreate} />
        </section>

        <section className="panel mapbox">
          <ShipmentMap
            hq={hq}
            shipments={shipments}
            selectedId={selectedId}
            onSelect={setSelectedId}
          />
        </section>
      </main>
    </div>
  );
}
