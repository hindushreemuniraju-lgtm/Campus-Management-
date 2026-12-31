import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminAccountsPage } from '../pages/admin/AdminAccountsPage';
import { ActivateAccountPage } from '../pages/auth/ActivateAccountPage';
import { LoginPage } from '../pages/auth/LoginPage';

describe('Phase 10.1 Automated Email Activation & Renewal UI', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('supports self-service Resend Activation Link on LoginPage and ActivateAccountPage', async () => {
    let resendCalls = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({ ok: false, status: 401, json: async () => ({ success: false }) });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/auth/activation/resend') && method === 'POST') {
          resendCalls++;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { message: 'If an eligible pending account exists for that ID, a new activation link has been queued.' },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>
            <LoginPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Resend Activation Link' }));
    fireEvent.change(screen.getByPlaceholderText(/FAC301/i), { target: { value: 'FAC701' } });
    fireEvent.click(screen.getByRole('button', { name: 'Send' }));
    await waitFor(() => expect(resendCalls).toBe(1));

    render(
      <MemoryRouter initialEntries={['/activate?identifier=1XX26CS001&token=TOK123']}>
        <ActivateAccountPage />
      </MemoryRouter>,
    );
    expect(screen.getByDisplayValue('1XX26CS001')).toBeInTheDocument();
    expect(screen.getByDisplayValue('TOK123')).toBeInTheDocument();
  });

  it('renders AdminAccountsPage Activations & Email Delivery tab with bulk resend and email preview', async () => {
    let bulkResent = false;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/admin/accounts/activations/summary')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: { totalAccounts: 70, activeAccounts: 10, pendingActivationAccounts: 60, expiredInvitations: 2, emailPending: 0, emailDelivered: 58, emailFailed: 2 },
            }),
          });
        }
        if (url.includes('/admin/accounts/activations/email-preview')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: [{ outboxId: 'o-1', recipientEmail: 'anitha@smartcampus.edu', subject: 'Activate your SmartCampus account', deliveryStatus: 'ACCEPTED', htmlBody: '<p>Hello Anitha</p>', createdAt: '2026-12-30T10:00:00Z' }],
            }),
          });
        }
        if (url.includes('/admin/accounts/activations/bulk-resend') && method === 'POST') {
          bulkResent = true;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { requested: 1, resent: 1, skipped: 0 } }) });
        }
        if (url.includes('/admin/accounts/activations?')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: [{ userId: 'u-701', loginIdentifier: 'FAC701', accountStatus: 'PENDING_ACTIVATION', role: 'TEACHER', tokenExpiresAt: '2027-01-06T10:00:00Z', invitationExpired: false, emailDeliveryStatus: 'ACCEPTED', emailLastError: null }],
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
      }),
    );

    render(
      <MemoryRouter>
        <AdminAccountsPage />
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Activations & Email Delivery' }));
    expect(await screen.findByText('FAC701')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('checkbox'));
    fireEvent.click(screen.getByRole('button', { name: /Bulk Resend \(1\)/i }));
    await waitFor(() => expect(bulkResent).toBe(true));

    fireEvent.click(screen.getByRole('button', { name: /Local Email Preview/i }));
    expect(await screen.findByText(/anitha@smartcampus.edu/)).toBeInTheDocument();
  });
});
