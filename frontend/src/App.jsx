import { lazy, Suspense, useState } from "react";
import { HashRouter, Navigate, Route, Routes, useLocation, useParams } from "react-router-dom";
import Sidebar from "./components/Sidebar.jsx";
import TopBar from "./components/TopBar.jsx";
import Footer from "./components/Footer.jsx";
import Home from "./pages/Home.jsx";
import Dashboard from "./pages/Dashboard.jsx";
import ManagerDashboard from "./pages/ManagerDashboard.jsx";
import ResourcePage from "./pages/ResourcePage.jsx";
import { ToastProvider } from "./context/Toast.jsx";
import { InventoryMonitorProvider } from "./context/InventoryMonitor.jsx";
import { activeKey } from "./routes.js";
import { moduleByKey } from "./modules/index.js";

// Loaded only when opened, so the chart library doesn't slow the other pages.
const Inventory = lazy(() => import("./pages/Inventory.jsx"));
const RoutePlanner = lazy(() => import("./pages/RoutePlanner.jsx"));

// Routes keep the old #/ URLs, so existing links and bookmarks still work.
const idParam = (id) => (id ? Number(id) : null);
const TrackerRoute = () => <Dashboard focusId={idParam(useParams().id)} />;
const InventoryRoute = () => (
  <Suspense fallback={<p className="empty">Loading inventory...</p>}><Inventory focusId={idParam(useParams().id)} /></Suspense>
);
const RoutesRoute = () => (
  <Suspense fallback={<p className="empty">Loading route planner...</p>}><RoutePlanner /></Suspense>
);
const ModuleRoute = () => {
  const { key } = useParams();
  return moduleByKey(key) ? <ResourcePage key={key} moduleKey={key} /> : <Navigate to="/dashboard" replace />;
};

const readCollapsed = () => { try { return localStorage.getItem("sidebar-collapsed") === "1"; } catch { return false; } };

function Shell() {
  const { pathname } = useLocation();
  const [collapsed, setCollapsed] = useState(readCollapsed);
  const toggleSidebar = () => setCollapsed((c) => {
    try { localStorage.setItem("sidebar-collapsed", c ? "0" : "1"); } catch { /* ignore */ }
    return !c;
  });
  const page = activeKey(pathname);
  return (
    <div className={collapsed ? "app-shell collapsed" : "app-shell"}>
      <Sidebar page={page} collapsed={collapsed} onToggle={toggleSidebar} />
      <div className="main-col">
        <TopBar page={page} />
        <main className="content">
          <Routes>
            <Route path="/" element={<Navigate to="/dashboard" replace />} />
            <Route path="/dashboard" element={<ManagerDashboard />} />
            <Route path="/home" element={<Home />} />
            <Route path="/tracker/:id?" element={<TrackerRoute />} />
            <Route path="/inventory/:id?" element={<InventoryRoute />} />
            <Route path="/routes" element={<RoutesRoute />} />
            <Route path="/m/:key" element={<ModuleRoute />} />
            <Route path="*" element={<Navigate to="/dashboard" replace />} />
          </Routes>
        </main>
        <Footer />
      </div>
    </div>
  );
}

export default function App() {
  return <HashRouter><ToastProvider><InventoryMonitorProvider><Shell /></InventoryMonitorProvider></ToastProvider></HashRouter>;
}
