import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../context/ThemeContext';
import { AuthProvider } from '../context/AuthContext';
import { ProtectedRoute } from '../components/common/ProtectedRoute';
import { LoginPage } from '../pages/auth/LoginPage';

describe('Authentication timeout and CSRF recovery safeguards', () => {
  it('terminates Verifying session and Signing in loading states when requests fail or reject', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/auth/me')) {
          return Promise.reject(new DOMException('Aborted', 'AbortError'));
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { token: 'csrf-123' } }),
          });
        }
        if (url.includes('/auth/login')) {
          return Promise.reject(new DOMException('Aborted', 'AbortError'));
        }
        return Promise.resolve({
          ok: false,
          status: 401,
          json: async () => ({ success: false, message: 'Unauthorized' }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/attendance']}>
            <Routes>
              <Route
                path="/student/attendance"
                element={
                  <ProtectedRoute allowedRoles={['STUDENT']}>
                    <div>Attendance Page</div>
                  </ProtectedRoute>
                }
              />
              <Route path="/login" element={<LoginPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    // Should exit "Verifying session..." and redirect to /login
    expect(await screen.findByText(/Sign in to SmartCampus/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/USN \/ Faculty ID \/ Admin ID/i), {
      target: { value: 'ADMIN02' },
    });
    fireEvent.change(screen.getByLabelText(/^Password$/i), {
      target: { value: 'SomePass!123' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/Request timed out/i);
    });
    expect(screen.getByRole('button', { name: /Sign In/i })).not.toBeDisabled();
  });
});
