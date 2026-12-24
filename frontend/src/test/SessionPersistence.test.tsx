import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { useAuth } from '../context/authContextValue';
import { apiRequest, ensureCsrfToken, isAuthInvalidError } from '../services/apiClient';
import { AuthenticatedShell } from '../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../components/layout/roleNavItems';

function AuthProbe() {
  const { user, loading, refreshUser } = useAuth();
  return (
    <div>
      <div data-testid="auth-loading">{String(loading)}</div>
      <div data-testid="auth-user">{user ? `${user.loginIdentifier}:${user.roles.join(',')}` : 'NONE'}</div>
      <button type="button" onClick={() => void refreshUser()}>
        Refresh Session
      </button>
    </div>
  );
}

describe('Permanent Session, CSRF & Error Handling Regression', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
  });

  it('preserves authenticated session on transient 503/network failures and clears only on 401', async () => {
    let mode: 'ok' | '503' | '401' = 'ok';
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/auth/me')) {
          if (mode === 'ok') {
            return Promise.resolve({
              ok: true,
              status: 200,
              json: async () => ({
                success: true,
                data: {
                  userId: 'u-1',
                  loginIdentifier: '1SV25CS055',
                  roles: ['STUDENT'],
                  accountStatus: 'ACTIVE',
                  mustChangePassword: false,
                },
              }),
            });
          }
          if (mode === '503') {
            return Promise.resolve({
              ok: false,
              status: 503,
              json: async () => ({ code: 'SERVICE_UNAVAILABLE', message: 'Temporary outage' }),
            });
          }
          return Promise.resolve({
            ok: false,
            status: 401,
            json: async () => ({ code: 'UNAUTHORIZED', message: 'Session expired' }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: {} }),
        });
      }),
    );

    render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>
            <AuthProbe />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('1SV25CS055:STUDENT')).toBeInTheDocument();

    // Transient 503 must NOT log the student out
    mode = '503';
    screen.getByRole('button', { name: 'Refresh Session' }).click();
    await waitFor(() => {
      expect(screen.getByTestId('auth-user')).toHaveTextContent('1SV25CS055:STUDENT');
    });

    // Confirmed 401 MUST clear session
    mode = '401';
    screen.getByRole('button', { name: 'Refresh Session' }).click();
    await waitFor(() => {
      expect(screen.getByTestId('auth-user')).toHaveTextContent('NONE');
    });
  });

  it('deduplicates concurrent CSRF refreshes and only retries 403 when code is CSRF_INVALID', async () => {
    let csrfCalls = 0;
    let postCalls = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.includes('/auth/csrf')) {
          csrfCalls += 1;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { token: `tok-${csrfCalls}` } }),
          });
        }
        if (url.includes('/role-forbidden')) {
          postCalls += 1;
          return Promise.resolve({
            ok: false,
            status: 403,
            json: async () => ({ code: 'FORBIDDEN', message: 'Access denied for your current role' }),
          });
        }
        if (url.includes('/csrf-expired')) {
          postCalls += 1;
          const token = (init?.headers as Headers)?.get?.('X-XSRF-TOKEN');
          if (postCalls === 1 || token === 'tok-1') {
            return Promise.resolve({
              ok: false,
              status: 403,
              json: async () => ({ code: 'CSRF_INVALID', message: 'Invalid CSRF' }),
            });
          }
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { saved: true } }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    // Concurrent ensureCsrfToken calls share one /auth/csrf request
    const [t1, t2] = await Promise.all([ensureCsrfToken(true), ensureCsrfToken(true)]);
    expect(t1).toBe('tok-1');
    expect(t2).toBe('tok-1');
    expect(csrfCalls).toBe(1);

    // Role-based 403 FORBIDDEN must NOT retry blindly
    postCalls = 0;
    await expect(apiRequest('/role-forbidden', { method: 'POST', body: '{}' })).rejects.toThrow(
      'Access denied for your current role',
    );
    expect(postCalls).toBe(1);

    // CSRF_INVALID 403 refreshes CSRF once and retries cleanly
    postCalls = 0;
    const res = await apiRequest<{ saved: boolean }>('/csrf-expired', { method: 'POST', body: '{}' });
    expect(res.saved).toBe(true);
    expect(postCalls).toBe(2);
    expect(isAuthInvalidError(new Error('other'))).toBe(false);
  });

  it('stops notification polling when user logs out', async () => {
    let unreadCalls = 0;
    let authed = true;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: authed,
            status: authed ? 200 : 401,
            json: async () =>
              authed
                ? {
                    success: true,
                    data: {
                      userId: 'u-1',
                      loginIdentifier: 'FAC01',
                      roles: ['TEACHER'],
                      accountStatus: 'ACTIVE',
                      mustChangePassword: false,
                    },
                  }
                : { code: 'UNAUTHORIZED', message: 'Expired' },
          });
        }
        if (url.includes('/notifications/unread-count')) {
          unreadCalls += 1;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { unreadCount: 2 } }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>
            <AuthenticatedShell roleTitle="Teacher Portal" userTitle="FAC01" navItems={STUDENT_NAV_ITEMS}>
              <div>Shell Content</div>
            </AuthenticatedShell>
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    await waitFor(() => expect(unreadCalls).toBeGreaterThanOrEqual(1));
    const countBeforeLogout = unreadCalls;
    authed = false;
    window.dispatchEvent(new CustomEvent('smartcampus:session-expired'));
    await new Promise((r) => setTimeout(r, 50));
    expect(unreadCalls).toBe(countBeforeLogout);
  });
});
