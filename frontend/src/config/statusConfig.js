// Single place for status values, labels and colors.
// Agree these exact keys with the backend (IN_TRANSIT, DELAYED, DELIVERED).
export const STATUS = {
  IN_TRANSIT: { label: "In transit", color: "#1d6fd8" },
  DELAYED: { label: "Delayed", color: "#c2410c" },
  DELIVERED: { label: "Delivered", color: "#2f855a" },
};

export const statusOf = (key) =>
  STATUS[key] ?? { label: key ?? "Unknown", color: "#64748b" };
