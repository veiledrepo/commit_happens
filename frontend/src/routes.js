// ONE place for navigation. Sidebar, top bar and App routes all read this.
// Module screens (src/modules/index.js) are added automatically.
import { Boxes, Car, ClipboardList, Factory, FileText, LayoutDashboard, MapPin, Package, Route, Truck, UserRound, Users } from "lucide-react";
import { MODULES } from "./modules/index.js";

const MODULE_ICONS = {
  orders: ClipboardList, customers: Users, products: Package, suppliers: Factory,
  "purchase-orders": FileText, drivers: UserRound, vehicles: Car,
};

export const NAV = [
  { key: "dashboard", label: "Manager Dashboard", group: "Overview", href: "#/dashboard", icon: LayoutDashboard },
  { key: "inventory", label: "Inventory", group: "Operations", href: "#/inventory", icon: Boxes },
  { key: "tracker", label: "Shipments", group: "Operations", href: "#/tracker", icon: Truck },
  { key: "routes", label: "Delivery routes", group: "Operations", href: "#/routes", icon: Route },
  { key: "home", label: "Track a shipment", group: "Operations", href: "#/home", icon: MapPin },
  ...MODULES.map((m) => ({ key: `m/${m.key}`, label: m.label, group: m.group, href: `#/m/${m.key}`, icon: MODULE_ICONS[m.key] ?? FileText })),
];

export const NAV_GROUPS = [...new Set(NAV.map((n) => n.group))];

// "/tracker/5" -> "tracker", "/m/orders" -> "m/orders"
export function activeKey(pathname) {
  const [first = "dashboard", second] = pathname.split("/").filter(Boolean);
  return first === "m" ? `m/${second}` : first;
}
export const navItem = (key) => NAV.find((n) => n.key === key);
