// Used by the "New shipment" form and the mock data.
export const CITIES = [
  { name: "Bengaluru", lat: 12.9716, lng: 77.5946 },
  { name: "Mysuru", lat: 12.2958, lng: 76.6394 },
  { name: "Chennai", lat: 13.0827, lng: 80.2707 },
  { name: "Hyderabad", lat: 17.385, lng: 78.4867 },
  { name: "Hubballi", lat: 15.3647, lng: 75.124 },
  { name: "Mangaluru", lat: 12.9141, lng: 74.856 },
  { name: "Pune", lat: 18.5204, lng: 73.8567 },
  { name: "Kochi", lat: 9.9312, lng: 76.2673 },
];

export const cityByName = (name) => CITIES.find((c) => c.name === name);
