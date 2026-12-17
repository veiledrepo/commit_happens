// Run: npm run contract  -> writes API_CONTRACT.md from src/modules/index.js (single source of truth).
import { writeFileSync } from "node:fs";
import { MODULES } from "../src/modules/index.js";

const jsonType = (f) => (["number", "ref"].includes(f?.type) ? "number" : "string");
let md = `# API contract (generated from src/modules/index.js)

Base URL: \`VITE_API_URL\` (default \`http://localhost:8080/api\`). JSON only.
Every module exposes the same five calls:

| Call | Path | Body | Response |
|---|---|---|---|
| List | GET \`/<path>\` | - | array of rows |
| Create | POST \`/<path>\` | row without id | created row (with id) |
| Update | PUT \`/<path>/{id}\` | partial or full row | updated row |
| Delete | DELETE \`/<path>/{id}\` | - | 204 No Content |

Errors: \`{ "status": 409, "message": "...", "fields": { "name": "must not be blank" } }\` (the frontend shows \`message\` in a toast).

`;
for (const m of MODULES) {
  const all = new Map();
  for (const c of [...m.columns, ...m.fields]) all.set(c.key, { ...all.get(c.key), ...c });
  md += `## ${m.label}  \`${m.path}\`\n\n| Field | Type | Notes |\n|---|---|---|\n| id | number | server-generated |\n`;
  for (const [k, c] of all) {
    const f = m.fields.find((x) => x.key === k);
    const notes = [f?.required && "required", f?.createOnly && "creation only", c.ref && `id of a row in \`${c.ref}\``, f?.options && `one of: ${f.options.join(", ")}`].filter(Boolean).join("; ");
    md += `| ${k} | ${jsonType(f ?? c)} | ${notes} |\n`;
  }
  if (m.flow) md += `\n**Status lifecycle:** ${m.flow.join(" → ")}; also ${Object.keys(m.statusColors).filter((s) => !m.flow.includes(s)).join(", ")}. The backend should reject invalid jumps with 409.\n`;
  md += `\nExample row:\n\`\`\`json\n${JSON.stringify(m.seed[0], null, 2)}\n\`\`\`\n\n`;
}
md += `## Business rules the backend must enforce (the frontend only simulates these)
- Order → **Confirmed**: needs \`available >= quantity\`, else 409; then available −= qty, reserved += qty.
- Order → **Cancelled/Rejected** from Confirmed/Processing/Packed: release the reservation.
- Order → **Dispatched**: reserved −= qty (and create an OUTBOUND shipment).
- Purchase order → **Received** (or partial): add received qty to product \`available\`, reduce \`incoming\`.
- \`available\`, \`reserved\`, \`incoming\` are stored/derived by the server; the client never sets them on orders.

## Existing endpoints (already used by Tracker / Inventory pages)
GET/POST \`/shipments\`, GET \`/shipments/tracking-number/{n}\`, PUT \`/shipments/{id}/status\`, DELETE \`/shipments/{id}\`,
GET \`/inventory\`, POST \`/restock-shipments\`, GET \`/locations\`, GET \`/health\`.
**Note:** \`/products\` is shared. The old catalog code needs \`id, name, sku, unit\`; the Products module needs the fields above. Return one superset row (add \`unit\`).
`;
writeFileSync("API_CONTRACT.md", md);
console.log("API_CONTRACT.md written");
