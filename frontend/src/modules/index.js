// THE ONLY FILE YOU EDIT TO ADD/CHANGE A SCREEN.
// Each module = path (backend endpoint) + columns (table) + fields (form) + optional lifecycle.
//   column: { key, label, type: text|number|money|date|status|ref, ref? }
//   field : { key, label, type: text|number|email|date|select|ref, options?, ref?, required? }
//   flow  : ordered statuses; shows a "Next: X" action. cancelTo: status used by the Cancel action.
import * as seed from "../data/seeds.js";
import { ApiError } from "../services/http.js";
import { mockRows } from "../services/resource.js";

const G = "#2f855a", B = "#1d6fd8", O = "#c2410c", R = "#b91c1c", S = "#64748b", A = "#b45309";
const status = (field = "status") => ({ key: field, label: "Status", type: "status" });

// Demo-only: reserving stock when an order is confirmed. With the real API the backend does this.
function orderEffect(prev, next) {
  const products = mockRows("products");
  const p = products?.find((x) => x.id === next.productId);
  if (!p) return;
  if (prev.status !== "Confirmed" && next.status === "Confirmed") {
    if (p.available < next.quantity) throw new ApiError(`Only ${p.available} ${p.name} available; order needs ${next.quantity}`, 409);
    p.available -= next.quantity; p.reserved += next.quantity;
  }
  if (["Cancelled", "Rejected"].includes(next.status) && ["Confirmed", "Processing", "Packed"].includes(prev.status)) {
    p.available += next.quantity; p.reserved -= next.quantity;
  }
  if (prev.status !== "Dispatched" && next.status === "Dispatched") p.reserved = Math.max(0, p.reserved - next.quantity);
}

