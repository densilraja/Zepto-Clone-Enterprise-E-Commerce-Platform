import { http as mswHttp, HttpResponse } from 'msw';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  ENCRYPTED_HEADER,
  decryptPayloadString,
  encryptPayload,
  setEncryptionOverride,
} from '@/api/crypto';
import { ApiError, http } from '@/api/http';
import { useAuthStore } from '@/store/authStore';
import { server } from '@/test/server';

const TEST_KEY = 'emVwdG8tZGV2LWFlcy0yNTYtZ2NtLWtleS0zMmJ5dGU=';

describe('Frontend application sanity suite', () => {
  beforeEach(() => {
    setEncryptionOverride({ enabled: true, key: TEST_KEY });
    useAuthStore.getState().clear();
  });

  afterEach(() => {
    setEncryptionOverride(null);
    useAuthStore.getState().clear();
  });

  it('encrypts outgoing JSON requests and decrypts ApiResponse envelopes', async () => {
    let observedHeader: string | null = null;
    let decryptedRequestBody: unknown = null;

    server.use(
      mswHttp.post('/api/v1/sanity/orders', async ({ request }) => {
        observedHeader = request.headers.get(ENCRYPTED_HEADER);
        const envelope = (await request.json()) as { payload: string };
        decryptedRequestBody = await decryptPayloadString(envelope.payload, TEST_KEY);

        const encryptedResponse = await encryptPayload(
          {
            success: true,
            message: 'Order placed successfully',
            data: { id: 42, orderNumber: 'ZPT-SANITY-42' },
          },
          TEST_KEY,
        );
        return new HttpResponse(encryptedResponse, {
          status: 201,
          headers: {
            'Content-Type': 'application/json',
            [ENCRYPTED_HEADER]: 'true',
          },
        });
      }),
    );

    const order = await http.post<{ id: number; orderNumber: string }>('/sanity/orders', {
      addressId: 7,
    });

    expect(observedHeader).toBe('true');
    expect(decryptedRequestBody).toEqual({ addressId: 7 });
    expect(order).toEqual({ id: 42, orderNumber: 'ZPT-SANITY-42' });
  });

  it('decrypts encrypted ProblemDetail errors into ApiError', async () => {
    server.use(
      mswHttp.post('/api/v1/sanity/fail', async () => {
        const encryptedProblem = await encryptPayload(
          {
            status: 400,
            code: 'VALIDATION_FAILED',
            detail: 'One or more fields are invalid',
            errors: [{ field: 'email', message: 'must be a well-formed email address' }],
          },
          TEST_KEY,
        );
        return new HttpResponse(encryptedProblem, {
          status: 400,
          headers: {
            'Content-Type': 'application/problem+json',
            [ENCRYPTED_HEADER]: 'true',
          },
        });
      }),
    );

    await expect(http.post('/sanity/fail', { email: 'bad' })).rejects.toSatisfy((err: unknown) => {
      if (!(err instanceof ApiError)) return false;
      return (
        err.status === 400 &&
        err.problem.detail === 'One or more fields are invalid' &&
        err.fieldErrors.email === 'must be a well-formed email address'
      );
    });
  });

  it('decrypts refreshSession responses automatically', async () => {
    useAuthStore.getState().setSession({
      accessToken: 'expired-token',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: {
        id: 1,
        firstName: 'Asha',
        lastName: 'Rao',
        email: 'asha@zepto.local',
        phone: '9876543210',
        role: 'USER',
        enabled: true,
      },
    });

    let calls = 0;
    server.use(
      mswHttp.get('/api/v1/sanity/me', async () => {
        calls += 1;
        if (calls === 1) {
          return new HttpResponse(null, { status: 401 });
        }
        const encrypted = await encryptPayload(
          { success: true, message: 'OK', data: { ok: true } },
          TEST_KEY,
        );
        return new HttpResponse(encrypted, {
          status: 200,
          headers: { 'Content-Type': 'application/json', [ENCRYPTED_HEADER]: 'true' },
        });
      }),
      mswHttp.post('/api/v1/auth/refresh', async () => {
        const encrypted = await encryptPayload(
          {
            success: true,
            message: 'Session refreshed',
            data: {
              accessToken: 'fresh-token',
              tokenType: 'Bearer',
              expiresIn: 900,
              user: {
                id: 1,
                firstName: 'Asha',
                lastName: 'Rao',
                email: 'asha@zepto.local',
                phone: '9876543210',
                role: 'USER',
                enabled: true,
              },
            },
          },
          TEST_KEY,
        );
        return new HttpResponse(encrypted, {
          status: 200,
          headers: { 'Content-Type': 'application/json', [ENCRYPTED_HEADER]: 'true' },
        });
      }),
    );

    const res = await http.get<{ ok: boolean }>('/sanity/me');
    expect(res).toEqual({ ok: true });
    expect(useAuthStore.getState().accessToken).toBe('fresh-token');
  });
});
