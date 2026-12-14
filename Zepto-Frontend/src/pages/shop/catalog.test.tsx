import { screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { cart, emptyCart, page, product } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('HomePage', () => {
  it('lists products with prices and searches by text and category', async () => {
    const queries: string[] = [];
    server.use(
      http.get(`${API}/products`, ({ request }) => {
        queries.push(new URL(request.url).search);
        return HttpResponse.json(page([product()], { totalPages: 2, last: false }));
      }),
    );
    const { user } = renderRoute('/');
    expect(await screen.findByRole('heading', { name: 'Banana' })).toBeInTheDocument();
    await user.type(screen.getByLabelText('Search products'), 'milk');
    await user.click(screen.getByRole('button', { name: 'Search' }));
    await user.click(await screen.findByRole('button', { name: 'Fruits' }));
    await user.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() => {
      expect(
        queries.some(
          (q) => q.includes('q=milk') && q.includes('categoryId=1') && q.includes('page=1'),
        ),
      ).toBe(true);
    });
    await user.click(screen.getByRole('button', { name: 'All' }));
    expect(screen.getByRole('button', { name: 'All' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('shows an empty state', async () => {
    server.use(http.get(`${API}/products`, () => HttpResponse.json(page([]))));
    renderRoute('/');
    expect(await screen.findByText('No products found')).toBeInTheDocument();
  });

  it('shows an error with retry', async () => {
    server.use(http.get(`${API}/products`, () => problem(503, 'Catalogue unavailable')));
    const { user } = renderRoute('/');
    expect(await screen.findByText('Catalogue unavailable')).toBeInTheDocument();
    server.use(http.get(`${API}/products`, () => HttpResponse.json(page([product()]))));
    await user.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('heading', { name: 'Banana' })).toBeInTheDocument();
  });

  it('sends guests to sign in when adding to the cart', async () => {
    const { user, router } = renderRoute('/');
    await user.click(await screen.findByRole('button', { name: 'Add Banana to cart' }));
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/login');
    });
  });

  it('adds to the cart for customers, then shows the quantity in the cart', async () => {
    server.use(
      http.get(`${API}/cart`, () => HttpResponse.json(emptyCart)),
      http.post(`${API}/cart/items`, () =>
        HttpResponse.json(cart({ items: [{ ...cart().items[0]!, quantity: 1 }], totalItems: 1 })),
      ),
    );
    const { user } = renderRoute('/', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Add Banana to cart' }));
    expect(await screen.findByText('Added to cart')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cart, 1 items' })).toBeInTheDocument();
    expect(screen.getByRole('group', { name: 'Banana in cart' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Add Banana to cart' })).not.toBeInTheDocument();
    await waitFor(
      () => {
        expect(screen.queryByText('Added to cart')).not.toBeInTheDocument();
      },
      { timeout: 4000 },
    );
  });

  it('reports errors when adding to the cart', async () => {
    server.use(
      http.get(`${API}/cart`, () => HttpResponse.json(emptyCart)),
      http.post(`${API}/cart/items`, () => problem(409, 'Only 1 left')),
    );
    const { user } = renderRoute('/', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Add Banana to cart' }));
    expect(await screen.findByText('Only 1 left')).toBeInTheDocument();
  });

  it('shows the cart quantity for products already in the cart and changes it', async () => {
    const quantities: number[] = [];
    let removed = false;
    server.use(
      http.put(`${API}/cart/items/10`, async ({ request }) => {
        const { quantity } = (await request.json()) as { quantity: number };
        quantities.push(quantity);
        return HttpResponse.json(
          cart({ items: [{ ...cart().items[0]!, quantity }], totalItems: quantity }),
        );
      }),
      http.delete(`${API}/cart/items/10`, () => {
        removed = true;
        return HttpResponse.json(emptyCart);
      }),
    );
    const { user } = renderRoute('/', { as: 'USER' });
    const stepper = await screen.findByRole('group', { name: 'Banana in cart' });
    expect(within(stepper).getByText('2')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Add Banana to cart' })).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Add one more Banana' }));
    expect(await within(stepper).findByText('3')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Remove one Banana' }));
    await user.click(await screen.findByRole('button', { name: 'Remove one Banana' }));
    expect(await within(stepper).findByText('1')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Remove Banana from cart' }));
    expect(await screen.findByRole('button', { name: 'Add Banana to cart' })).toBeInTheDocument();
    expect(quantities).toEqual([3, 2, 1]);
    expect(removed).toBe(true);
  });

  it('stops staff accounts from shopping and hides out of stock buttons', async () => {
    server.use(
      http.get(`${API}/products`, () =>
        HttpResponse.json(
          page([
            product(),
            product({
              id: 11,
              name: 'Apple',
              inStock: false,
              images: [],
              discountPrice: undefined,
              effectivePrice: 60,
            }),
          ]),
        ),
      ),
    );
    const { user } = renderRoute('/', { as: 'ADMIN' });
    const apple = (await screen.findByRole('heading', { name: 'Apple' })).closest('article');
    expect(within(apple!).getByText('Out of stock')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Add Banana to cart' }));
    expect(await screen.findByText('Only customer accounts can shop.')).toBeInTheDocument();
  });
});

describe('ProductPage', () => {
  it('shows product details', async () => {
    server.use(http.get(`${API}/products/10`, () => HttpResponse.json(product())));
    renderRoute('/products/10');
    expect(await screen.findByRole('heading', { name: 'Banana' })).toBeInTheDocument();
    expect(screen.getByText('8 in stock')).toBeInTheDocument();
    expect(screen.getByAltText('Banana (1 of 1)')).toBeInTheDocument();
  });

  it('handles a product without images or stock', async () => {
    server.use(
      http.get(`${API}/products/10`, () =>
        HttpResponse.json(
          product({
            images: [],
            inStock: false,
            availableQuantity: 0,
            brand: undefined,
            description: undefined,
          }),
        ),
      ),
    );
    renderRoute('/products/10');
    expect(await screen.findAllByText('Out of stock')).not.toHaveLength(0);
  });

  it('shows not found for a non-numeric product id', async () => {
    renderRoute('/products/abc');
    expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
  });
});
