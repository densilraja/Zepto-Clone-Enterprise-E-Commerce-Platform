import { Navigate, Outlet, useLocation } from 'react-router';
import type { UserRole } from '@/api/types';
import { Spinner } from '@/components/ui';
import { HOME_BY_ROLE, useAuthStore } from '@/store/authStore';

/** Lets only signed-in users with one of the roles through; others go to login or 403. */
export function RequireRole({ roles }: { roles: readonly UserRole[] }) {
  const status = useAuthStore((s) => s.status);
  const user = useAuthStore((s) => s.user);
  const location = useLocation();
  if (status === 'unknown') {
    return <Spinner label="Checking your session…" />;
  }
  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (!roles.includes(user.role)) {
    return <Navigate to="/forbidden" replace />;
  }
  return <Outlet />;
}

/** Sends signed-in users away from login and sign-up pages. */
export function GuestOnly() {
  const status = useAuthStore((s) => s.status);
  const user = useAuthStore((s) => s.user);
  if (status === 'unknown') {
    return <Spinner label="Checking your session…" />;
  }
  if (user) {
    return <Navigate to={HOME_BY_ROLE[user.role]} replace />;
  }
  return <Outlet />;
}
