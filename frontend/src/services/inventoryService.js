// All inventory data goes through this file.
import { request, USE_MOCK } from "./http.js";
import * as mock from "./mockBackend.js";
import { getCatalog } from "./catalogService.js";
import { toShipment } from "./shipmentService.js";

// Backend JSON (ApiDtos.InventoryResponse) -> the raw numbers the forecast uses.
export const toInventoryItem = (api) => ({
  id: api.id,
  sku: api.sku,
  name: api.name,
  unit: api.unit ?? "units",
  onHand: api.onHand ?? 0,
  dailyUse: api.dailyUse ?? 0,
  leadTimeDays: api.leadTimeDays ?? 0,
  // Stock already on the way: comes from INBOUND shipments that are not delivered yet.
  inbound: (api.inbound ?? []).map((i) => ({ shipmentId: i.shipmentId, quantity: i.quantity, etaDays: i.etaDays, expectedDeliveryAt: i.expectedDeliveryAt })),
});

// GET /api/inventory
export const getInventory = async () =>
  (await (USE_MOCK ? mock.listInventory() : request("/inventory"))).map(toInventoryItem);

// POST /api/restock-shipments. Creates an INBOUND shipment from our supplier to our
// warehouse, which then shows up on the Tracker. Stock goes up only when it is delivered.
export async function createRestockShipment({ productId, quantity, expedite }) {
  const { supplier, warehouse } = await getCatalog();
  if (!supplier) throw new Error("No SUPPLIER location exists yet. Add one, or run database migration 007.");
  if (!warehouse) throw new Error("No WAREHOUSE location exists yet.");
  const body = { productId, quantity, expedite, sourceId: supplier.id, destinationId: warehouse.id };
  return toShipment(await (USE_MOCK ? mock.restock(body) : request("/restock-shipments", { method: "POST", body })));
}

export const isMockMode = USE_MOCK;
export const { RUSH_MULTIPLIER, isRushActive, simulateRush, resetDemo } = mock;
