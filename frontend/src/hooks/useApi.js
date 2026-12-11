import { useCallback, useEffect, useState } from 'react';

/** Carga datos con `loader` y vuelve a cargarlos cuando cambian las dependencias. */
export function useApi(loader, deps = []) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const cargar = useCallback(loader, deps);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await cargar());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [cargar]);

  useEffect(() => {
    reload();
  }, [reload]);

  return { data, setData, loading, error, reload };
}
