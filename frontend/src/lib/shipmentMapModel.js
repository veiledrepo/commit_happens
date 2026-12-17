import { statusOf } from "../config/statusConfig.js";

// Each marker derives its color only from its own shipment status.
// Showing just the selected route prevents overlapping histories from
// looking like other shipments have changed color.
export function mapShipments(shipments, selectedId) {
  return shipments.map((shipment) => {
    const selected = shipment.id === selectedId;
    return {
      shipment,
      selected,
      ...statusOf(shipment.status),
      route: selected ? shipment.path : [],
    };
  });
}

export function showDestination(shipment) {
  if (!shipment || !Number.isFinite(shipment.destLat) || !Number.isFinite(shipment.destLng)) return false;
  return shipment.status !== "DELIVERED" ||
    shipment.lat !== shipment.destLat || shipment.lng !== shipment.destLng;
}
