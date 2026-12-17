import { lazy, Suspense, useEffect, useState } from "react";
import Dashboard from "./pages/Dashboard.jsx";

// Loaded only when opened, so the chart library doesn't slow the Tracker page.
const Inventory = lazy(() => import("./pages/Inventory.jsx"));

const PAGES = [
  { key: "tracker", label: "Tracker" },
  { key: "inventory", label: "Inventory" },
];

const fromHash = () => (window.location.hash === "#/inventory" ? "inventory" : "tracker");

export default function App() {
  const [page, setPage] = useState(fromHash);

  useEffect(() => {
    const onHash = () => setPage(fromHash());
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);

  const go = (key) => {
    window.location.hash = `#/${key}`;
    setPage(key);
  };

  return (
    <div className="app">
      <nav className="tabs" aria-label="Pages">
        {PAGES.map((p) => (
          <button
            key={p.key}
            className={p.key === page ? "tab active" : "tab"}
            aria-current={p.key === page ? "page" : undefined}
            onClick={() => go(p.key)}
          >
            {p.label}
          </button>
        ))}
      </nav>
      {page === "tracker" ? (
        <Dashboard />
      ) : (
        <Suspense fallback={<p className="empty">Loading inventory...</p>}>
          <Inventory />
        </Suspense>
      )}
    </div>
  );
}
