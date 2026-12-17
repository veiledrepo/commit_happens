import { useEffect, useState } from "react";

// Used when the browser blocks location access or has no GPS.
const FALLBACK = { name: "HQ", lat: 12.9716, lng: 77.5946, source: "default" };

// Asks the browser where you are right now and treats that as the company HQ.
// Works on http://localhost and on https sites only.
export default function useHeadquarters() {
  const [hq, setHq] = useState(null);

  useEffect(() => {
    if (!navigator.geolocation) {
      setHq(FALLBACK);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) =>
        setHq({
          name: "HQ",
          lat: pos.coords.latitude,
          lng: pos.coords.longitude,
          source: "gps",
        }),
      () => setHq(FALLBACK),
      { timeout: 8000, maximumAge: 60000 }
    );
  }, []);

  return hq;
}
