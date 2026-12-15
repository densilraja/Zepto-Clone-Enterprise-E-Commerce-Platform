import type { Page, Route } from '@playwright/test';

const product = {
  id: 10,
  name: 'Banana',
  price: 60,
  discountPrice: 50,
  effectivePrice: 50,
  unit: '1 dozen',
  active: true,
  categoryId: 1,
  categoryName: 'Fruits',
  images: [],
  availableQuantity: 8,
  inStock: true,
};

const user = {
  id: 1,
  firstName: 'Asha',
  lastName: 'Rao',
  email: 'asha@example.com',
  role: 'USER',
  enabled: true,
};

/** A small in-memory backend for browser tests, served through page.route. */
export async function mockApi(page: Page): Promise<void> {
  let signedIn = false;
  let quantity = 0;
  const cart = () => ({
    items: quantity
      ? [
          {
            productId: 10,
            productName: 'Banana',
            unitPrice: 50,
            quantity,
            lineTotal: 50 * quantity,
            available: true,
          },
        ]
      : [],
    totalItems: quantity,
    subtotal: 50 * quantity,
    discount: 0,
    total: 50 * quantity,
  });
  const json = (route: Route, body: unknown, status = 200) =>
    route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) });

  await page.route('**/api/v1/**', async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname.replace('/api/v1', '');
    const method = route.request().method();
    if (path === '/auth/refresh') {
      return signedIn
        ? json(route, { accessToken: 't', tokenType: 'Bearer', expiresIn: 900, user })
        : json(route, { status: 401, detail: 'No session' }, 401);
    }
    if (path === '/auth/login' && method === 'POST') {
      const body = route.request().postDataJSON() as { password: string };
      if (body.password !== 'Secret@123') {
        return json(route, { status: 401, detail: 'Invalid email or password' }, 401);
      }
      signedIn = true;
      return json(route, { accessToken: 't', tokenType: 'Bearer', expiresIn: 900, user });
    }
    if (path === '/categories') {
      return json(route, [{ id: 1, name: 'Fruits', active: true }]);
    }
    if (path === '/products') {
      const q = url.searchParams.get('q') ?? '';
      const content = q && !'banana'.includes(q.toLowerCase()) ? [] : [product];
      return json(route, {
        content,
        page: 0,
        size: 20,
        totalElements: content.length,
        totalPages: 1,
        first: true,
        last: true,
      });
    }
    if (path === '/cart' && method === 'GET') {
      return json(route, cart());
    }
    if (path === '/coupons' && method === 'GET') {
      return json(route, []);
    }
    if (path === '/addresses' && method === 'GET') {
      return json(route, []);
    }
    if (path === '/cart/items' && method === 'POST') {
      quantity += 1;
      return json(route, cart());
    }
    if (path === '/cart/items/10' && method === 'PUT') {
      quantity = (route.request().postDataJSON() as { quantity: number }).quantity;
      return json(route, cart());
    }
    return json(route, { status: 404, detail: `No mock for ${method} ${path}` }, 404);
  });
}
