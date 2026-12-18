// One data client per module, built from src/modules/index.js. Use: api.orders.list()
import { MODULES } from "../modules/index.js";
import { createResource } from "./resource.js";
import { getCatalog } from "./catalogService.js";
export const api = Object.fromEntries(MODULES.map((m) => [m.key, createResource(m)]));

// Read-only location selectors, shared with the shipment catalog.
api.customerLocations = { list: async () => (await getCatalog()).locations.filter(l => ["CUSTOMER", "STORE"].includes(l.type?.toUpperCase())) };
api.supplierLocations = { list: async () => (await getCatalog()).locations.filter(l => l.type?.toUpperCase() === "SUPPLIER") };
