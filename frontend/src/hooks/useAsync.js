import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Загрузка данных с API: состояния loading / error / data и повтор (reload).
 * Устаревшие запросы отменяются, чтобы быстрый ввод в поиске не перезаписывал свежие данные старыми.
 */
export function useAsync(loader, deps) {
  const [state, setState] = useState({ data: null, loading: true, error: null });
  const [version, setVersion] = useState(0);
  const loaderRef = useRef(loader);
  loaderRef.current = loader;

  useEffect(() => {
    const controller = new AbortController();
    setState((prev) => ({ ...prev, loading: true, error: null }));
    loaderRef.current(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setState({ data, loading: false, error: null });
      })
      .catch((error) => {
        if (!controller.signal.aborted && error.name !== 'AbortError') {
          setState((prev) => ({ ...prev, loading: false, error }));
        }
      });
    return () => controller.abort();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { ...state, reload };
}
