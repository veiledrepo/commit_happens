import { useState } from "react";
// Modal add/edit form generated from a module's `fields`. `refs` = { moduleKey: { id: label } }.
export default function RecordForm({ title, fields, initial, refs, busy, onSave, onClose }) {
  const [v, setV] = useState(initial);
  const [err, setErr] = useState("");
  const set = (k, val) => setV((x) => ({ ...x, [k]: val }));
  const submit = (e) => {
    e.preventDefault();
    const activeFields = fields.filter(f => !initial.id || !f.createOnly);
    const missing = activeFields.find((f) => f.required && (v[f.key] == null || v[f.key] === ""));
    if (missing) return setErr(`${missing.label} is required`);
    const out = initial.id ? { id: initial.id } : {};
    for (const f of activeFields) {
      const value = v[f.key];
      if (value == null || (value === "" && ["number", "ref", "date"].includes(f.type))) continue;
      out[f.key] = ["number", "ref"].includes(f.type) ? Number(value) : value;
    }
    onSave(out);
  };
  return (
    <div className="modal-back" onMouseDown={onClose}>
      <form className="modal" onSubmit={submit} onMouseDown={(e) => e.stopPropagation()} role="dialog" aria-label={title}>
        <h2>{title}</h2>
        {err && <div className="error">{err}</div>}
        {fields.filter(f => !initial.id || !f.createOnly).map((f) => (
          <label key={f.key}>{f.label}{f.required && " *"}
            {f.type === "select" ? (
              <select value={v[f.key] ?? ""} onChange={(e) => set(f.key, e.target.value)}>{v[f.key] && !f.options.includes(v[f.key]) && <option>{v[f.key]}</option>}{f.options.map((o) => <option key={o}>{o}</option>)}</select>
            ) : f.type === "ref" ? (
              <select value={v[f.key] ?? ""} onChange={(e) => set(f.key, e.target.value)}>
                <option value="">Select...</option>
                {Object.entries(refs[f.ref] ?? {}).map(([id, name]) => <option key={id} value={id}>{name}</option>)}
              </select>
            ) : (
              <input type={f.type ?? "text"} value={v[f.key] ?? ""} onChange={(e) => set(f.key, e.target.value)} />
            )}
          </label>
        ))}
        <div className="actions"><button type="button" onClick={onClose}>Cancel</button><button className="primary" disabled={busy}>{busy ? "Saving..." : "Save"}</button></div>
      </form>
    </div>
  );
}
