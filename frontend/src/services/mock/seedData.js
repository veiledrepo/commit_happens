// Demo-only seed data for shipments and inventory (src/services/mockBackend.js reads it).
// Same first four locations as the seed migration 005, supplier as in 007.
export const LOCATIONS = [
  { id: 1, name: "Bengaluru Warehouse", type: "WAREHOUSE", address: "Peenya Industrial Area, Bengaluru", latitude: 12.9716, longitude: 77.5946 },
  { id: 2, name: "Mysuru Store", type: "STORE", address: "Mysuru, Karnataka", latitude: 12.2958, longitude: 76.6394 },
  { id: 3, name: "Hubballi Distribution Center", type: "DISTRIBUTION_CENTER", address: "Hubballi, Karnataka", latitude: 15.3647, longitude: 75.124 },
  { id: 4, name: "Chennai Warehouse", type: "WAREHOUSE", address: "Chennai, Tamil Nadu", latitude: 13.0827, longitude: 80.2707 },
  { id: 5, name: "Demo Paper Supplier", type: "SUPPLIER", address: "Pune, Maharashtra", latitude: 18.5204, longitude: 73.8567 },
  { id: 6, name: "Mangaluru Store", type: "STORE", address: "Mangaluru, Karnataka", latitude: 12.9141, longitude: 74.856 },
  { id: 7, name: "Hyderabad Store", type: "STORE", address: "Hyderabad, Telangana", latitude: 17.385, longitude: 78.4867 },
  { id: 8, name: "Kochi Store", type: "STORE", address: "Kochi, Kerala", latitude: 9.9312, longitude: 76.2673 },
];

export const PRODUCTS = [
  { id: 1, name: "A4 Paper Ream", sku: "PAP-A4-001", unit: "reams" },
  { id: 2, name: "Printer Toner", sku: "TON-BLK-002", unit: "boxes" },
  { id: 3, name: "Legal Pads", sku: "LGL-PAD-003", unit: "packs" },
  { id: 4, name: "Cardstock", sku: "CRD-STK-004", unit: "packs" },
  { id: 5, name: "Envelopes", sku: "ENV-STD-005", unit: "boxes" },
  { id: 6, name: "Letter Paper", sku: "LTR-PAP-006", unit: "reams" },
  { id: 7, name: "Glossy Photo Paper", sku: "PHO-GLS-007", unit: "packs" },
  { id: 8, name: "Sticky Notes", sku: "STK-NTS-008", unit: "packs" },
];

// Last 7 days of use, oldest first. predict.js turns this into daily use.
const week = (base) => [0.88, 0.93, 0.9, 1.0, 0.98, 1.05, 1.04].map((f) => Math.round(base * f));
export const STOCK = [
  { productId: 1, onHand: 220, leadTimeDays: 4, history: week(55) },
  { productId: 2, onHand: 30, leadTimeDays: 6, history: week(6) },
  { productId: 3, onHand: 230, leadTimeDays: 6, history: week(30) },
  { productId: 4, onHand: 300, leadTimeDays: 7, history: week(35) },
  { productId: 5, onHand: 1200, leadTimeDays: 5, history: week(60) },
  { productId: 6, onHand: 260, leadTimeDays: 7, history: week(14) },
  { productId: 7, onHand: 400, leadTimeDays: 5, history: week(40) },
  { productId: 8, onHand: 900, leadTimeDays: 3, history: week(25) },
];

// [type, from, to, product, quantity, left how many hours ago, due in how many hours, status]
export const SEED = [
  ["OUTBOUND", 1, 2, 1, 40, 10, 14, "IN_TRANSIT"],
  ["OUTBOUND", 1, 3, 2, 5, 6, 30, "IN_TRANSIT"],
  ["OUTBOUND", 1, 6, 3, 60, 20, 10, "DELAYED"],
  ["TRANSFER", 1, 4, 4, 50, 2, 22, "IN_TRANSIT"],
  ["INBOUND", 5, 1, 1, 500, 24, 120, "IN_TRANSIT"],
  ["INBOUND", 5, 1, 7, 300, 48, 72, "IN_TRANSIT"],
];

