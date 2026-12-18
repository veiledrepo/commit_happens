import { useEffect, useRef, useState } from "react";
import { Bell, OctagonAlert, TriangleAlert } from "lucide-react";
import { useMonitor } from "../context/InventoryMonitor.jsx";
import { alertHref, SEVERITY } from "../lib/alerts.js";

const MAX_SHOWN = 6;

// Top-bar bell: the manager sees live inventory alerts on every page. Clicking an alert opens the Inventory
// tab with that product selected and the alert expanded (see components/InventoryAlerts.jsx).
export default function AlertBell() {
  const { alerts, counts, loading, error, status } = useMonitor();
  const [open, setOpen] = useState(false);
  const box = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const onDown = (e) => { if (box.current && !box.current.contains(e.target)) setOpen(false); };
    const onKey = (e) => { if (e.key === "Escape") setOpen(false); };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => { document.removeEventListener("mousedown", onDown); document.removeEventListener("keydown", onKey); };
  }, [open]);

  const label = loading ? "Inventory alerts, loading" : `Inventory alerts, ${counts.total} active${counts.critical ? `, ${counts.critical} critical` : ""}`;
  return (
    <div className="bell" ref={box}>
      <button className={`icon-btn bell-btn${counts.critical ? " has-critical" : ""}`} aria-label={label} aria-haspopup="dialog" aria-expanded={open} onClick={() => setOpen((o) => !o)}>
        <Bell size={18} aria-hidden="true" />
        {counts.total > 0 && <span className={`bell-count${counts.critical ? " critical" : ""}`}>{counts.total}</span>}
      </button>
      {open && (
        <div className="bell-panel" role="dialog" aria-label="Inventory alerts">
          <div className="bell-head">
            <strong>Inventory alerts</strong>
            <span className="muted">{error || (status && (!status.enabled || status.lastRun?.status !== "SUCCESS")) ? "Monitoring unavailable / stale" : counts.total === 0 ? "No active alerts" : `${counts.critical} critical, ${counts.warning} warning`}</span>
          </div>
          {alerts.length === 0 ? (
            <p className="empty">{error ? "Could not refresh alerts." : "No active alerts reported."}</p>
          ) : (
            <ul className="bell-list">
              {alerts.slice(0, MAX_SHOWN).map((a) => {
                const Icon = a.severity === "critical" ? OctagonAlert : TriangleAlert;
                return (
                  <li key={a.id}>
                    <a href={alertHref(a)} onClick={() => setOpen(false)} style={{ "--c": SEVERITY[a.severity].color }}>
                      <Icon size={18} aria-hidden="true" />
                      <span><strong>{a.title}</strong><small className="sub">{a.summary}</small></span>
                    </a>
                  </li>
                );
              })}
            </ul>
          )}
          <a className="bell-foot" href="#/inventory" onClick={() => setOpen(false)}>
            {alerts.length > MAX_SHOWN ? `See all ${alerts.length} alerts in Inventory` : "Open live inventory monitor"}
          </a>
        </div>
      )}
    </div>
  );
}
