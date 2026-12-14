import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { address, cart, delivery, emptyCart, order, page, payment } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

/** Installs a fake Razorpay that immediately succeeds or is dismissed. */
function fakeRazorpay(outcome: 'paid' | 'dismissed') {
  window.Razorpay = vi.fn(function (
    this: unknown,
    o: { handler: (r: Record<string, string>) => void; modal: { ondismiss: () => void } },
  ) {
    return {
      open: () => {
        if (outcome === 'paid') {
          o.handler({
            razorpay_order_id: 'order_abc',
            razorpay_payment_id: 'pay_1',
            razorpay_signature: 'sig',
          });
        } else {
          o.modal.ondismiss();
        }
      },
    };
  }) as unknown as typeof window.Razorpay;
}

afterEach(() => {
  delete window.Razorpay;
});

describe('CheckoutPage', () => {
  it('places the order with an idempotency key, pays and opens the order', async () => {
    fakeRazorpay('paid');
    let key: string | null = null;
    let verified = false;
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([address])),
      http.post(`${API}/orders`, ({ request }) => {
        key = request.headers.get('Idempotency-Key');
        return HttpResponse.json(order(), { status: 201 });
      }),
      http.post(`${API}/payments`, () => HttpResponse.json(payment(), { status: 201 })),
      http.post(`${API}/payments/verify`, () => {
        verified = true;
        return HttpResponse.json(payment({ status: 'SUCCESS' }));
      }),
      http.get(`${API}/orders/100`, () => HttpResponse.json(order({ status: 'PAYMENT_SUCCESS' }))),
    );
    const { user, router } = renderRoute('/checkout', { as: 'USER' });
    expect(await screen.findByRole('radio')).toBeChecked();
    await user.click(screen.getByRole('button', { name: 'Place order and pay' }));
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/orders/100');
    });
    expect(key).toMatch(/^[0-9a-f-]{36}$/);
    expect(verified).toBe(true);
  });

  it('asks for an address when there is none and shows order errors', async () => {
    let saved: (typeof address)[] = [];
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json(saved)),
      http.post(`${API}/addresses`, async ({ request }) => {
        const body = (await request.json()) as Record<string, unknown>;
        saved = [{ ...address, ...body, id: 6 }];
        return HttpResponse.json(saved[0], { status: 201 });
      }),
      http.post(`${API}/orders`, () => problem(409, 'Banana is out of stock')),
    );
    const { user } = renderRoute('/checkout', { as: 'USER' });
    await user.type(await screen.findByLabelText('Full name'), 'Asha Rao');
    await user.type(screen.getByLabelText('Phone'), '9876543210');
    await user.type(screen.getByLabelText('House / flat'), '12B');
    await user.type(screen.getByLabelText('Street'), 'MG Road');
    await user.type(screen.getByLabelText('City'), 'Bengaluru');
    await user.type(screen.getByLabelText('State'), 'Karnataka');
    await user.type(screen.getByLabelText('PIN code'), '012345');
    await user.click(screen.getByRole('button', { name: 'Save address' }));
    expect(await screen.findByText('Enter a 6-digit PIN code')).toBeInTheDocument();
    await user.clear(screen.getByLabelText('PIN code'));
    await user.type(screen.getByLabelText('PIN code'), '560001');
    await user.click(screen.getByRole('button', { name: 'Save address' }));
    expect(await screen.findByRole('radio')).toBeChecked();
    await user.click(screen.getByRole('button', { name: 'Place order and pay' }));
    expect(await screen.findByText('Banana is out of stock')).toBeInTheDocument();
  });

  it('offers to add another address and shows a coupon in the summary', async () => {
    server.use(
      http.get(`${API}/addresses`, () =>
        HttpResponse.json([
          address,
          { ...address, id: 8, defaultAddress: false, fullName: 'Office' },
        ]),
      ),
      http.get(`${API}/cart`, () =>
        HttpResponse.json(cart({ couponCode: 'SAVE10', discount: 10, total: 90 })),
      ),
    );
    const { user } = renderRoute('/checkout', { as: 'USER' });
    expect(await screen.findByText('Coupon SAVE10')).toBeInTheDocument();
    await user.click(screen.getAllByRole('radio')[1]!);
    expect(screen.getAllByRole('radio')[1]).toBeChecked();
    await user.click(screen.getByRole('button', { name: 'Add a new address' }));
    await user.click(await screen.findByRole('button', { name: 'Cancel' }));
    expect(screen.getByRole('button', { name: 'Add a new address' })).toBeInTheDocument();
  });

  it('shows an empty state when the cart is empty', async () => {
    server.use(
      http.get(`${API}/cart`, () => HttpResponse.json(emptyCart)),
      http.get(`${API}/addresses`, () => HttpResponse.json([])),
    );
    renderRoute('/checkout', { as: 'USER' });
    expect(await screen.findByText('Nothing to check out')).toBeInTheDocument();
  });
});

