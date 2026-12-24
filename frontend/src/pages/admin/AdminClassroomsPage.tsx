import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { DoorOpen, Plus, RefreshCw, Search } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { ClassroomDto, RoomType } from '../../types/timetable';

export function AdminClassroomsPage() {
  const { user } = useAuth();
  const [rooms, setRooms] = useState<ClassroomDto[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [roomCode, setRoomCode] = useState('');
  const [roomName, setRoomName] = useState('');
  const [building, setBuilding] = useState('');
  const [roomType, setRoomType] = useState<RoomType>('CLASSROOM');
  const [capacity, setCapacity] = useState('60');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (search.trim()) params.set('search', search.trim());
      if (typeFilter) params.set('roomType', typeFilter);
      const res = await apiRequest<PageResponse<ClassroomDto>>(`/admin/classrooms?${params.toString()}`);
      setRooms(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load classrooms.');
    } finally {
      setLoading(false);
    }
  }, [page, search, typeFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const onCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await apiRequest('/admin/classrooms', {
        method: 'POST',
        body: JSON.stringify({
          roomCode,
          roomName,
          building,
          roomType,
          capacity: Number(capacity),
        }),
      });
      setFeedback(`Classroom ${roomCode.toUpperCase()} created.`);
      setRoomCode('');
      setRoomName('');
      setBuilding('');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create classroom.');
    }
  };

  const toggleActive = async (room: ClassroomDto) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/classrooms/${room.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ active: !room.active }),
      });
      setFeedback(`Classroom ${room.roomCode} ${room.active ? 'deactivated' : 'activated'}.`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update classroom.');
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Classroom Management"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <DoorOpen className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Classrooms & Laboratories ({totalElements})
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
              Add Classroom
            </h3>
            <input required placeholder="Room Code (e.g. C-301)" value={roomCode} onChange={(e) => setRoomCode(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            <input required placeholder="Room Name" value={roomName} onChange={(e) => setRoomName(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            <input required placeholder="Building / Block" value={building} onChange={(e) => setBuilding(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            <div className="grid grid-cols-2 gap-2">
              <select value={roomType} onChange={(e) => setRoomType(e.target.value as RoomType)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
                <option value="CLASSROOM">CLASSROOM</option>
                <option value="LABORATORY">LABORATORY</option>
                <option value="SEMINAR_HALL">SEMINAR_HALL</option>
              </select>
              <input required type="number" min={1} value={capacity} onChange={(e) => setCapacity(e.target.value)} placeholder="Capacity" className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
            </div>
            <button type="submit" className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white" style={{ backgroundColor: 'var(--brand-primary)' }}>
              <Plus className="h-3.5 w-3.5" /> Add Classroom
            </button>
          </form>

          <div className="bento-card p-5 lg:col-span-2 space-y-4">
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              <label className="relative flex items-center">
                <Search className="absolute left-3 h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
                <input
                  placeholder="Search room code, name, or building..."
                  value={search}
                  onChange={(e) => { setPage(0); setSearch(e.target.value); }}
                  className="w-full rounded-xl border pl-9 pr-3 py-2 text-sm"
                  style={inputStyle}
                />
              </label>
              <select value={typeFilter} onChange={(e) => { setPage(0); setTypeFilter(e.target.value); }} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
                <option value="">All Room Types</option>
                <option value="CLASSROOM">CLASSROOM</option>
                <option value="LABORATORY">LABORATORY</option>
                <option value="SEMINAR_HALL">SEMINAR_HALL</option>
              </select>
            </div>

            {loading ? (
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading classrooms...</p>
            ) : rooms.length === 0 ? (
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No classrooms configured yet.</p>
            ) : (
              <div className="space-y-2">
                {rooms.map((r) => (
                  <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
                    <div>
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>{r.roomCode}</span>{' '}
                      <span style={{ color: 'var(--text-secondary)' }}>— {r.roomName} ({r.building})</span>
                      <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                        {r.roomType} · Capacity: {r.capacity}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => void toggleActive(r)}
                      className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                      style={{
                        borderColor: 'var(--border-subtle)',
                        color: r.active ? 'var(--status-success)' : 'var(--status-warning)',
                      }}
                    >
                      {r.active ? 'Active' : 'Inactive'}
                    </button>
                  </div>
                ))}
              </div>
            )}

            <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
          </div>
        </div>
      </div>
    </AuthenticatedShell>
  );
}
