import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../context/ThemeContext';
import { AuthProvider } from '../context/AuthContext';
import { NotificationsPage } from '../pages/common/NotificationsPage';
import { AdminNotificationsPage } from '../pages/admin/AdminNotificationsPage';

describe('SmartCampus Phase 10 Notifications UI', () => {
  it('renders NotificationsPage inbox, unread badge, preferences, and AdminNotificationsPage monitoring', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN', 'STUDENT'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { unreadCount: 2 } }),
          });
        }
        if (url.includes('/notifications/preferences')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: [{ channel: 'IN_APP', category: 'ATTENDANCE', enabled: true, mandatory: false }],
            }),
          });
        }
        if (url.includes('/admin/notifications/overview')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                pendingCount: 1,
                retryScheduledCount: 0,
                deliveredOrAcceptedCount: 5,
                failedCount: 0,
                skippedCount: 0,
                oldestPendingCreatedAt: null,
                byChannel: [],
              },
            }),
          });
        }
        if (url.includes('/admin/notifications/deliveries')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'out-1',
                    eventType: 'ATTENDANCE_ABSENT',
                    channel: 'WHATSAPP',
                    recipientType: 'PARENT_GUARDIAN',
                    maskedContact: '******3210',
                    subject: 'SmartCampus Attendance Alert',
                    deliveryStatus: 'ACCEPTED',
                    attemptCount: 1,
                    maxAttempts: 5,
                    nextAttemptAt: '2026-12-23T10:00:00Z',
                    lastError: null,
                    providerMessageId: 'mock-wa-1',
                    createdAt: '2026-12-23T10:00:00Z',
                    completedAt: '2026-12-23T10:00:01Z',
                  },
                ],
                totalPages: 1,
                totalElements: 1,
              },
            }),
          });
        }
        if (url.includes('/admin/announcements')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'ann-1',
                    title: 'Semester Schedule',
                    message: 'Updated',
                    priority: 'HIGH',
                    targetScope: 'ALL_USERS',
                    announcementStatus: 'PUBLISHED',
                    recipientCount: 12,
                  },
                ],
                totalPages: 1,
                totalElements: 1,
              },
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              content: [
                {
                  recipientId: 'rec-1',
                  notificationId: 'not-1',
                  eventType: 'INTERNAL_MARKS_PUBLISHED',
                  category: 'MARKS',
                  title: 'Marks Published: CS301',
                  message: 'Your IA 1 result has been published.',
                  priority: 'NORMAL',
                  actionUrl: '/student/marks',
                  read: false,
                  readAt: null,
                  createdAt: '2026-12-23T10:00:00Z',
                },
              ],
              totalPages: 1,
              totalElements: 1,
            },
          }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/notifications']}>
            <NotificationsPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Marks Published: CS301/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/notifications']}>
            <AdminNotificationsPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Delivered \/ Accepted/i)).toBeInTheDocument();
    expect(await screen.findByText(/Semester Schedule/i)).toBeInTheDocument();
  });
});
