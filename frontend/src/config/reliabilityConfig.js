// Single place for supplier reliability rules: weights, rating bands, sort options.
// The backend should use the same numbers (see SUPPLIER_RELIABILITY.md), so the demo and the live API agree.

// Reliability score (0-100) = onTimeWeight x on-time % + fillWeight x fill rate %.
//   on-time % : share of purchase orders delivered on or before the expected date
//   fill rate : received quantity / ordered quantity across those orders
export const WEIGHTS = { onTime: 0.5, fillRate: 0.3, completion: 0.2 };

// Same-day arrival meets the deadline.
export const MIN_BUFFER_DAYS = 0;

// No arbitrary rating threshold; eligibility depends on capacity, history and deadline.

// Highest band first. `min` is the lowest score that earns the rating.
export const RATINGS = {
  EXCELLENT: { label: "Excellent", color: "#2f855a", min: 85 },
  GOOD: { label: "Good", color: "#1d6fd8", min: 70 },
  FAIR: { label: "Fair", color: "#b45309", min: 55 },
  POOR: { label: "Poor", color: "#b91c1c", min: 0 },
};

// Combined ranking: blends the reliability score with a speed score (0-100).
// Speed score = 100 / (1 + estimated days).
export const COMBINED_WEIGHTS = { reliability: 0.5, speed: 0.5 };
export const URGENT_WEIGHTS = { reliability: 0.3, speed: 0.7 };

// The "Rank by" dropdown, in display order. `key` is exactly the value sent to the server as ?sortBy=
export const SORT_OPTIONS = [
  {
    key: "DELIVERY_TIME", label: "Reliability by time", chartTitle: "Delivery time", metric: "leadTimeDays", unit: " d", defaultOrder: "ASC",
    orderLabels: { ASC: "Fastest first", DESC: "Slowest first" },
    describe: (o) => (o === "ASC" ? "delivery time, fastest first" : "delivery time, slowest first"),
  },
  {
    key: "RELIABILITY", label: "Reliability by score", chartTitle: "Reliability score", metric: "reliabilityScore", unit: "/100", defaultOrder: "DESC",
    orderLabels: { DESC: "Highest first", ASC: "Lowest first" },
    describe: (o) => (o === "DESC" ? "reliability score, highest first" : "reliability score, lowest first"),
  },
  {
    key: "RELIABILITY_AND_TIME", label: "Reliability by score and time", chartTitle: "Combined score (reliability + speed)", metric: "combinedScore", unit: "/100", defaultOrder: "DESC",
    orderLabels: { DESC: "Best first", ASC: "Weakest first" },
    describe: (o) => (o === "DESC" ? "reliability score and delivery time combined, best first" : "reliability score and delivery time combined, weakest first"),
  },
];
export const DEFAULT_SORT = "RELIABILITY";
export const sortOption = (key) => SORT_OPTIONS.find((s) => s.key === key) ?? SORT_OPTIONS.find((s) => s.key === DEFAULT_SORT);
export const ORDERS = ["ASC", "DESC"];

export const ratingInfo = (key) => RATINGS[key] ?? { label: key === "NO_DATA" ? "Insufficient data" : (key ?? "Unknown"), color: "#64748b", min: 0 };
