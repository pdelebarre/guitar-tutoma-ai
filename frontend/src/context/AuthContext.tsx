import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import * as api from '../services/api';
import type { LoginRequest, RegisterRequest, UserDto } from '../types';

export interface AuthState {
  /** The signed-in user, null when signed out. */
  user: UserDto | null;
  /** True until the initial session check has finished. */
  loading: boolean;
  login: (data: LoginRequest) => Promise<void>;
  register: (data: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
}

export const AuthContext = createContext<AuthState | null>(null);

/**
 * Session state for the web app. The token itself lives in an httpOnly cookie, so
 * the app learns who is signed in by asking the server (GET /api/auth/me).
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<UserDto | null>(null);
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    try {
      setUser(await api.getCurrentUser());
    } catch {
      setUser(null);
    }
  }, []);

  useEffect(() => {
    refresh().finally(() => setLoading(false));
  }, [refresh]);

  // Any 401 from the API means the session expired: forget the user and their cached data.
  useEffect(() => {
    api.onUnauthorized(() => {
      setUser(null);
      queryClient.removeQueries({ queryKey: ['me'] });
    });
    return () => api.onUnauthorized(null);
  }, [queryClient]);

  const login = useCallback(async (data: LoginRequest) => {
    await api.login(data);
    queryClient.removeQueries({ queryKey: ['me'] });
    await refresh();
  }, [queryClient, refresh]);

  const register = useCallback(async (data: RegisterRequest) => {
    await api.register(data);
    queryClient.removeQueries({ queryKey: ['me'] });
    await refresh();
  }, [queryClient, refresh]);

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } finally {
      setUser(null);
      queryClient.removeQueries({ queryKey: ['me'] });
    }
  }, [queryClient]);

  const value = useMemo(
    () => ({ user, loading, login, register, logout }),
    [user, loading, login, register, logout]
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within an AuthProvider');
  return ctx;
}
