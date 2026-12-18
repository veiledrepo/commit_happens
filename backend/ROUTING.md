# CP4 route optimizer

POST /api/routes/optimize
```json
{"sourceId":5,"destinationId":1,"vehicleType":"Van"}
```

The endpoint looks up coordinates from locations. Supported vehicles: Bike, Goods carrier, Van, Mini truck, Truck (default Truck). Invalid vehicle, coordinates or same origin/destination: 400. Unknown location: 404.

Configure the backend environment (never VITE variables):
- TOMTOM_API_KEY: optional TomTom key. The service asks for fastest, shortest and eco routes with the chosen travel mode and traffic.
- ROUTING_OSRM_ENABLED: true by default; false for offline tests or to disable the public OSRM fallback.
- ROUTING_OSRM_URL: OSRM server base URL, defaults to https://router.project-osrm.org. Use own server or appropriate provider for production. Public endpoint is for low-volume testing only.

If TomTom is missing or unavailable, OSRM returns driving routes, not truck-specific or live-traffic routes. If both fail, exactly one explicitly labelled estimate is returned without road geometry. The response includes provider and notes. No fake road alternatives or traffic delay numbers are generated. Credentials are never returned or logged. Cached results are reused for 10 minutes (estimate: one minute). Provider requests time out after 5 seconds, up to three TomTom calls and one OSRM call per uncached request.

Response fields: provider (tomtom, osrm, estimate), generatedAt, sourceId, destinationId, vehicle, assumptions, recommendedRouteId, notes, routes. Each route includes id, kind, distanceKm, durationMin, trafficDelayMin (nullable), tollKm (nullable), geometry ([[lat,lng], ...]), fuelLitres, fuelCost, tollCost (nullable), driverCost, totalCost, labels (FASTEST, SHORTEST, MOST_FUEL_EFFICIENT, CHEAPEST), recommended. Duplicate candidates are removed.

Fuel, labour and toll rates are illustrative assumptions in INR, not live prices. Unknown tolls are excluded and total is provisional. The lowest estimated cost wins, ties prefer faster. No DB changes are needed.

TomTom REST reference: https://docs.tomtom.com/routing-api/documentation/tomtom-maps/v1/calculate-route
OSRM HTTP reference: https://github.com/Project-OSRM/osrm-backend/blob/master/docs/http.md
