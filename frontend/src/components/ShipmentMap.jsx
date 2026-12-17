import { useEffect, useMemo } from "react";
import L from "leaflet";
import {
  MapContainer,
  TileLayer,
  Marker,
  Polyline,
  CircleMarker,
  Popup,
  useMap,
} from "react-leaflet";
import { statusOf } from "../config/statusConfig.js";

// divIcon avoids the broken default-marker-image problem with Vite.
const pin = (color, selected) =>
  L.divIcon({
    className: "pin",
    html: `<span class="${selected ? "sel" : ""}" style="background:${color}"></span>`,
    iconSize: [22, 22],
    iconAnchor: [11, 11],
  });

const hqIcon = L.divIcon({
  className: "pin",
  html: '<span class="hq">HQ</span>',
  iconSize: [34, 34],
  iconAnchor: [17, 17],
});

function FlyToSelected({ shipment }) {
  const map = useMap();
  const id = shipment?.id;
  useEffect(() => {
    if (shipment) map.flyTo([shipment.lat, shipment.lng], Math.max(map.getZoom(), 7));
    // only re-focus when the selection changes, not on every position update
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);
  return null;
}

export default function ShipmentMap({ hq, shipments, selectedId, onSelect }) {
  const selected = useMemo(
    () => shipments.find((s) => s.id === selectedId),
    [shipments, selectedId]
  );

  return (
    <MapContainer center={[hq.lat, hq.lng]} zoom={7} className="map">
      <TileLayer
        attribution='&copy; OpenStreetMap contributors'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      <FlyToSelected shipment={selected} />

      <Marker position={[hq.lat, hq.lng]} icon={hqIcon} zIndexOffset={1000}>
        <Popup>
          <strong>Your company (HQ)</strong>
          <br />
          {hq.source === "gps" ? "Using your current location" : "Default location"}
        </Popup>
      </Marker>

      {shipments.map((s) => {
        const { color, label } = statusOf(s.status);
        const isSel = s.id === selectedId;
        return (
          <div key={s.id}>
            {s.path.length > 1 && (
              <Polyline
                positions={s.path}
                pathOptions={{ color, weight: isSel ? 4 : 2, opacity: isSel ? 0.9 : 0.45 }}
              />
            )}
            <Marker
              position={[s.lat, s.lng]}
              icon={pin(color, isSel)}
              eventHandlers={{ click: () => onSelect(s.id) }}
            >
              <Popup>
                <strong>{s.trackingNumber}</strong>
                <br />
                {s.origin} to {s.destination}
                <br />
                {label}
              </Popup>
            </Marker>
          </div>
        );
      })}

      {selected && selected.destLat != null && (
        <CircleMarker
          center={[selected.destLat, selected.destLng]}
          radius={8}
          pathOptions={{ color: "#14202b", fillColor: "#fff", fillOpacity: 1, weight: 3 }}
        >
          <Popup>Destination: {selected.destination}</Popup>
        </CircleMarker>
      )}
    </MapContainer>
  );
}
