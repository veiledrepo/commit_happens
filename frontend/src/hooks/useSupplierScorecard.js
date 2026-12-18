// Loads the supplier scorecard whenever the filter or sorting changes.
// The sorting is sent to the server (see supplierService.js); this hook only tracks loading and errors.
import { useCallback, useEffect, useState } from "react";
import { getSupplierScorecard } from "../services/supplierService.js";

export default function useSupplierScorecard({ productId, sortBy, order, needByDays, requiredQuantity }) {
  const [version, setVersion] = useState(0);
  const [state, setState] = useState({ key: null, data: null, error: null });
  // Same key = same request. `loading` is simply "we haven't received the answer for the current key yet".
  const key = [productId, sortBy, order, needByDays, requiredQuantity, version].join("|");

  useEffect(() => {
    let active = true;
    getSupplierScorecard({ productId, sortBy, order, needByDays, requiredQuantity }).then(
      (data) => active && setState({ key, data, error: null }),
      (e) => active && setState({ key, data: null, error: e.message })
    );
    return () => { active = false; };
  }, [key, productId, sortBy, order, needByDays, requiredQuantity]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data: state.key === key ? state.data : null, error: state.key === key ? state.error : null, loading: state.key !== key, reload };
}
