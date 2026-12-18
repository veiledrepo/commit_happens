import { useEffect, useRef, useState } from "react";
import { ChevronDown, CircleCheck, OctagonAlert, TriangleAlert } from "lucide-react";
import { USE_MOCK } from "../services/http.js";
import { KINDS, SEVERITY } from "../lib/alerts.js";

function AlertCard({ alert: a, open, focused, busy, onToggle, onCreate, onFindSuppliers }) {
  const ref = useRef(null);
  useEffect(() => {
    if (focused) ref.current?.scrollIntoView?.({ block: "center", behavior: "smooth" });
  }, [focused]);
  const sev = SEVERITY[a.severity];
  const Icon = a.severity === "critical" ? OctagonAlert : TriangleAlert;
  return (
    <li ref={ref} className={`alert-card${open ? " open" : ""}${focused ? " focused" : ""}`} style={{ "--c": sev.color }}>
      <button className="alert-head" aria-expanded={open} aria-controls={`alert-body-${a.id}`} onClick={onToggle}>
        <Icon size={20} aria-hidden="true" />
        <span className="alert-title">
          <span className="alert-kind"><span className="badge" style={{ "--c": sev.color }}><i /> {sev.label}</span> {KINDS[a.kind]}</span>
          <strong>{a.title}</strong>
          <small className="sub">{a.summary}</small>
        </span>
        <ChevronDown size={18} className="chev" aria-hidden="true" />
      </button>
      {open && (
        <div className="alert-body" id={`alert-body-${a.id}`}>
          <div>
            <h3>What is happening</h3>
            {a.explanation.map((t, n) => <p key={n}>{t}</p>)}
          </div>
          <dl className="alert-facts">
            {a.facts.map((f) => (<div key={f.label}><dt>{f.label}</dt><dd>{f.value}</dd></div>))}
          </dl>
          <div className="alert-action">
            <h3>Recommended action</h3>
            <p>{a.actionText ?? "Keep an eye on the restock and, if it stays late, order from another supplier."}</p>
            <div className="rec-actions">
              {a.rec && (
                <button className="primary" disabled={busy || (!USE_MOCK && a.rec.supplierId == null)} onClick={() => onCreate(a.item, a.rec)}>{busy ? "Creating..." : USE_MOCK ? "Create restock shipment" : "Create draft purchase order"}</button>
              )}
              {a.item && <button onClick={() => onFindSuppliers(a.item)}>Find reliable suppliers</button>}
              {a.shipmentId != null && <a className="button" href={`#/tracker/${a.shipmentId}`}>Track this restock</a>}
            </div>
          </div>
        </div>
      )}
    </li>
  );
}

// Detailed alert list on the Inventory tab. `focusId` comes from the URL (?alert=...), set when the manager
// clicks an alert in the bell, so that alert opens already expanded.
export default function InventoryAlerts({ alerts, counts, focusId, busyId, onCreate, onFindSuppliers }) {
  const [picked, setPicked] = useState({}); // alertId -> true/false once the manager toggles it
  const focusMissing = focusId && !alerts.some((a) => a.id === focusId);
  return (
    <section className="panel" aria-label="Inventory alerts">
      <div className="lm-head">
        <h2>Alerts</h2>
        {counts.critical > 0 && <span className="badge" style={{ "--c": SEVERITY.critical.color }}><i /> {counts.critical} critical</span>}
        {counts.warning > 0 && <span className="badge" style={{ "--c": SEVERITY.warning.color }}><i /> {counts.warning} warning</span>}
      </div>
      {focusMissing && <p className="success" role="status">The alert you opened is resolved, so it is no longer listed.</p>}
      {alerts.length === 0 ? (
        <p className="alert-clear"><CircleCheck size={18} aria-hidden="true" /> No active alerts reported.</p>
      ) : (
        <ul className="alert-list">
          {alerts.map((a) => {
            const open = picked[a.id] ?? a.id === focusId;
            return (
              <AlertCard key={a.id} alert={a} open={open} focused={a.id === focusId} busy={busyId != null}
                onToggle={() => setPicked((p) => ({ ...p, [a.id]: !open }))} onCreate={onCreate} onFindSuppliers={onFindSuppliers} />
            );
          })}
        </ul>
      )}
    </section>
  );
}
