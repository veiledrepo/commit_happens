// Single place for status values, labels and colors.
// These keys match the backend enums ShipmentStatus and ShipmentType.
export const STATUS = {
  IN_TRANSIT: { label: "In transit", color: "#1d6fd8" },
  DELAYED: { label: "Delayed", color: "#c2410c" },
  DELIVERED: { label: "Delivered", color: "#2f855a" },
};

export const statusOf = (key) => STATUS[key] ?? { label: key ?? "Unknown", color: "#64748b" };

export const TYPE = {
  INBOUND: "Inbound restock",
  OUTBOUND: "Outbound",
  TRANSFER: "Transfer",
};
