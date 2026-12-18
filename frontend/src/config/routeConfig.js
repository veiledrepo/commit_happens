// Delivery route optimizer: every business assumption lives here, in one place.
// These are ASSUMPTIONS for the demo (typical Karnataka diesel truck figures), not measured data.
// With the real backend, the server uses the same numbers (see ../ROUTE_OPTIMIZER_API.md) and sends them back
// in `assumptions`, so the screen always shows what was actually used.

export const RATES = {
  dieselPricePerLitre: 92, // INR per litre
  petrolPricePerLitre: 103, // INR per litre (bikes)
  driverCostPerHour: 90, // INR per hour of driving
  tollCostPerKm: 2.2, // INR per km on tolled roads, used when a vehicle type has no rate of its own
};

// The vehicle types a manager can choose from. Only the TYPE is chosen on the screen, not a registration number.
//   kmPerLitre : fuel economy when loaded     fuel     : which fuel it burns
//   tollPerKm  : rough toll rate for the class (bikes are toll-free on highways)
//   travelMode : the TomTom travelMode used to ask for a road that suits the vehicle
export const VEHICLE_TYPES = [
  { type: "Bike", kmPerLitre: 40, fuel: "petrol", tollPerKm: 0, travelMode: "motorcycle" },
  { type: "Goods carrier", kmPerLitre: 20, fuel: "diesel", tollPerKm: 1.2, travelMode: "van" },
  { type: "Van", kmPerLitre: 12, fuel: "diesel", tollPerKm: 1.2, travelMode: "van" },
  { type: "Mini truck", kmPerLitre: 14, fuel: "diesel", tollPerKm: 1.9, travelMode: "truck" },
  { type: "Truck", kmPerLitre: 6, fuel: "diesel", tollPerKm: 3.8, travelMode: "truck" },
];
export const DEFAULT_VEHICLE = "Truck";
export const DEFAULT_KM_PER_LITRE = 10;
export const findVehicleType = (type) => VEHICLE_TYPES.find((v) => v.type === type);
export const vehicleProfile = (type) => findVehicleType(type) ?? findVehicleType(DEFAULT_VEHICLE);

// Engines burn more fuel in stop-and-go traffic and at very high speed. Based on the AVERAGE speed of a route.
export const FUEL_BANDS = [
  { maxKmh: 30, factor: 1.25 }, // crawling
  { maxKmh: 45, factor: 1.1 },
  { maxKmh: 75, factor: 1.0 }, // efficient cruising
  { maxKmh: Infinity, factor: 1.08 }, // very fast
];

// Route kinds requested from the map provider (TomTom routeType): the quickest, the shortest and the "eco" route.
export const ROUTE_KINDS = ["fastest", "shortest", "eco"];

// One colour per route on the map, cards and swatches (same order everywhere).
export const ROUTE_COLORS = ["#1d6fd8", "#c2410c", "#7c3aed"];

export const LABELS = {
  SHORTEST: { text: "Shortest", color: "#7c3aed" },
  FASTEST: { text: "Fastest", color: "#1d6fd8" },
  MOST_FUEL_EFFICIENT: { text: "Most fuel-efficient", color: "#2f855a" },
  CHEAPEST: { text: "Cheapest", color: "#b45309" },
};

export const PROVIDERS = {
  tomtom: "TomTom (live traffic)",
  osrm: "OpenStreetMap routing (no traffic, no tolls)",
  estimate: "Approximate estimate (not a verified road)",
  server: "Backend server",
};