describe('OrdersPage', () => {
  it('lists orders and links to each', async () => {
    server.use(http.get(`${API}/orders`, () => HttpResponse.json(page([order()]))));
    renderRoute('/orders', { as: 'USER' });
    expect(await screen.findByRole('link', { name: 'Order 01HZX' })).toHaveAttribute(
      'href',
      '/orders/100',
    );
    expect(screen.getByText('Pending payment')).toBeInTheDocument();
  });

  it('shows an empty state', async () => {
    server.use(http.get(`${API}/orders`, () => HttpResponse.json(page([]))));
    renderRoute('/orders', { as: 'USER' });
    expect(await screen.findByText('No orders yet')).toBeInTheDocument();
  });
});

describe('OrderDetailPage', () => {
  it('pays a pending order; a dismissed window leaves it pending', async () => {
    fakeRazorpay('dismissed');
    server.use(
      http.get(`${API}/orders/100`, () => HttpResponse.json(order())),
      http.post(`${API}/payments`, () => HttpResponse.json(payment())),
    );
    const { user } = renderRoute('/orders/100', { as: 'USER' });
    expect(await screen.findByText(/or the order is cancelled automatically/)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Pay now' }));
    await waitFor(() => {
      expect(window.Razorpay).toHaveBeenCalled();
    });
  });

  it('shows payment failures', async () => {
    server.use(
      http.get(`${API}/orders/100`, () => HttpResponse.json(order())),
      http.post(`${API}/payments`, () => problem(502, 'Payment gateway unavailable')),
    );
    const { user } = renderRoute('/orders/100', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Pay now' }));
    expect(await screen.findByText('Payment gateway unavailable')).toBeInTheDocument();
  });

  it('treats an already paid payment as done', async () => {
    server.use(
      http.get(`${API}/orders/100`, () => HttpResponse.json(order())),
      http.post(`${API}/payments`, () => HttpResponse.json(payment({ status: 'SUCCESS' }))),
    );
    const { user } = renderRoute('/orders/100', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Pay now' }));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Pay now' })).toBeEnabled();
    });
  });

  it('cancels an order', async () => {
    server.use(
      http.get(`${API}/orders/100`, () => HttpResponse.json(order({ status: 'CONFIRMED' }))),
      http.post(`${API}/orders/100/cancel`, () =>
        HttpResponse.json(
          order({ status: 'CANCELLED', cancellationReason: 'Cancelled by customer' }),
        ),
      ),
    );
    const { user } = renderRoute('/orders/100', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Cancel order' }));
    expect(await screen.findByText('Cancelled: Cancelled by customer')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cancel order' })).not.toBeInTheDocument();
  });

  it('shows cancel errors', async () => {
    server.use(
      http.get(`${API}/orders/100`, () => HttpResponse.json(order({ status: 'CONFIRMED' }))),
      http.post(`${API}/orders/100/cancel`, () => problem(409, 'Too late to cancel')),
    );
    const { user } = renderRoute('/orders/100', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Cancel order' }));
    expect(await screen.findByText('Too late to cancel')).toBeInTheDocument();
  });

  it('shows delivery tracking with a discount line', async () => {
    server.use(
      http.get(`${API}/orders/100`, () =>
        HttpResponse.json(
          order({
            status: 'OUT_FOR_DELIVERY',
            discountAmount: 10,
            couponCode: 'SAVE10',
            totalAmount: 90,
          }),
        ),
      ),
      http.get(`${API}/orders/100/tracking`, () =>
        HttpResponse.json(
          delivery({
            status: 'PICKED_UP',
            events: [
              { status: 'PICKED_UP', note: 'On the way', recordedAt: '2026-12-01T11:10:00Z' },
            ],
          }),
        ),
      ),
    );
    renderRoute('/orders/100', { as: 'USER' });
    expect(await screen.findByText(/Ravi K/)).toBeInTheDocument();
    expect(screen.getByText(/On the way/)).toBeInTheDocument();
    expect(screen.getByText('Discount (SAVE10)')).toBeInTheDocument();
  });

  it('shows not found for a non-numeric order id', async () => {
    renderRoute('/orders/not-a-number', { as: 'USER' });
    expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
  });
});
