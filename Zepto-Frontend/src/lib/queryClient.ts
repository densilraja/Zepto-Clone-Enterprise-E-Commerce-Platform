import { QueryClient } from '@tanstack/react-query';
import { ApiError } from '@/api/http';

/** Query defaults: no retry on client errors, which will not succeed on retry. */
export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        refetchOnWindowFocus: false,
        retry: (count, error) => !(error instanceof ApiError && error.status < 500) && count < 2,
      },
      mutations: { retry: false },
    },
  });
}
