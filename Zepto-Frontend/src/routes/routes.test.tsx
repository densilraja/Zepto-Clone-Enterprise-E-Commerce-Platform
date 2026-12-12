import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderHook } from '@testing-library/react';
import { useSessionBootstrap } from '@/lib/session';
import { useAuthStore } from '@/store/authStore';
import { auth, emptyCart } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, server } from '@/test/server';

describe('route guards', () => {
  it('sends guests to the login page', async () => {
    const { router } = renderRoute('/orders');
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('shows the forbidden page for the wrong role', async () => {
    renderRoute('/admin', { as: 'USER' });
    expect(await screen.findByRole('heading', { name: 'No access' })).toBeInTheDocument();
  });

  it('sends signed-in users away from the login page', async () => {
    server.use(
      http.get(`${API}/vendors/me`, () => HttpResponse.json({})),
      http.get(`${API}/vendors/me/analytics/*`, () => HttpResponse.json([])),
    );
    const { router } = renderRoute('/login', { as: 'DELIVERY_PARTNER' });
    server.use(
      http.get(`${API}/deliveries/me`, () =>
        HttpResponse.json({
          content: [],
          page: 0,
          size: 20,
          totalElements: 0,
          totalPages: 0,
          first: true,
          last: true,
        }),
      ),
    );
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/partner');
    });
  });

  it('waits while the session is unknown', async () => {
    renderRoute('/orders');
    useAuthStore.setState({ status: 'unknown' });
    expect(await screen.findByText('Checking your session…')).toBeInTheDocument();
  });

  it('renders the not found page', async () => {
    renderRoute('/nope');
    expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
  });
});

describe('layout', () => {
  it('shows role navigation, the cart count and signs out', async () => {
    server.use(http.post(`${API}/auth/logout`, () => new HttpResponse(null, { status: 204 })));
    const { user, router } = renderRoute('/', { as: 'USER' });
    expect(await screen.findByRole('link', { name: 'Cart, 2 items' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'My orders' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Sign out' }));
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/login');
    });
    expect(useAuthStore.getState().user).toBeNull();
  });

  it('searches from the header on any page', async () => {
    const { user, router } = renderRoute('/orders', { as: 'USER' });
    await user.type(await screen.findByLabelText('Search products'), ' milk ');
    await user.click(screen.getByRole('button', { name: 'Search' }));
    await waitFor(() => {
      expect(router.state.location.search).toBe('?q=milk');
    });
    expect(await screen.findByRole('heading', { name: 'Results for “milk”' })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Clear filters' }));
    await waitFor(() => {
      expect(router.state.location.search).toBe('');
    });
  });

  it('gives staff a sidebar console instead of the shop header', async () => {
    renderRoute('/admin/categories', { as: 'ADMIN' });
    expect(await screen.findByText('Admin console')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Coupons' })).toBeInTheDocument();
    expect(screen.queryByLabelText('Search products')).not.toBeInTheDocument();
  });

  it('shows sign-in links to guests', async () => {
    server.use(http.get(`${API}/cart`, () => HttpResponse.json(emptyCart)));
    renderRoute('/');
    expect(await screen.findByRole('link', { name: 'Sign up' })).toBeInTheDocument();
  });
});

describe('session bootstrap', () => {
  it('restores the session from the refresh cookie', async () => {
    server.use(http.post(`${API}/auth/refresh`, () => HttpResponse.json(auth('VENDOR'))));
    useAuthStore.setState({ status: 'unknown', user: null, accessToken: null });
    renderHook(() => {
      useSessionBootstrap();
    });
    await waitFor(() => {
      expect(useAuthStore.getState().user?.role).toBe('VENDOR');
    });
  });
});
