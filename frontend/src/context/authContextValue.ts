import { createContext, useContext } from 'react';
import type { UserRole, UserSession } from '../types/auth';

export interface AuthContextValue {
  user: UserSession | null;
  loading: boolean;
  login: (identifier: string, password: string) => Promise<UserSession>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<UserSession | null>;
  hasRole: (role: UserRole) => boolean;
}

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
