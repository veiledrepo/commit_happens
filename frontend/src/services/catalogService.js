// Locations and products change rarely, so they are fetched once and cached.
// GET /api/locations and GET /api/products
import { request, USE_MOCK } from "./http.js";
import * as mock from "./mockBackend.js";

const firstOfType = (locations, type) =>
  [...locations].sort((a, b) => a.id - b.id).find((l) => l.type?.toUpperCase() === type);

let cache = null;

export function getCatalog() {
  if (!cache) {
    cache = Promise.all([
      USE_MOCK ? mock.listLocations() : request("/locations"),
      USE_MOCK ? mock.listProducts() : request("/products"),
    ])
      .then(([locations, products]) => ({
        locations,
        products,
        warehouse: firstOfType(locations, "WAREHOUSE"), // our HQ on the map, and where restocks arrive
        supplier: firstOfType(locations, "SUPPLIER"), // where restocks come from
      }))
      .catch((e) => {
        cache = null; // try again next time
        throw e;
      });
  }
  return cache;
}
