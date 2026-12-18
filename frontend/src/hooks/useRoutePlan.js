// Asks for the best routes whenever the (source, destination, vehicle) choice changes. Same pattern as useSupplierScorecard.
import { useCallback, useEffect, useState } from "react";
import { optimizeRoute } from "../services/routeOptimizerService.js";

export default function useRoutePlan({ sourceId, destinationId, vehicleType }) {
  const [version, setVersion] = useState(0);
  const [state, setState] = useState({ key: null, data: null, error: null });
  const ready = Number.isSafeInteger(sourceId) && sourceId > 0 && Number.isSafeInteger(destinationId) && destinationId > 0 && sourceId !== destinationId;
  const key = ready ? [sourceId, destinationId, vehicleType ?? "", version].join("|") : null;

  useEffect(() => {
    if (!ready) return undefined;
    let active = true;
    optimizeRoute({ sourceId, destinationId, vehicleType }).then(
      (data) => active && setState({ key, data, error: null }),
      (e) => active && setState({ key, data: null, error: e.message })
    );
    return () => { active = false; };
  }, [key, ready, sourceId, destinationId, vehicleType]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  if (!ready) return { data: null, error: null, loading: false, reload };
  return { data: state.key === key ? state.data : null, error: state.key === key ? state.error : null, loading: state.key !== key, reload };
}
