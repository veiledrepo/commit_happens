import { checkHealth, API_URL } from "../services/http.js";
import usePolling from "../hooks/usePolling.js";
import ThemeToggle from "./ThemeToggle.jsx";
import AlertBell from "./AlertBell.jsx";
import { navItem } from "../routes.js";

function DataStatus() {
  const { data } = usePolling(checkHealth, 30000);
  if (!data) return null;
  if (data.mode === "demo") return <span className="pill" title="Built-in demo data (VITE_USE_MOCK)">Demo data</span>;
  return data.ok
    ? <span className="pill ok" title={`Connected to ${API_URL}`}>Backend connected</span>
    : <span className="pill bad" title={`No answer from ${API_URL}/health`}>Backend offline</span>;
}

export default function TopBar({ page }) {
  const { group, label } = navItem(page) ?? navItem("dashboard");
  const today = new Date().toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", year: "numeric" });
  return (
    <header className="topbar">
      <nav className="crumbs" aria-label="Breadcrumb"><span>{group}</span><i aria-hidden="true">/</i><strong>{label}</strong></nav>
      <div className="topbar-right">
        <span className="muted">{today}</span>
        <DataStatus />
        <AlertBell />
        <ThemeToggle />
        <span className="user" title="Signed-in role"><span className="avatar" aria-hidden="true">M</span>Operations Manager</span>
      </div>
    </header>
  );
}
