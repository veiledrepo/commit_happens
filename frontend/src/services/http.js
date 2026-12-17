// The single place that talks to the Spring Boot API.
// VITE_USE_MOCK=false in frontend/.env switches from demo data to the real API.
const env = import.meta.env ?? {}; // undefined when tests run in plain Node
export const USE_MOCK = env.VITE_USE_MOCK !== "false";
export const API_URL = (env.VITE_API_URL ?? "http://localhost:8080/api").replace(/\/$/, "");

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

export async function request(path, { method = "GET", body } = {}) {
  let res;
  try {
    res = await fetch(`${API_URL}${path}`, {
      method,
      // Only send Content-Type when there is a body, so simple GETs skip the CORS preflight.
      headers: body ? { "Content-Type": "application/json" } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError("Can't reach the server. Check that the backend is running and VITE_API_URL is correct.", 0);
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    // Backend errors look like { status, message, fields } (ApiExceptionHandler.java).
    const fields = data?.fields ? Object.entries(data.fields).map(([k, v]) => `${k}: ${v}`).join(", ") : "";
    const message = [data?.message ?? `Request failed (${res.status})`, fields].filter(Boolean).join(". ");
    throw new ApiError(message, res.status);
  }
  return data;
}

// GET /api/health runs "SELECT 1", so it checks the backend and the database together.
export async function checkHealth() {
  if (USE_MOCK) return { mode: "demo" };
  try {
    await request("/health");
    return { mode: "live", ok: true };
  } catch {
    return { mode: "live", ok: false };
  }
}
