# Delivery route optimizer (Checkpoint 4): backend contract

The **Delivery routes** page (`#/routes`) sends a source and a destination. The server answers with the candidate roads,
what each costs, and which one to take. TomTom is the routing provider; **its key lives only on the server**.

Live mode uses the backend exclusively and displays API errors. Only demo mode uses local scoring. Set TOMTOM_API_KEY on the backend, never a VITE-prefixed key.

## Request

```
POST /api/routes/optimize
{ "sourceId": 5, "destinationId": 1, "vehicleType": "Van" }
```

`sourceId` and `destinationId` are location ids (`GET /api/locations`) and must differ. `vehicleType` is optional and is a **type, not a
registration number**: `Bike`, `Goods carrier`, `Van`, `Mini truck` or `Truck` (default `Truck`). It picks fuel economy, fuel and toll class, and
the TomTom `travelMode`. Unknown ids -> 404, same ids or unknown vehicle type -> 400, in the usual `ApiExceptionHandler` shape.

## Response

```json
{
  "provider": "tomtom",
  "generatedAt": "2026-12-18T05:30:00Z",
  "sourceId": 5, "destinationId": 1,
  "vehicle": { "type": "Van", "kmPerLitre": 12, "fuelType": "diesel", "tollPerKm": 1.2 },
  "assumptions": { "dieselPricePerLitre": 92, "petrolPricePerLitre": 103, "driverCostPerHour": 90, "kmPerLitre": 12, "fuelType": "diesel", "tollPerKm": 1.2 },
  "recommendedRouteId": "fastest",
  "notes": [],
  "routes": [
    { "id": "fastest", "kind": "fastest", "distanceKm": 142.3, "durationMin": 150, "trafficDelayMin": 10, "tollKm": 96.4,
      "geometry": [[12.97, 77.59], [12.9, 77.1]], "fuelLitres": 12, "fuelCost": 1104, "tollCost": 115.68, "driverCost": 225, "totalCost": 1444.68, "labels": ["FASTEST", "SHORTEST", "MOST_FUEL_EFFICIENT", "CHEAPEST"], "recommended": true }
  ]
}
```

Each route includes id, kind, distanceKm, durationMin, geometry, fuelLitres, fuelCost, tollKm, tollCost, driverCost, totalCost, labels and recommended. The frontend adds a display-only route name and uses recommendedRouteId. Unknown toll and traffic values remain null; no costs are recalculated in live mode.

## How to get the roads from TomTom (server side)

One Calculate Route call per route type, same pair of points, up to 3 calls (cache the result per source/destination for ~10 minutes):

```
GET https://api.tomtom.com/routing/1/calculateRoute/{lat,lon}:{lat,lon}/json
    ?key=<server key>&routeType=fastest|shortest|eco&traffic=true&travelMode=truck|van|motorcycle
    &computeTravelTimeFor=all&sectionType=tollRoad&routeRepresentation=polyline
```

* `routes[0].summary.lengthInMeters` -> `distanceKm`; `travelTimeInSeconds` -> `durationMin` (includes live traffic); `trafficDelayInSeconds` -> `trafficDelayMin`.
* `legs[].points[]` -> `geometry`. Sections with `sectionType` = toll road (`startPointIndex`..`endPointIndex`) -> add up their length for `tollKm`.
* Drop a route that is the same road as one already returned (distance within 0.5% and time within 1%).
* `travelMode` comes from the vehicle type (Bike = motorcycle, Goods carrier and Van = van, Mini truck and Truck = truck). If unavailable for a region, the server tries OSRM driving-profile routing; that fallback is not truck-specific.
* **Not verified:** TomTom coverage and truck support for Indian roads. Test Bengaluru -> Mysuru with the real key before the demo.

## Rules (backend RouteScoring; frontend mirrors for demo only)

| Value | Rule |
| --- | --- |
| Fuel (L) | `distanceKm / kmPerLitre x factor`; factor by average speed: <=30 km/h 1.25, <=45 1.10, <=75 1.00, above 1.08 |
| Fuel cost | litres x the price of the vehicle's fuel (`dieselPricePerLitre`, or `petrolPricePerLitre` for a Bike) |
| Toll cost | `tollKm x tollPerKm` of the vehicle type (null when `tollKm` is unknown) |
| Driver cost | hours x `driverCostPerHour` |
| Total cost | fuel + toll + driver |
| `SHORTEST` | smallest distanceKm |
| `FASTEST` | smallest `durationMin` |
| `MOST_FUEL_EFFICIENT` | smallest `fuelLitres` |
| `CHEAPEST` | smallest `totalCost` (ties go to the faster road) |
| Recommended | the `CHEAPEST` route (driver time is already in the cost, so time is priced in) |

| Vehicle type | km/L | Fuel | Toll per km | travelMode |
| --- | --- | --- | --- | --- |
| Bike | 40 | petrol | 0 | motorcycle |
| Goods carrier | 20 | diesel | 1.2 | van |
| Van | 12 | diesel | 1.2 | van |
| Mini truck | 14 | diesel | 1.9 | truck |
| Truck | 6 | diesel | 3.8 | truck |

Fuel prices, driver rate and the toll rates are **assumptions**,
not measured data; the screen prints them under the cost table. Real toll prices (FASTag) would need a toll API such as TollGuru.

## Optional later: server-computed inventory alerts

The inventory alerts (bell, Inventory tab, dashboard) are built in the browser from `GET /api/inventory` and `GET /api/shipments`
(`src/lib/alerts.js`). If the backend wants to own them later, add `GET /api/inventory/alerts` returning the same objects
(`id`, `kind`, `severity`, `productId`, `title`, `summary`, `explanation[]`, `facts[]`) and swap `buildAlerts` in
`src/context/InventoryMonitor.jsx`.
