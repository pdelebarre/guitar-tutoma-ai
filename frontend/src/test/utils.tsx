import type { ReactElement, ReactNode } from 'react';
import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { vi } from 'vitest';
import { AuthContext } from '../context/AuthContext';
import type { AuthState } from '../context/AuthContext';
import type { UserDto } from '../types';

export const testUser: UserDto = {
  id: 1,
  username: 'tester',
  email: 'tester@example.com',
  displayName: 'Tester',
  createdAt: '2024-01-01T00:00:00Z',
};

interface Options {
  /** Signed-in user; null (the default) renders as signed out. */
  user?: UserDto | null;
  route?: string;
}

/** Renders with the router, a fresh query client (no retries) and a fixed auth state. */
export function renderWithProviders(ui: ReactElement, { user = null, route = '/' }: Options = {}) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: Infinity }, mutations: { retry: false } },
  });
  const auth: AuthState = {
    user,
    loading: false,
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
  };
  function Wrapper({ children }: { children: ReactNode }) {
    return (
      <MemoryRouter initialEntries={[route]}>
        <QueryClientProvider client={queryClient}>
          <AuthContext.Provider value={auth}>{children}</AuthContext.Provider>
        </QueryClientProvider>
      </MemoryRouter>
    );
  }
  return { ...render(ui, { wrapper: Wrapper }), queryClient, auth };
}
