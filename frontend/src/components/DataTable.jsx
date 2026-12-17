import { useMemo, useState } from "react";
const PAGE = 8;
const fmtCell = (c, v, refs) => {
  if (v == null || v === "") return "—";
  if (c.type === "money") return `₹${Number(v).toLocaleString("en-IN")}`;
  if (c.type === "number") return Number(v).toLocaleString("en-IN");
  if (c.type === "ref") return refs[c.ref]?.[v] ?? `#${v}`;
  return v;
};
export default function DataTable({ columns, rows, refs, colors, rowClass, actions, statuses }) {
  const [q, setQ] = useState("");
  const [sort, setSort] = useState(null); // { key, dir }
  const [filter, setFilter] = useState("");
  const [page, setPage] = useState(0);

  const shown = useMemo(() => {
    let r = rows.filter((x) => !filter || x.status === filter);
    if (q) r = r.filter((x) => columns.some((c) => String(fmtCell(c, x[c.key], refs)).toLowerCase().includes(q.toLowerCase())));
    if (sort) r = [...r].sort((a, b) => (a[sort.key] > b[sort.key] ? 1 : -1) * (sort.dir === "asc" ? 1 : -1));
    return r;
  }, [rows, q, sort, filter, columns, refs]);
  const pages = Math.max(1, Math.ceil(shown.length / PAGE));
  const cur = Math.min(page, pages - 1);
  const slice = shown.slice(cur * PAGE, cur * PAGE + PAGE);

  return (
    <div>
      <div className="toolbar">
        <input placeholder="Search..." value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} aria-label="Search" />
        {statuses.length > 0 && (
          <select value={filter} onChange={(e) => { setFilter(e.target.value); setPage(0); }} aria-label="Filter by status">
            <option value="">All statuses</option>
            {statuses.map((s) => <option key={s}>{s}</option>)}
          </select>
        )}
        <span className="muted">{shown.length} record{shown.length === 1 ? "" : "s"}</span>
      </div>
      <div className="table-wrap">
        <table className="dt">
          <thead><tr>
            {columns.map((c) => (
              <th key={c.key} onClick={() => setSort((s) => ({ key: c.key, dir: s?.key === c.key && s.dir === "asc" ? "desc" : "asc" }))}>
                {c.label}{sort?.key === c.key ? (sort.dir === "asc" ? " ▲" : " ▼") : ""}
              </th>
            ))}
            <th />
          </tr></thead>
          <tbody>
            {slice.length === 0 && <tr><td colSpan={columns.length + 1} className="empty">No records match.</td></tr>}
            {slice.map((r) => (
              <tr key={r.id} className={rowClass?.(r) ?? ""}>
                {columns.map((c) => (
                  <td key={c.key} className={c.type === "number" || c.type === "money" ? "num" : ""}>
                    {c.type === "status"
                      ? <span className="badge" style={{ "--c": colors[r[c.key]] ?? "#64748b" }}>{r[c.key]}</span>
                      : fmtCell(c, r[c.key], refs)}
                  </td>
                ))}
                <td className="row-actions">{actions(r)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {pages > 1 && (
        <div className="pager">
          <button disabled={cur === 0} onClick={() => setPage(cur - 1)}>Prev</button>
          <span>Page {cur + 1} of {pages}</span>
          <button disabled={cur >= pages - 1} onClick={() => setPage(cur + 1)}>Next</button>
        </div>
      )}
    </div>
  );
}
