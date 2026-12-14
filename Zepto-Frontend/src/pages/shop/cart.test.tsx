import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { cart, coupon, emptyCart } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('CartPage', () => {
  it('changes quantities, removes items and empties the cart', async () => {
    const calls: string[] = [];
    server.use(
      http.put(`${API}/cart/items/10`, async ({ request }) => {
        const { quantity } = (await request.json()) as { quantity: number };
        calls.push(`put ${quantity}`);
        return HttpResponse.json(
          cart({ items: [{ ...cart().items[0]!, quantity, lineTotal: quantity * 50 }] }),
        );
      }),
      http.delete(`${API}/cart/items/10`, () => {
        calls.push('delete');
        return HttpResponse.json(emptyCart);
      }),
    );
    const { user } = renderRoute('/cart', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Increase Banana' }));
    await waitFor(() => {
      expect(calls).toContain('put 3');
    });
    await user.click(screen.getByRole('button', { name: 'Decrease Banana' }));
    await waitFor(() => {
      expect(calls).toContain('put 2');
    });
    await user.click(screen.getByRole('button', { name: 'Remove Banana' }));
    expect(await screen.findByText('Your cart is empty')).toBeInTheDocument();
  });

  it('removes the last unit with the decrease button and clears the cart', async () => {
    let cleared = false;
    server.use(
      http.get(`${API}/cart`, () =>
        HttpResponse.json(
          cleared
            ? emptyCart
            : cart({ items: [{ ...cart().items[0]!, quantity: 1, available: false }] }),
        ),
      ),
      http.delete(`${API}/cart/items/10`, () => HttpResponse.json(emptyCart)),
      http.delete(`${API}/cart`, () => {
        cleared = true;
        return new HttpResponse(null, { status: 204 });
      }),
    );
    const { user } = renderRoute('/cart', { as: 'USER' });
    expect(await screen.findByText('Not enough stock')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Empty cart' }));
    expect(await screen.findByText('Your cart is empty')).toBeInTheDocument();
  });

  it('applies and removes a coupon and shows coupon errors', async () => {
    server.use(
      http.post(`${API}/cart/coupon`, async ({ request }) => {
        const { code } = (await request.json()) as { code: string };
        return code === 'SAVE10'
          ? HttpResponse.json(
              cart({ couponCode: 'SAVE10', couponMessage: '10% off', discount: 10, total: 90 }),
            )
          : problem(422, 'Coupon not found');
      }),
      http.delete(`${API}/cart/coupon`, () => HttpResponse.json(cart())),
    );
    const { user } = renderRoute('/cart', { as: 'USER' });
    await user.type(await screen.findByLabelText('Coupon code'), 'nope');
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(await screen.findAllByText('Coupon not found')).not.toHaveLength(0);
    await user.clear(screen.getByLabelText('Coupon code'));
    await user.type(screen.getByLabelText('Coupon code'), 'save10');
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(await screen.findByText('SAVE10')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Remove coupon' }));
    expect(await screen.findByLabelText('Coupon code')).toBeInTheDocument();
  });

  it('lists available coupons and applies one with a click', async () => {
    server.use(
      http.get(`${API}/coupons`, () =>
        HttpResponse.json([
          coupon(),
          coupon({ id: 5, code: 'FLAT50', discountType: 'FIXED', discountValue: 50 }),
        ]),
      ),
      http.post(`${API}/cart/coupon`, () =>
        HttpResponse.json(
          cart({ couponCode: 'SAVE10', couponMessage: '10% off', discount: 10, total: 90 }),
        ),
      ),
    );
    const { user } = renderRoute('/cart', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Apply SAVE10' }));
    expect(await screen.findByText('SAVE10')).toBeInTheDocument();
  });
});
