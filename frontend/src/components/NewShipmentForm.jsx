import { useState } from "react";
import { CITIES } from "../config/cities.js";

export default function NewShipmentForm({ onCreate }) {
  const [destination, setDestination] = useState(CITIES[1].name);

  const submit = (e) => {
    e.preventDefault();
    onCreate({ destination });
  };

  return (
    <form className="new-form" onSubmit={submit}>
      <label>
        From
        <input value="HQ (your location)" disabled />
      </label>
      <label>
        Destination
        <select value={destination} onChange={(e) => setDestination(e.target.value)}>
          {CITIES.map((c) => (
            <option key={c.name}>{c.name}</option>
          ))}
        </select>
      </label>
      <button type="submit" className="primary">
        Send shipment from HQ
      </button>
    </form>
  );
}
