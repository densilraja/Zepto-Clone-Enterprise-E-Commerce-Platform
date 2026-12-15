import { http as mswHttp, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { auth } from '@/test/fixtures';
import { API, problem, server } from '@/test/server';
import { useAuthStore } from '@/store/authStore';
import { ApiError, errorMessage, http, refreshSession, request, toQueryString } from './http';

describe('toQueryString', () => {
  it('skips empty values and encodes the rest', () => {
    expect(toQueryString({ q: 'milk & eggs', page: 0, empty: '', none: undefined, n: null })).toBe(
      '?q=milk+%26+eggs&page=0',
    );
  });

  it('returns an empty string when there is nothing to send', () => {
    expect(toQueryString()).toBe('');
    expect(toQueryString({ a: undefined })).toBe('');
  });
});

describe('request', () => {
  it('sends the bearer token and JSON body', async () => {
    useAuthStore.getState().setSession(auth('USER'));
    let seen: { auth: string | null; type: string | null; body: unknown } | null = null;
    server.use(
      mswHttp.post(`${API}/echo`, async ({ request: req }) => {
        seen = {
          auth: req.headers.get('Authorization'),
          type: req.headers.get('Content-Type'),
          body: await req.json(),
        };
        return HttpResponse.json({ ok: true });
      }),
    );
    await expect(http.post('/echo', { a: 1 })).resolves.toEqual({ ok: true });
    expect(seen).toEqual({ auth: 'Bearer token-USER', type: 'application/json', body: { a: 1 } });
  });

  it('returns undefined for 204 and empty bodies', async () => {
    server.use(
      mswHttp.delete(`${API}/thing`, () => new HttpResponse(null, { status: 204 })),
      mswHttp.put(`${API}/thing`, () => new HttpResponse('', { status: 200 })),
    );
    await expect(http.del('/thing')).resolves.toBeUndefined();
    await expect(http.put('/thing')).resolves.toBeUndefined();
  });

  it('sends FormData without a JSON content type', async () => {
    let type: string | null = 'unset';
    server.use(
      mswHttp.post(`${API}/upload`, ({ request: req }) => {
        type = req.headers.get('Content-Type');
        return HttpResponse.json({ id: 1 });
      }),
    );
    const form = new FormData();
    form.append('file', new Blob(['x']), 'x.png');
    await http.post('/upload', form);
    expect(type).toMatch(/^multipart\/form-data/);
  });

  it('throws ApiError with the problem details and field errors', async () => {
    server.use(
      mswHttp.post(`${API}/bad`, () =>
        problem(400, 'One or more fields are invalid', {
          errors: [{ field: 'email', message: 'must be valid' }],
        }),
      ),
    );
    const error = await http.post('/bad', {}).catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    const apiError = error as ApiError;
    expect(apiError.status).toBe(400);
    expect(apiError.message).toBe('One or more fields are invalid');
    expect(apiError.fieldErrors).toEqual({ email: 'must be valid' });
  });

  it('falls back to a generic problem when the error body is not JSON', async () => {
    server.use(mswHttp.get(`${API}/broken`, () => new HttpResponse('oops', { status: 502 })));
    const error = (await http.get('/broken').catch((e: unknown) => e)) as ApiError;
    expect(error.status).toBe(502);
    expect(error.fieldErrors).toEqual({});
    expect(error.message).toBeTruthy();
  });

  it('refreshes once on 401 and retries with the new token', async () => {
    useAuthStore.getState().setSession({ ...auth('USER'), accessToken: 'expired' });
    server.use(
      mswHttp.get(`${API}/secure`, ({ request: req }) =>
        req.headers.get('Authorization') === 'Bearer fresh'
          ? HttpResponse.json({ ok: true })
          : problem(401, 'expired'),
      ),
      mswHttp.post(`${API}/auth/refresh`, () =>
        HttpResponse.json({ ...auth('USER'), accessToken: 'fresh' }),
      ),
    );
    await expect(http.get('/secure')).resolves.toEqual({ ok: true });
    expect(useAuthStore.getState().accessToken).toBe('fresh');
  });

  it('clears the session when the refresh fails', async () => {
    useAuthStore.getState().setSession(auth('USER'));
    server.use(mswHttp.get(`${API}/secure`, () => problem(401, 'expired')));
    await expect(request('GET', '/secure')).rejects.toBeInstanceOf(ApiError);
    expect(useAuthStore.getState().status).toBe('anonymous');
  });

  it('unwraps standard ApiResponse envelopes for data and null payloads', async () => {
    server.use(
      mswHttp.get(`${API}/wrapped`, () =>
        HttpResponse.json({ success: true, message: 'Loaded', data: { id: 42 } }),
      ),
      mswHttp.delete(`${API}/wrapped`, () =>
        HttpResponse.json({ success: true, message: 'Deleted', data: null }),
      ),
    );
    await expect(http.get('/wrapped')).resolves.toEqual({ id: 42 });
    await expect(http.del('/wrapped')).resolves.toBeUndefined();
  });
});

describe('refreshSession', () => {
  it('shares one request between concurrent callers', async () => {
    let calls = 0;
    server.use(
      mswHttp.post(`${API}/auth/refresh`, () => {
        calls += 1;
        return HttpResponse.json(auth('ADMIN'));
      }),
    );
    const results = await Promise.all([refreshSession(), refreshSession()]);
    expect(results).toEqual([true, true]);
    expect(calls).toBe(1);
    expect(useAuthStore.getState().user?.role).toBe('ADMIN');
  });

  it('treats a network failure as signed out', async () => {
    server.use(mswHttp.post(`${API}/auth/refresh`, () => HttpResponse.error()));
    await expect(refreshSession()).resolves.toBe(false);
    expect(useAuthStore.getState().status).toBe('anonymous');
  });
});

describe('errorMessage', () => {
  it('prefers the error message and falls back to a generic one', () => {
    expect(errorMessage(new ApiError({ status: 409, detail: 'Taken' }))).toBe('Taken');
    expect(errorMessage(new ApiError({ status: 500 }))).toBe('Request failed with status 500');
    expect(errorMessage(new Error('Boom'))).toBe('Boom');
    expect(errorMessage('weird')).toBe('Something went wrong. Please try again.');
  });
});
