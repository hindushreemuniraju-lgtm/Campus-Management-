import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminAccountsPage } from '../pages/admin/AdminAccountsPage';
import { AdminSetupPage } from '../pages/admin/AdminSetupPage';

describe('Admin Governance & First-Time Setup UI', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('shows PRIMARY_ADMIN governance roster, enforces max 2 limit, and protects last active primary admin', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/admin/accounts/admins')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                maxAdmins: 2,
                currentCount: 2,
                callerIsPrimaryAdmin: true,
                admins: [
                  {
                    userId: 'a-1',
                    loginIdentifier: 'MAINADMIN',
                    email: 'principal@scit.edu',
                    primaryAdmin: true,
                    roles: ['ADMIN', 'PRIMARY_ADMIN'],
                    accountStatus: 'ACTIVE',
                    mustChangePassword: false,
                    lastLoginAt: null,
                    createdAt: '2026-12-31T00:00:00Z',
                  },
                  {
                    userId: 'a-2',
                    loginIdentifier: 'ADMIN02',
                    email: 'office@scit.edu',
                    primaryAdmin: false,
                    roles: ['ADMIN'],
                    accountStatus: 'ACTIVE',
                    mustChangePassword: false,
                    lastLoginAt: null,
                    createdAt: '2026-12-31T00:05:00Z',
                  },
                ],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <ThemeProvider>
        <MemoryRouter>
          <AdminAccountsPage />
        </MemoryRouter>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Administrator Governance \(2 \/ 2\)/i)).toBeInTheDocument();
    expect(screen.getByText('PRIMARY_ADMIN')).toBeInTheDocument();
    expect(screen.getByText('ADMIN (Secondary)')).toBeInTheDocument();
    expect(screen.getByText(/Maximum administrator limit reached/i)).toBeInTheDocument();

    const disableButtons = screen.getAllByRole('button', { name: /Disable/i });
    expect(disableButtons[0]).toBeDisabled();
    expect(disableButtons[1]).not.toBeDisabled();
  });

  it('shows read-only view on Administrators tab for secondary ADMIN', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/admin/accounts/admins')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                maxAdmins: 2,
                currentCount: 2,
                callerIsPrimaryAdmin: false,
                admins: [
                  {
                    userId: 'a-1',
                    loginIdentifier: 'MAINADMIN',
                    email: null,
                    primaryAdmin: true,
                    roles: ['ADMIN', 'PRIMARY_ADMIN'],
                    accountStatus: 'ACTIVE',
                    mustChangePassword: false,
                    lastLoginAt: null,
                    createdAt: '2026-12-31T00:00:00Z',
                  },
                ],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <ThemeProvider>
        <MemoryRouter>
          <AdminAccountsPage />
        </MemoryRouter>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Read-Only View')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Create Secondary Admin/i })).not.toBeInTheDocument();
  });

  it('renders first-time college setup checklist and saves institution profile', async () => {
    let saved = false;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                userId: 'u-1',
                loginIdentifier: 'MAINADMIN',
                roles: ['ADMIN', 'PRIMARY_ADMIN'],
                accountStatus: 'ACTIVE',
                mustChangePassword: false,
                preferredPalette: 'deep-teal',
                preferredTheme: 'light',
              },
            }),
          });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { count: 0 } }) });
        }
        if (url.includes('/admin/setup/institution-profile') && method === 'PUT') {
          saved = true;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                institutionName: 'SmartCampus College',
                institutionCode: 'SCC',
                address: 'Bengaluru',
                contactEmail: 'office@scc.edu',
                contactPhone: null,
                campusTimezone: 'Asia/Kolkata',
                updatedBy: 'MAINADMIN',
                updatedAt: '2026-12-31T03:00:00Z',
              },
            }),
          });
        }
        if (url.includes('/admin/setup/status')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                institutionProfile: saved
                  ? {
                      institutionName: 'SmartCampus College',
                      institutionCode: 'SCC',
                      address: 'Bengaluru',
                      contactEmail: 'office@scc.edu',
                      contactPhone: null,
                      campusTimezone: 'Asia/Kolkata',
                      updatedBy: 'MAINADMIN',
                      updatedAt: '2026-12-31T03:00:00Z',
                    }
                  : null,
                academicYearCount: 1,
                departmentCount: 1,
                semesterCount: 1,
                sectionCount: 1,
                subjectCount: 0,
                teacherCount: 0,
                studentCount: 0,
                publishedTimetableCount: 0,
                adminCount: 1,
                primaryAdminConfigured: true,
                institutionConfigured: saved,
                academicsConfigured: true,
                facultyConfigured: false,
                studentsConfigured: false,
                timetablePublished: false,
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter>
            <AdminSetupPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/1 \/ 5 Milestones Complete/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Import Faculty/i })).toHaveAttribute('href', '/admin/import?mode=faculty');
    expect(screen.getByRole('link', { name: /Import Students/i })).toHaveAttribute('href', '/admin/import?mode=students');

    fireEvent.change(screen.getByPlaceholderText(/Enter official college name/i), {
      target: { value: 'SmartCampus College' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Institution Profile/i }));

    await waitFor(() => {
      expect(screen.getByText(/2 \/ 5 Milestones Complete/i)).toBeInTheDocument();
    });
  });
});
