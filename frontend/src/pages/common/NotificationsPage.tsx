import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck, RefreshCw, SlidersHorizontal } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS, STUDENT_NAV_ITEMS, TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  NotificationCategory,
  NotificationPreferenceItemDto,
  UserNotificationDto,
} from '../../types/notification';

export function NotificationsPage() {
  const { user } = useAuth();
  const [items, setItems] = useState<UserNotificationDto[]>([]);
  const [prefs, setPrefs] = useState<NotificationPreferenceItemDto[]>([]);
  const [category, setCategory] = useState<'' | NotificationCategory>('');
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [showPrefs, setShowPrefs] = useState(false);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const navItems = user?.roles.includes('ADMIN')
    ? ADMIN_NAV_ITEMS
    : user?.roles.includes('TEACHER')
      ? TEACHER_NAV_ITEMS
      : STUDENT_NAV_ITEMS;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        page: String(page),
        size: '15',
        unreadOnly: String(unreadOnly),
      });
      if (category) params.set('category', category);

      const [inbox, prefList] = await Promise.all([
        apiRequest<PageResponse<UserNotificationDto>>(`/notifications?${params.toString()}`),
        apiRequest<NotificationPreferenceItemDto[]>('/notifications/preferences'),
      ]);
      setItems(inbox.content);
      setTotalPages(inbox.totalPages);
      setTotalElements(inbox.totalElements);
      setPrefs(prefList);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load notifications.');
    } finally {
      setLoading(false);
    }
  }, [page, unreadOnly, category]);

  useEffect(() => {
    void load();
  }, [load]);

  const markRead = async (recipientId: string) => {
    try {
      await apiRequest(`/notifications/${recipientId}/read`, { method: 'PATCH' });
      setItems((prev) =>
        prev.map((it) => (it.recipientId === recipientId ? { ...it, read: true } : it)),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to mark notification read.');
    }
  };

  const markAllRead = async () => {
    try {
      await apiRequest('/notifications/read-all', { method: 'POST' });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to mark all notifications read.');
    }
  };

  const togglePreference = async (item: NotificationPreferenceItemDto) => {
    if (item.mandatory) return;
    try {
      const updated = await apiRequest<NotificationPreferenceItemDto[]>('/notifications/preferences', {
        method: 'PATCH',
        body: JSON.stringify({
          preferences: [{ channel: item.channel, category: item.category, enabled: !item.enabled }],
        }),
      });
      setPrefs(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update preference.');
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Notification Centre"
      userTitle={user?.loginIdentifier ?? 'User'}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Bell className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Notifications ({totalElements})
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setShowPrefs((p) => !p)}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <SlidersHorizontal className="h-3.5 w-3.5" /> Preferences
            </button>
            <button
              type="button"
              onClick={() => void markAllRead()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
            >
              <CheckCheck className="h-3.5 w-3.5" /> Mark All Read
            </button>
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
          </div>
        </div>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {showPrefs && (
          <div className="bento-card p-5 space-y-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Notification Channel Preferences
            </h3>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Security communications (account invitations and password recovery) are mandatory and cannot be disabled.
            </p>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-4 text-xs">
              {prefs.map((p) => (
                <label
                  key={`${p.channel}-${p.category}`}
                  className="flex items-center justify-between rounded-xl border p-2.5"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <span style={{ color: 'var(--text-primary)' }}>
                    {p.category} · {p.channel}
                  </span>
                  <input
                    type="checkbox"
                    checked={p.enabled}
                    disabled={p.mandatory}
                    onChange={() => void togglePreference(p)}
                  />
                </label>
              ))}
            </div>
          </div>
        )}

        <div className="flex flex-wrap items-center gap-3">
          <select
            aria-label="Filter notifications by category"
            value={category}
            onChange={(e) => {
              setPage(0);
              setCategory(e.target.value as '' | NotificationCategory);
            }}
            className="rounded-xl border px-3 py-1.5 text-xs"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <option value="">All Categories</option>
            <option value="ATTENDANCE">Attendance</option>
            <option value="TIMETABLE">Timetable</option>
            <option value="MARKS">Marks</option>
            <option value="ANNOUNCEMENTS">Announcements</option>
            <option value="SECURITY">Security</option>
          </select>

          <label className="inline-flex items-center gap-1.5 text-xs" style={{ color: 'var(--text-secondary)' }}>
            <input
              type="checkbox"
              checked={unreadOnly}
              onChange={(e) => {
                setPage(0);
                setUnreadOnly(e.target.checked);
              }}
            />
            Unread only
          </label>
        </div>

        {loading ? (
          <div className="bento-card h-36 animate-pulse" />
        ) : items.length === 0 ? (
          <div className="bento-card p-8 text-center space-y-2">
            <p className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              No notifications found
            </p>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Notifications for attendance, timetable updates, published marks, and announcements will appear here.
            </p>
          </div>
        ) : (
          <div className="space-y-2">
            {items.map((n) => (
              <div
                key={n.recipientId}
                className="bento-card p-4 flex flex-wrap items-start justify-between gap-3"
                style={{ opacity: n.read ? 0.8 : 1, borderColor: n.read ? 'var(--border-subtle)' : 'var(--brand-primary)' }}
              >
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2 text-[11px] font-semibold">
                    <span style={{ color: 'var(--brand-primary)' }}>{n.category}</span>
                    <span style={{ color: 'var(--text-secondary)' }}>
                      {new Date(n.createdAt).toLocaleString('en-IN', { timeZone: 'Asia/Kolkata' })}
                    </span>
                    {!n.read && <span style={{ color: 'var(--status-warning)' }}>UNREAD</span>}
                  </div>
                  <h3 className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>{n.title}</h3>
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>{n.message}</p>
                  {n.actionUrl && (
                    <Link to={n.actionUrl} className="inline-block text-xs font-semibold pt-1" style={{ color: 'var(--brand-primary)' }}>
                      Open Related Page →
                    </Link>
                  )}
                </div>

                {!n.read && (
                  <button
                    type="button"
                    onClick={() => void markRead(n.recipientId)}
                    className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                  >
                    Mark Read
                  </button>
                )}
              </div>
            ))}
          </div>
        )}

        <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
      </div>
    </AuthenticatedShell>
  );
}
