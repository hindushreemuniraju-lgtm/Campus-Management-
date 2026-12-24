import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Clock, Coffee, Plus, RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PeriodDto, PeriodType } from '../../types/timetable';

export function AdminPeriodsPage() {
  const { user } = useAuth();
  const [periods, setPeriods] = useState<PeriodDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [periodNumber, setPeriodNumber] = useState('1');
  const [label, setLabel] = useState('Period 1');
  const [startTime, setStartTime] = useState('09:00');
  const [endTime, setEndTime] = useState('10:00');
  const [periodType, setPeriodType] = useState<PeriodType>('TEACHING');
  const [displayOrder, setDisplayOrder] = useState('1');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<PeriodDto[]>('/admin/periods');
      setPeriods(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load periods.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const onCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await apiRequest('/admin/periods', {
        method: 'POST',
        body: JSON.stringify({
          periodNumber: Number(periodNumber),
          label,
          startTime,
          endTime,
          periodType,
          displayOrder: Number(displayOrder),
        }),
      });
      setFeedback(`Period "${label}" created.`);
      setPeriodNumber(String(Number(periodNumber) + 1));
      setDisplayOrder(String(Number(displayOrder) + 1));
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create period.');
    }
  };

  const toggleActive = async (p: PeriodDto) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/periods/${p.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ active: !p.active }),
      });
      setFeedback(`Period "${p.label}" updated.`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update period.');
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Periods & Breaks"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Clock className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Period & Break Configuration ({periods.length})
            </h2>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <form onSubmit={(e) => void onCreate(e)} className="bento-card p-5 space-y-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Add Period / Break
            </h3>
            <div className="grid grid-cols-2 gap-2">
              <input required type="number" min={1} value={periodNumber} onChange={(e) => setPeriodNumber(e.target.value)} placeholder="Period #" className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required type="number" min={1} value={displayOrder} onChange={(e) => setDisplayOrder(e.target.value)} placeholder="Order" className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            </div>
            <input required placeholder="Label (e.g. Period 1 or Lunch Break)" value={label} onChange={(e) => setLabel(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            <div className="grid grid-cols-2 gap-2">
              <input required type="time" value={startTime} onChange={(e) => setStartTime(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required type="time" value={endTime} onChange={(e) => setEndTime(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            </div>
            <select value={periodType} onChange={(e) => setPeriodType(e.target.value as PeriodType)} className="w-full rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
              <option value="TEACHING">TEACHING</option>
              <option value="BREAK">BREAK</option>
            </select>
            <button type="submit" className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white" style={{ backgroundColor: 'var(--brand-primary)' }}>
              <Plus className="h-3.5 w-3.5" /> Add Period
            </button>
          </form>

          <div className="bento-card p-5 lg:col-span-2 space-y-2">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Configured Periods
            </h3>
            {loading ? (
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading periods...</p>
            ) : periods.length === 0 ? (
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No periods configured yet.</p>
            ) : (
              periods.map((p) => (
                <div key={p.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="flex items-center gap-2">
                    {p.periodType === 'BREAK' && <Coffee className="h-4 w-4" style={{ color: 'var(--status-warning)' }} />}
                    <div>
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        #{p.periodNumber} {p.label}
                      </span>
                      <span className="ml-2 text-xs" style={{ color: 'var(--text-secondary)' }}>
                        {p.startTime.slice(0, 5)} – {p.endTime.slice(0, 5)} · {p.periodType}
                      </span>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => void toggleActive(p)}
                    className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                    style={{
                      borderColor: 'var(--border-subtle)',
                      color: p.active ? 'var(--status-success)' : 'var(--status-warning)',
                    }}
                  >
                    {p.active ? 'Active' : 'Inactive'}
                  </button>
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </AuthenticatedShell>
  );
}
