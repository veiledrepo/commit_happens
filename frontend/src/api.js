// Set VITE_API_URL in a .env file to use the real backend.
// Without it, the app runs on simulated data.
const API_URL = import.meta.env.VITE_API_URL

export const STAGES = ['Ordered', 'Packed', 'In Transit', 'Out for Delivery', 'Delivered']

let mock = [
  ['DM-101', 'Lackawanna County', 'Wilkes-Barre', 2, false],
  ['DM-102', 'Blue Cross', 'Stamford', 0, false],
  ['DM-103', 'Dunmore High School', 'Dunmore', 3, false],
  ['DM-104', 'Vance Refrigeration', 'Honesdale', 1, true],
  ['DM-105', 'Prince Family Paper', 'Carbondale', 2, false],
].map(([id, customer, destination, stage, delayed]) => ({
  id, customer, destination, delayed,
  status: STAGES[stage],
  updatedAt: new Date().toISOString(),
}))

// Move one random unfinished shipment forward, or flag it as delayed.
function simulate() {
  const open = mock.filter((s) => s.status !== 'Delivered')
  if (!open.length) return
  const pick = open[Math.floor(Math.random() * open.length)]
  const delayed = !pick.delayed && Math.random() < 0.2
  const next = delayed ? pick.status : STAGES[STAGES.indexOf(pick.status) + 1]
  mock = mock.map((s) =>
    s.id === pick.id ? { ...s, status: next, delayed, updatedAt: new Date().toISOString() } : s,
  )
}

export async function getShipments() {
  if (!API_URL) {
    simulate()
    return mock
  }
  const res = await fetch(`${API_URL}/api/shipments`)
  if (!res.ok) throw new Error(`Server returned ${res.status}`)
  return res.json()
}