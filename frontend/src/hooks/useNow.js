// A clock that re-renders the component every `ms`, so "checked 3 s ago" keeps counting.
import { useEffect, useState } from "react";

export default function useNow(ms = 1000) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), ms);
    return () => clearInterval(t);
  }, [ms]);
  return now;
}
