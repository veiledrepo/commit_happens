import { lazy, Suspense, useEffect, useState } from "react";
import Header from "./components/Header.jsx";
import Footer from "./components/Footer.jsx";
import Home from "./pages/Home.jsx";
import Dashboard from "./pages/Dashboard.jsx";

// Loaded only when opened, so the chart library doesn't slow the other pages.
const Inventory = lazy(() => import("./pages/Inventory.jsx"));

// Pages live in the URL hash: #/  #/tracker/5  #/inventory/2
// so the browser Back button works and any view can be linked to.
const PAGES = ["home", "tracker", "inventory"];
function readRoute() {
  const [, page = "", id] = window.location.hash.replace(/^#/, "").split("/");
  return { page: PAGES.includes(page) ? page : "home", id: id ? Number(id) : null };
}

export default function App() {
  const [route, setRoute] = useState(readRoute);

  useEffect(() => {
    const onHash = () => {
      setRoute(readRoute());
      window.scrollTo(0, 0);
    };
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);

  return (
    <div className="site">
      <Header page={route.page} />
      <main className="content">
        {route.page === "home" && <Home />}
        {route.page === "tracker" && <Dashboard focusId={route.id} />}
        {route.page === "inventory" && (
          <Suspense fallback={<p className="empty">Loading inventory...</p>}>
            <Inventory focusId={route.id} />
          </Suspense>
        )}
      </main>
      <Footer />
    </div>
  );
}
