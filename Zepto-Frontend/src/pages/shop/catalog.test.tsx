import { screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { cart, page, product } from '@/test/fixtures';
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

  it('adds to the cart for customers and reports errors', async () => {
    server.use(http.post(`${API}/cart/items`, () => HttpResponse.json(cart({ totalItems: 3 }))));
    const { user } = renderRoute('/', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Add Banana to cart' }));
    expect(await screen.findByText('Added to cart')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cart, 3 items' })).toBeInTheDocument();
    server.use(http.post(`${API}/cart/items`, () => problem(409, 'Only 1 left')));
    await user.click(screen.getByRole('button', { name: 'Add Banana to cart' }));
    expect(await screen.findByText('Only 1 left')).toBeInTheDocument();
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
});
