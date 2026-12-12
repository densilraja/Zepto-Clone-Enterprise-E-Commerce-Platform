import { useEffect } from 'react';
import { refreshSession } from '@/api/http';
import { useAuthStore } from '@/store/authStore';

/** Restores the session from the refresh cookie once, on first load. */
export function useSessionBootstrap(): void {
  const status = useAuthStore((s) => s.status);
  useEffect(() => {
    if (status === 'unknown') {
      void refreshSession();
    }
  }, [status]);
}
