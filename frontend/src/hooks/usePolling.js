import { useCallback, useEffect, useState } from "react";

// Loads data now, then again every `intervalMs` (0 = only once).
// `fetcher` must be a function defined outside the component, so it never changes.
export default function usePolling(fetcher, intervalMs = 0) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let active = true;
    let inFlight = false; // skip a poll while the previous request is still running
    const run = () => {
      if (inFlight) return;
      inFlight = true;
      fetcher()
        .then(
          (data) => active && setState({ data, error: null, loading: false }),
          (e) => active && setState((s) => ({ ...s, error: e.message, loading: false }))
        )
        .finally(() => { inFlight = false; });
    };
    run();
    const timer = intervalMs ? setInterval(run, intervalMs) : null;
    return () => {
      active = false;
      if (timer) clearInterval(timer);
    };
  }, [fetcher, intervalMs, version]);

  // Fetch again straight away, for example after creating a shipment.
  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { ...state, reload };
}
