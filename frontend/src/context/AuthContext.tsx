import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { AuthContext, type AuthContextValue } from './authContextValue';
import { apiRequest, ensureCsrfToken, isAuthInvalidError } from '../services/apiClient';
import { PALETTES, useTheme, type PaletteId, type ThemeMode } from './themeContextValue';
import type { UserRole, UserSession } from '../types/auth';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSession | null>(null);
  const [loading, setLoading] = useState(true);
  const { setPalette, setTheme } = useTheme();

  const applyUserPreferences = useCallback(
    (session: UserSession) => {
      if (PALETTES.some((p) => p.id === session.preferredPalette)) {
        setPalette(session.preferredPalette as PaletteId);
      }
      if (
        session.preferredTheme === 'light' ||
        session.preferredTheme === 'dark' ||
        session.preferredTheme === 'system'
      ) {
        setTheme(session.preferredTheme as ThemeMode);
      }
    },
    [setPalette, setTheme],
  );

  const refreshUser = useCallback(async (): Promise<UserSession | null> => {
    try {
      const session = await apiRequest<UserSession>('/auth/me');
      if (!session || !Array.isArray(session.roles)) {
        setUser(null);
        return null;
      }
      setUser(session);
      applyUserPreferences(session);
      return session;
    } catch (err) {
      // Only clear authenticated user state when the backend confirms 401 Unauthorized.
      // Transient 5xx, 429, 403, or network/timeout errors must not force a logout.
      if (isAuthInvalidError(err)) {
        setUser(null);
        return null;
      }
      return null;
    } finally {
      setLoading(false);
    }
  }, [applyUserPreferences]);

  useEffect(() => {
    const onSessionExpired = () => {
      setUser(null);
    };
    const onForbiddenCheck = () => {
      void refreshUser();
    };
    window.addEventListener('smartcampus:session-expired', onSessionExpired);
    window.addEventListener('smartcampus:forbidden-check', onForbiddenCheck);

    let channel: BroadcastChannel | null = null;
    if (typeof BroadcastChannel !== 'undefined') {
      channel = new BroadcastChannel('smartcampus-auth');
      channel.onmessage = (event: MessageEvent<{ type?: string; loginIdentifier?: string }>) => {
        if (event.data?.type === 'LOGGED_OUT') {
          setUser(null);
        } else if (event.data?.type === 'AUTH_CHANGED') {
          void refreshUser();
        }
      };
    }

    return () => {
      window.removeEventListener('smartcampus:session-expired', onSessionExpired);
      window.removeEventListener('smartcampus:forbidden-check', onForbiddenCheck);
      channel?.close();
    };
  }, [refreshUser]);

  useEffect(() => {
    let active = true;
    const safetyTimer = window.setTimeout(() => {
      if (active) {
        setLoading(false);
      }
    }, 15000);

    void refreshUser().finally(() => {
      window.clearTimeout(safetyTimer);
    });

    return () => {
      active = false;
      window.clearTimeout(safetyTimer);
    };
  }, [refreshUser]);

  const login = useCallback(
    async (identifier: string, password: string): Promise<UserSession> => {
      const session = await apiRequest<UserSession>('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ identifier, password }),
      });
      setUser(session);
      applyUserPreferences(session);
      if (typeof BroadcastChannel !== 'undefined') {
        const ch = new BroadcastChannel('smartcampus-auth');
        ch.postMessage({ type: 'AUTH_CHANGED', loginIdentifier: session.loginIdentifier });
        ch.close();
      }
      // Sync CSRF cookie after login session/CSRF rotation so the next mutation never uses a stale token.
      void ensureCsrfToken(true).catch(() => {});
      return session;
    },
    [applyUserPreferences],
  );

  const logout = useCallback(async () => {
    try {
      await apiRequest('/auth/logout', { method: 'POST' });
    } finally {
      setUser(null);
      if (typeof BroadcastChannel !== 'undefined') {
        const ch = new BroadcastChannel('smartcampus-auth');
        ch.postMessage({ type: 'LOGGED_OUT' });
        ch.close();
      }
      void ensureCsrfToken(true).catch(() => {});
    }
  }, []);

  const hasRole = useCallback(
    (role: UserRole) => Boolean(user?.roles.includes(role)),
    [user],
  );

  const value = useMemo<AuthContextValue>(
    () => ({ user, loading, login, logout, refreshUser, hasRole }),
    [user, loading, login, logout, refreshUser, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
