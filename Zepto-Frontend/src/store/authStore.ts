import { create } from 'zustand';
import type { AuthResponse, User, UserRole } from '@/api/types';

/** Whether the session has been checked yet, and its outcome. */
export type AuthStatus = 'unknown' | 'authenticated' | 'anonymous';

interface AuthState {
  /** Short-lived access token. Kept in memory only, never in storage. */
  accessToken: string | null;
  user: User | null;
  status: AuthStatus;
  setSession: (auth: AuthResponse) => void;
  setUser: (user: User) => void;
  clear: () => void;
}

/** Session state. The refresh token lives in an HttpOnly cookie the browser sends itself. */
export const useAuthStore = create<AuthState>()((set) => ({
  accessToken: null,
  user: null,
  status: 'unknown',
  setSession: (auth) => {
    set({ accessToken: auth.accessToken, user: auth.user, status: 'authenticated' });
  },
  setUser: (user) => {
    set({ user });
  },
  clear: () => {
    set({ accessToken: null, user: null, status: 'anonymous' });
  },
}));

/** Landing page for each role after sign-in. */
export const HOME_BY_ROLE: Record<UserRole, string> = {
  USER: '/',
  VENDOR: '/vendor',
  ADMIN: '/admin',
  DELIVERY_PARTNER: '/partner',
};
