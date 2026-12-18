import { lazy, Suspense, useCallback, useState } from "react";
import { Plus } from "lucide-react";
import usePolling from "../hooks/usePolling.js";
import { api } from "../services/registry.js";
import { moduleByKey } from "../modules/index.js";
import { useToast } from "../context/Toast.jsx";
import DataTable from "../components/DataTable.jsx";
import RecordForm from "../components/RecordForm.jsx";

// Optional extra sections a module can show above its table (set `panel` in src/modules/index.js).
// Loaded only when opened, so the chart library stays out of the other module screens.
const PANELS = { "supplier-reliability": lazy(() => import("../components/SupplierReliability.jsx")) };

// Generic screen for any module in src/modules/index.js. No per-module code needed.
export default function ResourcePage({ moduleKey }) {
  const m = moduleByKey(moduleKey);
  const Panel = m.panel ? PANELS[m.panel] : null;
  const toast = useToast();
  const refKeys = [...new Set([...m.columns, ...m.fields].filter((c) => c.ref).map((c) => c.ref))];
  const load = useCallback(async () => {
    const [rows, ...lists] = await Promise.all([api[m.key].list(), ...refKeys.map((k) => api[k].list())]);
    const refs = Object.fromEntries(refKeys.map((k, i) => [k, Object.fromEntries(lists[i].map((r) => [r.id, r.name ?? r.number ?? r.reg]))]));
    return { rows, refs };
  }, [m.key]); // eslint-disable-line react-hooks/exhaustive-deps
  const { data, error, loading, reload } = usePolling(load, 0);
  const [form, setForm] = useState(null); // { row } for add/edit
  const [confirm, setConfirm] = useState(null); // { text, run }
  const [busy, setBusy] = useState(false);

  const run = async (fn, okText) => {
    setBusy(true);
    try { await fn(); toast("success", okText); reload(); return true; }
    catch (e) { toast("error", e.message); return false; }
    finally { setBusy(false); }
  };
  const save = async (values) => {
    const ok = await run(() => (values.id ? api[m.key].update(values.id, values) : api[m.key].create({ ...m.defaults, ...values })), "Saved.");
    if (ok) setForm(null);
  };
  const patch = (r, p, text) => run(() => api[m.key].update(r.id, p), text);

  const actions = (r) => {
    const i = m.flow?.indexOf(r.status) ?? -1;
    const next = m.flow && i >= 0 && i < m.flow.length - 1 ? m.flow[i + 1] : null;
    const open = m.flow && r.status !== m.cancelTo && r.status !== m.flow.at(-1) && r.status !== "Rejected";
    return (
      <>
        {next && <button className="primary sm" onClick={() => patch(r, { status: next }, `Moved to ${next}.`)}>Next: {next}</button>}
        {open && m.flow && m.cancelTo && <button className="sm" onClick={() => setConfirm({ text: `Mark ${r.number ?? "this record"} as ${m.cancelTo}?`, run: () => patch(r, { status: m.cancelTo }, `${m.cancelTo}.`) })}>{m.cancelTo === "Cancelled" ? "Cancel" : m.cancelTo}</button>}
        <button className="sm" onClick={() => setForm({ row: r })}>Edit</button>
        <button className="sm danger" onClick={() => setConfirm({ text: "Delete this record? This cannot be undone.", run: () => run(() => api[m.key].remove(r.id), "Deleted.") })}>Delete</button>
      </>
    );
  };
  const statuses = [...new Set([...(m.flow ?? []), ...Object.keys(m.statusColors)])];

  return (
    <div>
      <div className="page-head">
        <div><h1>{m.label}</h1><p>{m.group}</p></div>
        <button className="primary" onClick={() => setForm({ row: { ...m.defaults } })}><Plus size={16} aria-hidden="true" /> Add</button>
      </div>
      {Panel && <Suspense fallback={<p className="empty">Loading...</p>}><Panel /></Suspense>}
      {error && <div className="error">{error} <button onClick={reload}>Retry</button></div>}
      <section className="panel">
        {loading ? <p className="empty">Loading...</p> : data && (
          <DataTable columns={m.columns} rows={data.rows} refs={data.refs} colors={m.statusColors} rowClass={m.rowClass} actions={actions} statuses={statuses} />
        )}
      </section>
      {form && data && <RecordForm title={form.row.id ? "Edit record" : "Add record"} fields={m.fields} initial={form.row} refs={data.refs} busy={busy} onSave={save} onClose={() => setForm(null)} />}
      {confirm && (
        <div className="modal-back" onMouseDown={() => setConfirm(null)}>
          <div className="modal" role="alertdialog" onMouseDown={(e) => e.stopPropagation()}>
            <h2>Please confirm</h2><p>{confirm.text}</p>
            <div className="actions"><button onClick={() => setConfirm(null)}>No</button><button className="primary" onClick={() => { confirm.run(); setConfirm(null); }}>Yes</button></div>
          </div>
        </div>
      )}
    </div>
  );
}
