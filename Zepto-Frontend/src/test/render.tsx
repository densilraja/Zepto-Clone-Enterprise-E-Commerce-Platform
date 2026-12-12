import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import type { UserRole } from '@/api/types';
import { routes } from '@/routes/routes';
import { useAuthStore } from '@/store/authStore';
import { auth } from './fixtures';

interface RenderOptions {
  /** Signs in as this role before rendering; omit for a guest. */
  as?: UserRole;
}

/** Renders the real route tree at a path, with a fresh query cache and optional session. */
export function renderRoute(path: string, { as }: RenderOptions = {}) {
  if (as) {
    useAuthStore.getState().setSession(auth(as));
  } else {
    useAuthStore.getState().clear();
  }
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false, staleTime: Infinity }, mutations: { retry: false } },
  });
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  const user = userEvent.setup();
  const utils = render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return { ...utils, user, router, queryClient };
}
