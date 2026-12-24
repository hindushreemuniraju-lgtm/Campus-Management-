import { useCallback, useEffect, useState } from 'react';
import { BellRing, Megaphone, RefreshCw, RotateCcw, Send } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  AdminNotificationOverviewDto,
  AnnouncementDto,
  AnnouncementScope,
  NotificationPriority,
  OutboxDeliveryViewDto,
} from '../../types/notification';

export function AdminNotificationsPage() {
  const { user } = useAuth();
  const [overview, setOverview] = useState<AdminNotificationOverviewDto | null>(null);
  const [deliveries, setDeliveries] = useState<OutboxDeliveryViewDto[]>([]);
  const [announcements, setAnnouncements] = useState<AnnouncementDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [priority, setPriority] = useState<NotificationPriority>('NORMAL');
  const [targetScope, setTargetScope] = useState<AnnouncementScope>('ALL_USERS');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, del, ann] = await Promise.all([
        apiRequest<AdminNotificationOverviewDto>('/admin/notifications/overview'),
        apiRequest<PageResponse<OutboxDeliveryViewDto>>('/admin/notifications/deliveries?page=0&size=20'),
        apiRequest<PageResponse<AnnouncementDto>>('/admin/announcements?page=0&size=20'),
      ]);
      setOverview(ov);
      setDeliveries(del.content);
      setAnnouncements(ann.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load notification monitoring.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const createAnnouncement = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<AnnouncementDto>('/admin/announcements', {
        method: 'POST',
        body: JSON.stringify({
          title: title.trim(),
          message: message.trim(),
          priority,
          targetScope,
        }),
      });
      setTitle('');
      setMessage('');
      setFeedback('Draft announcement created.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create announcement.');
    }
  };

  const publishAnnouncement = async (id: string) => {
    setError(null);
    setFeedback(null);
    try {
      const pub = await apiRequest<AnnouncementDto>(`/admin/announcements/${id}/publish`, { method: 'POST' });
      setFeedback(`Announcement published to ${pub.recipientCount} recipient(s).`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to publish announcement.');
    }
  };

  const retryOutbox = async (id: string) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/notifications/${id}/retry`, { method: 'POST' });
      setFeedback('Notification queued for retry.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Retry rejected.');
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Notifications & Announcements"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <BellRing className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Outbox Delivery Monitoring &amp; Announcements
            </h2>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        {loading && <div className="bento-card h-36 animate-pulse" />}

        {overview && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard label="Delivered / Accepted" value={overview.deliveredOrAcceptedCount} icon={BellRing} />
            <StatCard label="Pending Queue" value={overview.pendingCount} icon={BellRing} />
            <StatCard label="Retry Scheduled" value={overview.retryScheduledCount} icon={RotateCcw} />
            <StatCard label="Failed / Skipped" value={overview.failedCount + overview.skippedCount} icon={BellRing} />
          </div>
        )}

        <form onSubmit={(e) => void createAnnouncement(e)} className="bento-card p-5 space-y-4">
          <div className="flex items-center gap-2">
            <Megaphone className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Create Campus Announcement
            </h3>
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 text-xs">
            <label className="space-y-1 sm:col-span-2">
              <span style={{ color: 'var(--text-secondary)' }}>Title</span>
              <input
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Announcement title"
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Target Audience</span>
              <select
                value={targetScope}
                onChange={(e) => setTargetScope(e.target.value as AnnouncementScope)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="ALL_USERS">All Users</option>
                <option value="ALL_STUDENTS">All Students</option>
                <option value="ALL_TEACHERS">All Lecturers</option>
              </select>
            </label>
            <label className="space-y-1 sm:col-span-2">
              <span style={{ color: 'var(--text-secondary)' }}>Message</span>
              <textarea
                required
                rows={2}
                value={message}
                onChange={(e) => setMessage(e.target.value)}
                placeholder="Institutional announcement details..."
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Priority</span>
              <select
                value={priority}
                onChange={(e) => setPriority(e.target.value as NotificationPriority)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="NORMAL">NORMAL</option>
                <option value="HIGH">HIGH</option>
                <option value="URGENT">URGENT</option>
                <option value="LOW">LOW</option>
              </select>
            </label>
          </div>
          <button
            type="submit"
            className="rounded-xl px-4 py-2 text-xs font-semibold text-white"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            Save Draft Announcement
          </button>
        </form>

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Announcements ({announcements.length})
          </h3>
          {announcements.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No announcements created yet.</p>
          ) : (
            <div className="space-y-2">
              {announcements.map((a) => (
                <div key={a.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div>
                    <p className="font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>{a.title}</p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      {a.targetScope} · {a.announcementStatus} · Recipients: {a.recipientCount}
                    </p>
                  </div>
                  {a.announcementStatus !== 'PUBLISHED' && (
                    <button
                      type="button"
                      onClick={() => void publishAnnouncement(a.id)}
                      className="inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-semibold text-white"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <Send className="h-3 w-3" /> Publish
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Recent Outbox Deliveries (Redacted)
          </h3>
          {deliveries.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No outbox deliveries recorded yet.</p>
          ) : (
            <div className="space-y-2">
              {deliveries.map((d) => (
                <div key={d.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div>
                    <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      {d.eventType} · {d.channel} · {d.deliveryStatus}
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Recipient: {d.maskedContact} · Attempts: {d.attemptCount}/{d.maxAttempts}
                      {d.lastError ? ` · ${d.lastError}` : ''}
                    </p>
                  </div>
                  {d.deliveryStatus === 'FAILED' && (
                    <button
                      type="button"
                      onClick={() => void retryOutbox(d.id)}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1 text-xs font-semibold"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                    >
                      <RotateCcw className="h-3 w-3" /> Retry
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
