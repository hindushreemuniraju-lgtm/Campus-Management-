import { Activity, Database, RefreshCw, ServerCrash } from 'lucide-react';
import { useBackendHealth } from '../../hooks/useBackendHealth';

export function BackendStatusBadge() {
  const { loading, data, error, retry } = useBackendHealth();

  if (loading) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="bento-card flex items-center justify-between gap-3 px-4 py-3 text-sm"
      >
        <div className="flex items-center gap-2.5">
          <span
            className="h-2.5 w-2.5 rounded-full animate-pulse"
            style={{ backgroundColor: 'var(--status-info)' }}
          />
          <span style={{ color: 'var(--text-secondary)' }}>
            Checking local backend &amp; PostgreSQL connection...
          </span>
        </div>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="bento-card flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-sm"
        style={{ borderColor: 'var(--status-error)' }}
      >
        <div className="flex items-center gap-2.5">
          <ServerCrash
            className="h-4 w-4 shrink-0"
            style={{ color: 'var(--status-error)' }}
            aria-hidden="true"
          />
          <div>
            <span className="font-semibold" style={{ color: 'var(--status-error)' }}>
              Backend Offline
            </span>
            <span className="ml-2" style={{ color: 'var(--text-secondary)' }}>
              ({error ?? 'No response from /api/v1/health'})
            </span>
          </div>
        </div>
        <button
          type="button"
          onClick={retry}
          className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition-transform active:scale-95"
          style={{
            backgroundColor: 'var(--status-error-soft)',
            color: 'var(--status-error)',
          }}
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          Retry
        </button>
      </div>
    );
  }

  const isUp = data.status === 'UP' && data.database === 'CONNECTED';

  return (
    <div
      role="status"
      aria-live="polite"
      className="bento-card flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-sm"
    >
      <div className="flex flex-wrap items-center gap-3">
        <span
          className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold"
          style={{
            backgroundColor: isUp ? 'var(--status-success-soft)' : 'var(--status-warning-soft)',
            color: isUp ? 'var(--status-success)' : 'var(--status-warning)',
          }}
        >
          <Activity className="h-3.5 w-3.5" aria-hidden="true" />
          API: {data.status}
        </span>

        <span
          className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold"
          style={{
            backgroundColor:
              data.database === 'CONNECTED'
                ? 'var(--status-success-soft)'
                : 'var(--status-error-soft)',
            color:
              data.database === 'CONNECTED'
                ? 'var(--status-success)'
                : 'var(--status-error)',
          }}
        >
          <Database className="h-3.5 w-3.5" aria-hidden="true" />
          PostgreSQL: {data.database}
        </span>

        <span className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          Phase: <strong style={{ color: 'var(--text-primary)' }}>{data.phase}</strong>
        </span>
      </div>

      <button
        type="button"
        onClick={retry}
        className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-medium transition-colors"
        style={{
          backgroundColor: 'var(--bg-elevated)',
          color: 'var(--text-secondary)',
        }}
      >
        <RefreshCw className="h-3 w-3" aria-hidden="true" />
        Refresh
      </button>
    </div>
  );
}
