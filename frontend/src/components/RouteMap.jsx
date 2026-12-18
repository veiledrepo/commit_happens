import { useEffect } from "react";
import { ROUTE_COLORS } from "../config/routeConfig.js";
import { MapContainer, TileLayer, Polyline, CircleMarker, Tooltip, useMap } from "react-leaflet";


function Fit({ points }) {
  const map = useMap();
  const key = points.map((p) => p.join(",")).join("|");
  useEffect(() => {
    if (points.length > 1) map.fitBounds(points, { padding: [30, 30] });
    // refit only when the route set changes
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
  return null;
}

// All candidate roads on one map; the selected one is drawn thick. Without road geometry (estimate mode) a dashed
// straight line is drawn, so nobody mistakes it for a real road.
export default function RouteMap({ source, destination, routes, selectedId }) {
  const a = [source.latitude, source.longitude];
  const b = [destination.latitude, destination.longitude];
  const all = routes.flatMap((r) => r.geometry ?? []);
  const fitPoints = all.length ? all : [a, b];
  const hasRoad = routes.some((r) => r.geometry?.length > 1);
  return (
    <div className="route-map-wrap">
      <MapContainer center={a} zoom={7} className="map route-map">
        <TileLayer attribution="&copy; OpenStreetMap contributors" url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
        <Fit points={fitPoints} />
        {hasRoad
          ? [...routes].sort((x, y) => (x.id === selectedId) - (y.id === selectedId)).map((r) => r.geometry?.length > 1 && (
            <Polyline key={r.id} positions={r.geometry}
              pathOptions={{ color: ROUTE_COLORS[routes.indexOf(r) % ROUTE_COLORS.length], weight: r.id === selectedId ? 7 : 4, opacity: r.id === selectedId ? 0.95 : 0.5 }} />
          ))
          : <Polyline positions={[a, b]} pathOptions={{ color: "#64748b", weight: 4, dashArray: "8 8" }} />}
        <CircleMarker center={a} radius={9} pathOptions={{ color: "#fff", weight: 3, fillColor: "#0f4c81", fillOpacity: 1 }}><Tooltip permanent direction="top">{source.name}</Tooltip></CircleMarker>
        <CircleMarker center={b} radius={9} pathOptions={{ color: "#fff", weight: 3, fillColor: "#14202b", fillOpacity: 1 }}><Tooltip permanent direction="top">{destination.name}</Tooltip></CircleMarker>
      </MapContainer>
      {!hasRoad && <p className="legend">No road geometry from this provider, so a straight line is shown between the two points.</p>}
    </div>
  );
}
