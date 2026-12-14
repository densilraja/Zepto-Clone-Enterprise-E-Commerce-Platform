import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { useAuthStore } from '@/store/authStore';
import { auth, vendor } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('LoginPage', () => {
  it('validates before sending', async () => {
    const { user } = renderRoute('/login');
    await user.click(await screen.findByRole('button', { name: 'Sign in' }));
    expect(await screen.findByText('Enter a valid email address')).toBeInTheDocument();
    expect(screen.getByText('Enter your password')).toBeInTheDocument();
  });

  it('signs in and lands on the role home page', async () => {
    server.use(
      http.post(`${API}/auth/login`, () => HttpResponse.json(auth('ADMIN'))),
      http.get(`${API}/admin/analytics/*`, () => HttpResponse.json([])),
    );
    const { user, router } = renderRoute('/login');
    await user.type(await screen.findByLabelText('Email'), 'admin@example.com');
    await user.type(screen.getByLabelText('Password'), 'Secret@123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/admin');
    });
    expect(useAuthStore.getState().accessToken).toBe('token-ADMIN');
  });

  it('shows the server error', async () => {
    server.use(http.post(`${API}/auth/login`, () => problem(401, 'Invalid email or password')));
    const { user } = renderRoute('/login');
    await user.type(await screen.findByLabelText('Email'), 'a@example.com');
    await user.type(screen.getByLabelText('Password'), 'wrong');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
  });
});

describe('RegisterPage', () => {
  async function fill(user: ReturnType<typeof renderRoute>['user']) {
    await user.type(await screen.findByLabelText('First name'), 'Asha');
    await user.type(screen.getByLabelText('Last name'), 'Rao');
    await user.type(screen.getByLabelText('Email'), 'asha@example.com');
    await user.type(screen.getByLabelText('Mobile number'), '9876543210');
    await user.type(screen.getByLabelText('Password'), 'Secret@123');
  }

  it('rejects a weak password locally', async () => {
    const { user } = renderRoute('/register');
    await user.type(await screen.findByLabelText('Password'), 'short');
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByText(/8-72 characters/)).toBeInTheDocument();
  });

  it('shows server field errors on the matching input', async () => {
    server.use(
      http.post(`${API}/auth/register`, () =>
        problem(400, 'Invalid', { errors: [{ field: 'email', message: 'is already registered' }] }),
      ),
    );
    const { user } = renderRoute('/register');
    await fill(user);
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByText('is already registered')).toBeInTheDocument();
  });

  it('signs the new customer in', async () => {
    server.use(
      http.post(`${API}/auth/register`, () => HttpResponse.json(auth('USER'), { status: 201 })),
    );
    const { user, router } = renderRoute('/register');
    await fill(user);
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/');
    });
    expect(useAuthStore.getState().user?.role).toBe('USER');
  });
});

describe('VendorRegisterPage', () => {
  it('submits an application and confirms it', async () => {
    let body: Record<string, unknown> = {};
    server.use(
      http.post(`${API}/vendors/register`, async ({ request }) => {
        body = (await request.json()) as Record<string, unknown>;
        return HttpResponse.json(vendor(), { status: 201 });
      }),
    );
    const { user } = renderRoute('/vendor/register');
    await user.type(await screen.findByLabelText('First name'), 'Vik');
    await user.type(screen.getByLabelText('Last name'), 'Shah');
    await user.type(screen.getByLabelText('Email'), 'vik@example.com');
    await user.type(screen.getByLabelText('Mobile number'), '9876543210');
    await user.type(screen.getByLabelText('Password'), 'Secret@123');
    await user.type(screen.getByLabelText('Shop name'), 'Fresh Mart');
    await user.type(screen.getByLabelText('GSTIN'), '29ABCDE1234F1Z5');
    await user.type(screen.getByLabelText('PAN'), 'ABCDE1234F');
    await user.selectOptions(screen.getByLabelText('Business type'), 'BAKERY');
    await user.click(screen.getByRole('button', { name: 'Submit application' }));
    expect(
      await screen.findByRole('heading', { name: 'Application received' }),
    ).toBeInTheDocument();
    expect(body).toMatchObject({ shopName: 'Fresh Mart', businessType: 'BAKERY' });
  });

  it('flags an invalid GSTIN', async () => {
    const { user } = renderRoute('/vendor/register');
    await user.type(await screen.findByLabelText('GSTIN'), 'BAD');
    await user.click(screen.getByRole('button', { name: 'Submit application' }));
    expect(await screen.findByText('Enter a valid 15-character GSTIN')).toBeInTheDocument();
  });

  it('shows a server error that matches no field', async () => {
    server.use(
      http.post(`${API}/vendors/register`, () => problem(409, 'GSTIN already registered')),
    );
    const { user } = renderRoute('/vendor/register');
    await user.type(await screen.findByLabelText('First name'), 'Vik');
    await user.type(screen.getByLabelText('Last name'), 'Shah');
    await user.type(screen.getByLabelText('Email'), 'vik@example.com');
    await user.type(screen.getByLabelText('Mobile number'), '9876543210');
    await user.type(screen.getByLabelText('Password'), 'Secret@123');
    await user.type(screen.getByLabelText('Shop name'), 'Fresh Mart');
    await user.type(screen.getByLabelText('GSTIN'), '29ABCDE1234F1Z5');
    await user.type(screen.getByLabelText('PAN'), 'ABCDE1234F');
    await user.click(screen.getByRole('button', { name: 'Submit application' }));
    expect(await screen.findByText('GSTIN already registered')).toBeInTheDocument();
  });
});

describe('ForgotPasswordPage', () => {
  it('requests an email OTP and resets the password', async () => {
    const calls: unknown[] = [];
    server.use(
      http.post(`${API}/auth/forgot-password`, async ({ request }) => {
        calls.push(await request.json());
        return new HttpResponse(null, { status: 204 });
      }),
      http.post(`${API}/auth/reset-password`, async ({ request }) => {
        const body = (await request.json()) as { otp: string };
        calls.push(body);
        return body.otp === '654321'
          ? new HttpResponse(null, { status: 204 })
          : problem(401, 'Invalid or expired verification code');
      }),
    );
    const { user } = renderRoute('/forgot-password');
    await user.type(await screen.findByLabelText('Email'), 'asha@example.com');
    await user.click(screen.getByRole('button', { name: 'Send verification code' }));

    await user.type(await screen.findByLabelText('Verification code (OTP)'), '000000');
    await user.type(screen.getByLabelText('New password'), 'NewSecret@123');
    await user.type(screen.getByLabelText('Confirm new password'), 'NewSecret@123');
    await user.click(screen.getByRole('button', { name: 'Reset password' }));
    expect(await screen.findByText('Invalid or expired verification code')).toBeInTheDocument();

    await user.clear(screen.getByLabelText('Verification code (OTP)'));
    await user.type(screen.getByLabelText('Verification code (OTP)'), '654321');
    await user.click(screen.getByRole('button', { name: 'Reset password' }));
    expect(
      await screen.findByText('Password changed. All previous sessions have been signed out.'),
    ).toBeInTheDocument();
    expect(calls[0]).toEqual({ email: 'asha@example.com' });
  });
});
