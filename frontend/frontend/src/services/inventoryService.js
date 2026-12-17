import { forecastDailyUse } from "../predict.js";
// ALL inventory data access lives in this file. Components never call fetch directly.
// Same pattern as shipmentService.js: VITE_USE_MOCK=true runs on fake data.
//
// The real-API endpoints below are NOT confirmed with the backend team yet.
// Edit `api` and `toInventoryItem()` once they are.

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== "false";
const BASE_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8080/api";

/* ------------------------------------------------------------------ */
/* Adapter: backend JSON  ->  the raw shape the UI uses               */
/* Only raw numbers are needed. Risk and cover are worked out in the   */
/* frontend (src/lib/inventoryMath.js).                                */
/* ------------------------------------------------------------------ */
export const toInventoryItem = (api) => ({
  id: api.id,
  sku: api.sku,
  name: api.name ?? api.productName ?? api.product_name,
  unit: api.unit ?? "units",
  onHand: api.onHand ?? api.quantityOnHand ?? api.on_hand,
  dailyUse: api.dailyUse ?? api.avgDailyUsage ?? api.daily_use,
  leadTimeDays: api.leadTimeDays ?? api.lead_time_days,
  // inbound shipments already on the way: [{ quantity, etaDays }]
  inbound: (api.inbound ?? []).map((i) => ({
    quantity: i.quantity,
    etaDays: i.etaDays ?? i.eta_days,
  })),
});

/* ------------------------------------------------------------------ */
/* Real API (expected endpoints, to be confirmed)                      */
/* ------------------------------------------------------------------ */
async function request(path, options) {
  const res = await fetch(`${BASE_URL}${path}`, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  if (!res.ok) throw new Error(`Request failed (${res.status})`);
  return res.status === 204 ? null : res.json();
}

const api = {
  list: async () => (await request("/inventory")).map(toInventoryItem),
  restock: async ({ productId, quantity, expedite }) =>
    request("/restock-shipments", {
      method: "POST",
      body: JSON.stringify({ productId, quantity, expedite }),
    }),
};

/* ------------------------------------------------------------------ */
/* Mock API: demo inventory with a "rush" demand spike and reset       */
/* ------------------------------------------------------------------ */
const INITIAL = [
  { id: 1, sku: "SUP-001", name: "A4 copy paper", unit: "reams", onHand: 220, history: [48, 51, 50, 55, 54, 58, 57], leadTimeDays: 4, inbound: [{ quantity: 500, etaDays: 6 }] },
  { id: 2, sku: "SUP-002", name: "Legal pads", unit: "packs", onHand: 90, history: [40, 42, 40, 45, 44, 47, 47], leadTimeDays: 3, inbound: [] },
  { id: 3, sku: "SUP-003", name: "Cardstock", unit: "packs", onHand: 230, history: [26, 28, 27, 30, 29, 32, 31], leadTimeDays: 6, inbound: [] },
  { id: 4, sku: "SUP-004", name: "Envelopes", unit: "boxes", onHand: 300, history: [31, 33, 32, 35, 34, 37, 36], leadTimeDays: 7, inbound: [] },
  { id: 5, sku: "SUP-005", name: "Letter paper", unit: "reams", onHand: 1200, history: [53, 56, 54, 60, 59, 63, 62], leadTimeDays: 5, inbound: [] },
  { id: 6, sku: "SUP-006", name: "Glossy photo paper", unit: "packs", onHand: 260, history: [12, 13, 13, 14, 14, 15, 15], leadTimeDays: 7, inbound: [] },
  { id: 7, sku: "SUP-007", name: "Printer paper rolls", unit: "rolls", onHand: 400, history: [35, 37, 36, 40, 39, 42, 42], leadTimeDays: 5, inbound: [{ quantity: 300, etaDays: 3 }] },
  { id: 8, sku: "SUP-008", name: "Sticky notes", unit: "packs", onHand: 900, history: [22, 23, 22, 25, 24, 26, 26], leadTimeDays: 3, inbound: [] },
];

const RUSH_FACTOR = 2;
const clone = (x) => JSON.parse(JSON.stringify(x));
let mockItems = clone(INITIAL);
let rush = false;

const view = () =>
  mockItems.map((i) => {
    const forecast = Math.round(forecastDailyUse(i.history));
    return { ...clone(i), dailyUse: rush ? forecast * RUSH_FACTOR : forecast };
  });

const mockApi = {
  list: async () => view(),
  restock: async ({ productId, quantity, expedite }) => {
    mockItems = mockItems.map((i) => {
      if (i.id !== productId) return i;
      const etaDays = expedite ? Math.max(1, Math.ceil(i.leadTimeDays / 2)) : i.leadTimeDays;
      return { ...i, inbound: [...i.inbound, { quantity, etaDays }] };
    });
    return null;
  },
};

/* ------------------------------------------------------------------ */
/* What the UI imports                                                 */
/* ------------------------------------------------------------------ */
const impl = USE_MOCK ? mockApi : api;
export const getInventory = () => impl.list();
export const createRestockShipment = (data) => impl.restock(data);
export const isMockMode = USE_MOCK;

// Demo controls. Only meaningful on mock data; the page hides them otherwise.
export const RUSH_MULTIPLIER = RUSH_FACTOR;
export const isRushActive = () => rush;
export const simulateRush = async () => { rush = true; };
export const resetInventory = async () => {
  mockItems = clone(INITIAL);
  rush = false;
};
