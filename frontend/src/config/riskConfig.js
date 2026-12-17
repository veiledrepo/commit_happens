// Single place for inventory risk levels: label, color, sort order.
// Each badge also shows the label text, so color is never the only signal.
export const RISK = {
  CRITICAL: { label: "Critical", color: "#b91c1c", order: 0 },
  HIGH: { label: "High risk", color: "#b45309", order: 1 },
  OK: { label: "OK", color: "#2f855a", order: 2 },
};

export const riskOf = (key) => RISK[key] ?? { label: key ?? "Unknown", color: "#64748b", order: 9 };
