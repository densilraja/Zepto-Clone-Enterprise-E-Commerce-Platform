import { QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { createQueryClient } from '@/lib/queryClient';
import { useSessionBootstrap } from '@/lib/session';
import { routes } from '@/routes/routes';

const router = createBrowserRouter(routes);

/** Application root. */
export default function App() {
  const [queryClient] = useState(createQueryClient);
  useSessionBootstrap();
  return (
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  );
}
