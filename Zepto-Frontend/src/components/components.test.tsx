import { render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import App from '@/App';
import { authApi } from '@/api/auth';
import { RouteError } from '@/routes/RouteError';
import { Modal } from './Modal';
import { ProductImage } from './product/ProductImage';
import { fireEvent } from '@testing-library/react';

describe('Modal', () => {
  it('opens with showModal and closes with close when supported', () => {
    const showModal = vi.fn(function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    });
    const close = vi.fn(function (this: HTMLDialogElement) {
      this.removeAttribute('open');
    });
    HTMLDialogElement.prototype.showModal = showModal;
    HTMLDialogElement.prototype.close = close;
    const onClose = vi.fn();
    const { rerender } = render(
      <Modal title="Hello" open onClose={onClose}>
        body
      </Modal>,
    );
    expect(showModal).toHaveBeenCalled();
    expect(screen.getByRole('dialog', { name: 'Hello' })).toBeInTheDocument();
    rerender(
      <Modal title="Hello" open={false} onClose={onClose}>
        body
      </Modal>,
    );
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'showModal');
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
  });
});

describe('RouteError', () => {
  it('renders a friendly message when a route throws', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    function Boom(): never {
      throw new Error('kaput');
    }
    const router = createMemoryRouter([
      { path: '/', element: <Boom />, errorElement: <RouteError /> },
    ]);
    render(<RouterProvider router={router} />);
    expect(
      await screen.findByRole('heading', { name: 'Something went wrong' }),
    ).toBeInTheDocument();
    spy.mockRestore();
  });
});

describe('App', () => {
  it('boots, checks the session and shows the shop', async () => {
    render(<App />);
    expect(
      await screen.findByRole('heading', { name: 'Groceries delivered in minutes' }),
    ).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByRole('link', { name: 'Sign in' })).toBeInTheDocument();
    });
  });
});

describe('authApi', () => {
  it('reads the current user', async () => {
    const { server, API } = await import('@/test/server');
    const { http, HttpResponse } = await import('msw');
    server.use(http.get(`${API}/users/me`, () => HttpResponse.json({ id: 1 })));
    await expect(authApi.me()).resolves.toEqual({ id: 1 });
  });
});

describe('ProductImage', () => {
  it('falls back to category artwork when the photo fails to load', () => {
    const { container } = render(
      <ProductImage src="/broken.jpg" alt="Banana" categoryId={1} categoryName="Fruits" />,
    );
    fireEvent.error(screen.getByAltText('Banana'));
    expect(screen.queryByAltText('Banana')).not.toBeInTheDocument();
    expect(container.textContent).toBe('🍌');
  });
});
