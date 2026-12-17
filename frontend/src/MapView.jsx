import { useEffect, useRef } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { STAGES } from './api'

const WAREHOUSE = [41.409, -75.662] // Scranton
const CITIES = {
  Stamford: [41.053, -73.539],
  Dunmore: [41.42, -75.632],
  Carbondale: [41.574, -75.502],
  'Wilkes-Barre': [41.246, -75.881],
  Honesdale: [41.577, -75.259],
}
// How far along the route each stage is (0 = warehouse, 1 = destination)
const PROGRESS = [0, 0, 0.5, 0.85, 1]

// Use real coordinates if the backend sends them, otherwise estimate from status.
function position(s) {
  if (s.lat != null && s.lng != null) return [s.lat, s.lng]
  const dest = CITIES[s.destination]
  if (!dest) return null
  const t = PROGRESS[STAGES.indexOf(s.status)] ?? 0
  return WAREHOUSE.map((v, i) => v + (dest[i] - v) * t)
}

export default function MapView({ shipments }) {
  const box = useRef(null)
  const layer = useRef(null)

  // Create the map once
  useEffect(() => {
    const map = L.map(box.current).fitBounds([WAREHOUSE, ...Object.values(CITIES)])
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(map)
    layer.current = L.layerGroup().addTo(map)
    return () => map.remove()
  }, [])

  // Redraw routes and markers when shipments change
  useEffect(() => {
    layer.current.clearLayers()
    L.circleMarker(WAREHOUSE, { radius: 9, color: '#111' })
      .bindTooltip('Scranton warehouse')
      .addTo(layer.current)

    shipments.forEach((s) => {
      const pos = position(s)
      if (!pos) return
      const color = s.delayed ? '#dc2626' : s.status === 'Delivered' ? '#16a34a' : '#2563eb'
      if (CITIES[s.destination]) {
        L.polyline([WAREHOUSE, CITIES[s.destination]], { color, weight: 2, dashArray: '6' })
          .addTo(layer.current)
      }
      L.circleMarker(pos, { radius: 7, color, fillOpacity: 0.9 })
        .bindTooltip(`${s.id} · ${s.delayed ? 'Delayed' : s.status}`)
        .addTo(layer.current)
    })
  }, [shipments])

  return <div ref={box} className="map" />
}