import { http } from './http';
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  User,
  Vendor,
  VendorRegisterRequest,
} from './types';

/** Sign-in, sign-up and profile endpoints. */
export const authApi = {
  login: (body: LoginRequest) => http.post<AuthResponse>('/auth/login', body),
  register: (body: RegisterRequest) => http.post<AuthResponse>('/auth/register', body),
  registerVendor: (body: VendorRegisterRequest) => http.post<Vendor>('/vendors/register', body),
  logout: () => http.post<undefined>('/auth/logout'),
  me: () => http.get<User>('/users/me'),
  updateProfile: (body: Pick<User, 'firstName' | 'lastName' | 'phone'>) =>
    http.put<User>('/users/me', body),
  changePassword: (body: { currentPassword: string; newPassword: string }) =>
    http.put<undefined>('/users/me/password', body),
  forgotPassword: (email: string) => http.post<undefined>('/auth/forgot-password', { email }),
  resetPassword: (body: { email: string; otp: string; newPassword: string }) =>
    http.post<undefined>('/auth/reset-password', body),
};
