import { useCallback, useEffect, useState } from 'react';
import { fetchBackendHealth } from '../services/healthService';
import type { HealthStatusData } from '../types/health';

export interface BackendHealthState {
  loading: boolean;
  data: HealthStatusData | null;
  error: string | null;
  retry: () => void;
}

export function useBackendHealth(): BackendHealthState {
  const [loading, setLoading] = useState(true);
  const [data, setData] = useState<HealthStatusData | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  const retry = useCallback(() => {
    setAttempt((prev) => prev + 1);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);

    fetchBackendHealth(controller.signal)
      .then((result) => {
        setData(result);
        setLoading(false);
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted) return;
        const message =
          err instanceof Error ? err.message : 'Unable to reach backend service';
        setData(null);
        setError(message);
        setLoading(false);
      });

    return () => controller.abort();
  }, [attempt]);

  return { loading, data, error, retry };
}
