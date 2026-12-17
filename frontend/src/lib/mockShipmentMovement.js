export function applyMockStatus(shipment, status, now = new Date().toISOString()) {
  if (shipment.status === "DELIVERED" || shipment.status === status) return shipment;
  if (status !== "DELIVERED") return { ...shipment, status, updatedAt: now };

  const point = [shipment.destLat, shipment.destLng];
  const last = shipment.path.at(-1);
  const path = last?.[0] === point[0] && last?.[1] === point[1]
    ? shipment.path : [...shipment.path, point];
  return { ...shipment, status, lat: point[0], lng: point[1], path, updatedAt: now };
}

export function advanceMockShipment(shipment, now = new Date().toISOString()) {
  if (shipment.status === "DELIVERED") return shipment;
  const step = shipment.status === "DELAYED" ? 0.03 : 0.12;
  const dLat = shipment.destLat - shipment.lat;
  const dLng = shipment.destLng - shipment.lng;
  const dist = Math.hypot(dLat, dLng);
  if (dist <= step) return applyMockStatus(shipment, "DELIVERED", now);
  const lat = shipment.lat + (dLat / dist) * step;
  const lng = shipment.lng + (dLng / dist) * step;
  return { ...shipment, lat, lng, updatedAt: now, path: [...shipment.path, [lat, lng]] };
}
