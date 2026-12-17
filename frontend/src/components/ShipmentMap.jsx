import { Fragment, useEffect, useMemo } from "react";
import L from "leaflet";
import { MapContainer, TileLayer, Marker, Polyline, CircleMarker, Popup, Tooltip, useMap } from "react-leaflet";
import { TYPE } from "../config/statusConfig.js";
import { mapShipments, showDestination } from "../lib/shipmentMapModel.js";

const FALLBACK_CENTER = [12.9716, 77.5946]; // Bengaluru, until locations load

// divIcon avoids the broken default-marker-image problem with Vite.
const pin = (color, selected, heading) =>
  L.divIcon({
    className: "pin",
    html: `<span class="${selected ? "sel" : ""}" style="background:${color}"><b style="transform:rotate(${heading ?? 0}deg)">${heading == null ? "" : "▲"}</b></span>`,
    iconSize: [22, 22],
    iconAnchor: [11, 11],
  });

const placeIcon = (label, kind) =>
  L.divIcon({
    className: "pin",
    html: `<span class="place ${kind}">${label}</span>`,
    iconSize: [34, 34],
    iconAnchor: [17, 17],
  });

function FlyToSelected({ shipment }) {
  const map = useMap();
  const id = shipment?.id;
  const delivered = shipment?.status === "DELIVERED";
  useEffect(() => {
    if (shipment) map.flyTo([shipment.lat, shipment.lng], Math.max(map.getZoom(), 7));
    // Re-focus on selection and confirmed arrival, not every position update
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, delivered]);
  return null;
}

function PlaceMarker({ place, isHq }) {
  const type = place.type?.toUpperCase();
  const label = isHq ? "HQ" : type === "SUPPLIER" ? "S" : type === "WAREHOUSE" ? "W" : null;
  const where = (
    <>
      <strong>{place.name}</strong>
      <br />
      {isHq ? "Our main warehouse" : type?.toLowerCase().replace("_", " ")}
    </>
  );
  if (!label) {
    return (
      <CircleMarker center={[place.latitude, place.longitude]} radius={5} pathOptions={{ color: "#5b6b7a", fillColor: "#fff", fillOpacity: 1, weight: 2 }}>
        <Tooltip>{where}</Tooltip>
      </CircleMarker>
    );
  }
  return (
    <Marker position={[place.latitude, place.longitude]} icon={placeIcon(label, isHq ? "hq" : type.toLowerCase())} zIndexOffset={isHq ? 1000 : 500}>
      <Popup>{where}</Popup>
    </Marker>
  );
}

export default function ShipmentMap({ catalog, shipments, selectedId, onSelect }) {
  const selected = useMemo(() => shipments.find((s) => s.id === selectedId), [shipments, selectedId]);
  const hq = catalog?.warehouse;
  const center = hq ? [hq.latitude, hq.longitude] : FALLBACK_CENTER;

  return (
    <MapContainer center={center} zoom={6} className="map">
      <TileLayer attribution="&copy; OpenStreetMap contributors" url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
      <FlyToSelected shipment={selected} />

      {(catalog?.locations ?? []).map((l) => <PlaceMarker key={l.id} place={l} isHq={l.id === hq?.id} />)}

      {/* Only the selected shipment's route is drawn, so overlapping routes never
          look like another shipment changed color (Vinayak's map fix). */}
      {mapShipments(shipments, selectedId).map(({ shipment: s, selected: isSel, color, label, route }) => {
        return (
          <Fragment key={s.id}>
            {isSel && s.plan.length > 1 && s.status !== "DELIVERED" && (
              <Polyline positions={s.plan} pathOptions={{ color: "#64748b", weight: 3, opacity: 0.6, dashArray: "2 8" }} />
            )}
            {route.length > 1 && (
              <Polyline
                positions={route}
                pathOptions={{ color, weight: 4, opacity: 0.85, dashArray: s.type === "INBOUND" ? "6 6" : undefined }}
              />
            )}
            <Marker position={[s.lat, s.lng]} icon={pin(color, isSel, s.status === "DELIVERED" ? null : s.heading)} zIndexOffset={isSel ? 1500 : 0} eventHandlers={{ click: () => onSelect(s.id) }}>
              <Popup>
                <strong>{s.trackingNumber}</strong> ({TYPE[s.type] ?? s.type})
                <br />
                {s.quantity} × {s.productName}
                <br />
                {s.origin} to {s.destination}
                <br />
                {label}
              </Popup>
            </Marker>
          </Fragment>
        );
      })}

      {showDestination(selected) && (
        <CircleMarker center={[selected.destLat, selected.destLng]} radius={9} pathOptions={{ color: "#14202b", fillColor: "#fff", fillOpacity: 1, weight: 3 }}>
          <Popup>Destination: {selected.destination}</Popup>
        </CircleMarker>
      )}
    </MapContainer>
  );
}