export const MODULES = [
  {
    key: "orders", group: "Sales", label: "Customer Orders", path: "/orders", seed: seed.orders, mockEffect: orderEffect,
    flow: ["Received", "Verified", "Confirmed", "Processing", "Packed", "Dispatched", "Delivered"], cancelTo: "Cancelled",
    statusColors: { Received: S, Verified: B, Confirmed: B, Processing: B, Packed: B, Dispatched: A, Delivered: G, Cancelled: R, Rejected: R, "On hold": A },
    columns: [{ key: "number", label: "Order" }, { key: "customerId", label: "Customer", type: "ref", ref: "customers" }, { key: "productId", label: "Product", type: "ref", ref: "products" }, { key: "quantity", label: "Qty", type: "number" }, { key: "date", label: "Date", type: "date" }, status()],
    fields: [{ key: "number", label: "Order no.", required: true }, { key: "customerId", label: "Customer", type: "ref", ref: "customers", required: true }, { key: "productId", label: "Product", type: "ref", ref: "products", required: true }, { key: "quantity", label: "Quantity", type: "number", required: true }, { key: "date", label: "Date", type: "date" }, { key: "status", label: "Status", type: "select", options: ["Received", "On hold", "Rejected"] }],
    defaults: { status: "Received" },
  },
  {
    key: "customers", group: "Sales", label: "Customers", path: "/customers", seed: seed.customers,
    statusColors: { Active: G, "On hold": A, Inactive: S },
    columns: [{ key: "name", label: "Company" }, { key: "contact", label: "Contact" }, { key: "phone", label: "Phone" }, { key: "city", label: "City" }, status()],
    fields: [{ key: "name", label: "Company", required: true }, { key: "contact", label: "Contact person" }, { key: "email", label: "Email", type: "email" }, { key: "phone", label: "Phone" }, { key: "city", label: "City" }, { key: "locationId", label: "Delivery location", type: "ref", ref: "customerLocations" }, { key: "status", label: "Status", type: "select", options: ["Active", "On hold", "Inactive"] }],
    defaults: { status: "Active" },
  },
  {
    key: "products", group: "Warehouse", label: "Products & Stock", path: "/products", seed: seed.products,
    statusColors: {},
    columns: [{ key: "sku", label: "SKU" }, { key: "name", label: "Product" }, { key: "category", label: "Category" }, { key: "available", label: "Available", type: "number" }, { key: "reserved", label: "Reserved", type: "number" }, { key: "incoming", label: "Incoming", type: "number" }, { key: "reorderLevel", label: "Reorder at", type: "number" }, { key: "price", label: "Price", type: "money" }, { key: "location", label: "Location" }],
    fields: [{ key: "sku", label: "SKU", required: true }, { key: "name", label: "Name", required: true }, { key: "category", label: "Category" }, { key: "price", label: "Unit price (₹)", type: "number" }, { key: "available", label: "Initial stock", type: "number", createOnly: true }, { key: "reorderLevel", label: "Reorder level", type: "number" }, { key: "location", label: "Warehouse location" }],
    defaults: { available: 0, reserved: 0, incoming: 0, reorderLevel: 0 },
    rowClass: (r) => (r.available === 0 ? "row-bad" : r.available <= r.reorderLevel ? "row-warn" : ""),
  },
  {
    key: "suppliers", group: "Procurement", label: "Suppliers", path: "/suppliers", seed: seed.suppliers,
    panel: "supplier-reliability", // extra section above the table, see ResourcePage PANELS
    statusColors: { Active: G, Inactive: S },
    columns: [{ key: "name", label: "Supplier" }, { key: "contact", label: "Contact" }, { key: "city", label: "City" }, { key: "leadTimeDays", label: "Lead time (d)", type: "number" }, { key: "onTimeRate", label: "On-time %", type: "number" }, status()],
    fields: [{ key: "name", label: "Supplier", required: true }, { key: "contact", label: "Contact" }, { key: "phone", label: "Phone" }, { key: "city", label: "City" }, { key: "locationId", label: "Pickup location", type: "ref", ref: "supplierLocations" }, { key: "leadTimeDays", label: "Lead time (days)", type: "number" }, { key: "status", label: "Status", type: "select", options: ["Active", "Inactive"] }],
    defaults: { status: "Active", onTimeRate: 100 },
  },
  {
    key: "purchase-orders", group: "Procurement", label: "Purchase Orders", path: "/purchase-orders", seed: seed.purchaseOrders,
    flow: ["Draft", "Sent", "Shipped", "Received"], cancelTo: "Cancelled",
    statusColors: { Draft: S, Sent: B, Shipped: A, "Partially received": O, Received: G, Cancelled: R },
    columns: [{ key: "number", label: "PO" }, { key: "supplierId", label: "Supplier", type: "ref", ref: "suppliers" }, { key: "productId", label: "Product", type: "ref", ref: "products" }, { key: "quantity", label: "Ordered", type: "number" }, { key: "received", label: "Received", type: "number" }, { key: "expected", label: "Expected", type: "date" }, status()],
    fields: [{ key: "number", label: "PO no.", required: true }, { key: "supplierId", label: "Supplier", type: "ref", ref: "suppliers", required: true }, { key: "productId", label: "Product", type: "ref", ref: "products", required: true }, { key: "quantity", label: "Quantity", type: "number", required: true }, { key: "expected", label: "Expected delivery", type: "date" }],
    defaults: { status: "Draft", received: 0 },
  },
  {
    key: "drivers", group: "Fleet", label: "Drivers", path: "/drivers", seed: seed.drivers,
    statusColors: { Available: G, "On delivery": B, "Off duty": S },
    columns: [{ key: "name", label: "Driver" }, { key: "phone", label: "Phone" }, { key: "licence", label: "Licence" }, status()],
    fields: [{ key: "name", label: "Name", required: true }, { key: "phone", label: "Phone" }, { key: "licence", label: "Licence no." }, { key: "status", label: "Status", type: "select", options: ["Available", "Off duty"] }],
    defaults: { status: "Available" },
  },
  {
    key: "vehicles", group: "Fleet", label: "Vehicles", path: "/vehicles", seed: seed.vehicles,
    statusColors: { Available: G, "On delivery": B, "Under maintenance": R },
    columns: [{ key: "reg", label: "Registration" }, { key: "type", label: "Type" }, { key: "capacityKg", label: "Capacity (kg)", type: "number" }, { key: "maintenanceDue", label: "Service due", type: "date" }, status()],
    fields: [{ key: "reg", label: "Registration", required: true }, { key: "type", label: "Type", type: "select", options: ["Van", "Mini truck", "Truck"] }, { key: "capacityKg", label: "Capacity (kg)", type: "number" }, { key: "maintenanceDue", label: "Maintenance due", type: "date" }, { key: "status", label: "Status", type: "select", options: ["Available", "Under maintenance"] }],
    defaults: { status: "Available" },
  },
];
export const moduleByKey = (k) => MODULES.find((m) => m.key === k);
