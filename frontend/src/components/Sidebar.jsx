import { ChevronsLeft, ChevronsRight } from "lucide-react";
import { NAV, NAV_GROUPS } from "../routes.js";

export default function Sidebar({ page, collapsed, onToggle }) {
  return (
    <aside className="sidebar" aria-label="Main navigation">
      <a className="brand" href="#/dashboard"><span className="logo" aria-hidden="true">DM</span><span className="label">Supply Chain</span></a>
      {NAV_GROUPS.map((g) => (
        <div key={g} className="nav-group">
          <small className="label">{g}</small>
          {NAV.filter((n) => n.group === g).map((n) => {
            const Icon = n.icon;
            return (
              <a key={n.key} href={n.href} title={collapsed ? n.label : undefined} className={n.key === page ? "side-link active" : "side-link"} aria-current={n.key === page ? "page" : undefined}>
                <Icon size={18} aria-hidden="true" /><span className="label">{n.label}</span>
              </a>
            );
          })}
        </div>
      ))}
      <button className="side-link side-toggle" onClick={onToggle} aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"} aria-expanded={!collapsed}>
        {collapsed ? <ChevronsRight size={18} /> : <ChevronsLeft size={18} />}<span className="label">Collapse</span>
      </button>
    </aside>
  );
}
