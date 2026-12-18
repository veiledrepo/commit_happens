// ONE factory for every module's data access. Components never call fetch.
// Mock mode: in-memory rows from the module's seed. API mode: REST calls to `path`.
//   GET /path  GET /path/{id}  POST /path  PUT /path/{id}  DELETE /path/{id}
// To connect a module to the backend: set VITE_USE_MOCK=false and make sure the
// controller matches `path` in src/modules/<module>.js. Nothing else changes.
import { request, USE_MOCK, ApiError } from "./http.js";

const stores = {};
const wait = () => new Promise((r) => setTimeout(r, 120));

export function createResource({ key, path, seed = [], mockEffect }) {
  if (!USE_MOCK) {
    return {
      list: () => request(path),
      create: (body) => request(path, { method: "POST", body }),
      update: (id, body) => request(`${path}/${id}`, { method: "PUT", body }),
      remove: (id) => request(`${path}/${id}`, { method: "DELETE" }),
    };
  }
  const rows = () => (stores[key] ??= seed.map((r) => ({ ...r })));
  const find = (id) => {
    const r = rows().find((x) => x.id === Number(id));
    if (!r) throw new ApiError(`${key} not found: ${id}`, 404);
    return r;
  };
  return {
    async list() { await wait(); return rows().map((r) => ({ ...r })); },
    async create(body) {
      await wait();
      const row = { ...body, id: Math.max(0, ...rows().map((r) => r.id)) + 1 };
      rows().push(row);
      return { ...row };
    },
    async update(id, body) {
      await wait();
      const prev = find(id);
      const next = { ...prev, ...body, id: prev.id };
      mockEffect?.(prev, next, (k) => stores[k] ?? []); // demo-only side effects (backend does this for real)
      Object.assign(prev, next);
      return { ...prev };
    },
    async remove(id) { await wait(); stores[key] = rows().filter((r) => r.id !== Number(id)); return null; },
    peek: () => rows(),
  };
}
// Lets effects read another module's mock rows: stores are created lazily.
export const mockRows = (key) => stores[key];
