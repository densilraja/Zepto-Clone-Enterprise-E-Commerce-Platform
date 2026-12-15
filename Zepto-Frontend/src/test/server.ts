import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { cart, category, page, product } from './fixtures';

/** Base URL that relative /api/v1 requests resolve to under jsdom. */
export const API = 'http://localhost:3000/api/v1';

/** Default handlers; tests override what they need with server.use(). */
export const handlers = [
  http.post(`${API}/auth/refresh`, () => HttpResponse.json({ status: 401 }, { status: 401 })),
  http.get(`${API}/categories`, () => HttpResponse.json([category])),
  http.get(`${API}/products`, () => HttpResponse.json(page([product()]))),
  http.get(`${API}/cart`, () => HttpResponse.json(cart())),
  http.get(`${API}/coupons`, () => HttpResponse.json([])),
  http.get(`${API}/addresses`, () => HttpResponse.json([])),
  http.get(
    `${API}/orders/:id/events`,
    () => new HttpResponse('', { headers: { 'Content-Type': 'text/event-stream' } }),
  ),
];

export const server = setupServer(...handlers);

/** A problem-details error response. */
export function problem(status: number, detail: string, extra: Record<string, unknown> = {}) {
  return HttpResponse.json(
    { status, title: 'Error', detail, ...extra },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  );
}
