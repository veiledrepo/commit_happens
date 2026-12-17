import { checkHealth, API_URL } from "../services/http.js";
import usePolling from "../hooks/usePolling.js";

const NAV = [
  { key: "home", label: "Home", href: "#/" },
  { key: "tracker", label: "Tracker", href: "#/tracker" },
  { key: "inventory", label: "Inventory", href: "#/inventory" },
];

// Shows where the data comes from. With the real API it calls GET /api/health
// every 30 seconds, which also checks the database connection.
function DataStatus() {
  const { data } = usePolling(checkHealth, 30000);
  if (!data) return null;
  if (data.mode === "demo") {
    return <span className="pill" title="VITE_USE_MOCK is not false, so built-in demo data is used">Demo data</span>;
  }
  return data.ok ? (
    <span className="pill ok" title={`Connected to ${API_URL}`}>Live: backend connected</span>
  ) : (
    <span className="pill bad" title={`No answer from ${API_URL}/health`}>Backend offline</span>
  );
}

export default function Header({ page }) {
  return (
    <header className="site-header">
      <div className="bar">
        <a className="brand" href="#/">
          <span className="logo" aria-hidden="true">DM</span>
          <span>Dunder Mifflin Supply Chain</span>
        </a>
        <nav aria-label="Pages">
          {NAV.map((n) => (
            <a key={n.key} href={n.href} className={n.key === page ? "nav active" : "nav"} aria-current={n.key === page ? "page" : undefined}>
              {n.label}
            </a>
          ))}
        </nav>
        <DataStatus />
      </div>
    </header>
  );
}
