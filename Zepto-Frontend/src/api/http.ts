import {
  ENCRYPTED_HEADER,
  KEY_ID_HEADER,
  decryptPayloadString,
  encryptPayload,
  getEncryptionKeyId,
  isEncryptedEnvelope,
  isEncryptionEnabled,
} from './crypto';
import type { AuthResponse, FieldErrorDetail, Problem } from './types';
import { useAuthStore } from '@/store/authStore';

/** Base path of the backend API; the dev server and nginx proxy it to the backend. */
export const API_BASE = '/api/v1';

/** An error response from the API, carrying the problem details the backend sent. */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem;

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? `Request failed with status ${problem.status}`);
    this.name = 'ApiError';
    this.status = problem.status;
    this.problem = problem;
  }

  /** Field errors from a 400 validation problem, keyed by field name. */
  get fieldErrors(): Record<string, string> {
    const result: Record<string, string> = {};
    (this.problem.errors ?? []).forEach((e: FieldErrorDetail) => {
      result[e.field] = e.message;
    });
    return result;
  }
}

/** Turns any thrown value into a message that is safe to show. */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return 'Something went wrong. Please try again.';
}

type QueryValue = string | number | boolean | undefined | null;

export interface RequestOptions {
  body?: unknown;
  query?: Record<string, QueryValue>;
  headers?: Record<string, string>;
  /** Internal: whether a 401 may trigger one silent refresh and retry. */
  retry?: boolean;
}

/** Builds a query string, skipping empty values. */
export function toQueryString(query?: Record<string, QueryValue>): string {
  if (!query) {
    return '';
  }
  const params = new URLSearchParams();
  Object.entries(query).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      params.append(key, String(value));
    }
  });
  const text = params.toString();
  return text ? `?${text}` : '';
}

/** Absolute URL of an API path, resolved against the page origin. */
export function apiUrl(path: string): string {
  return new URL(`${API_BASE}${path}`, window.location.origin).toString();
}

/** Unwraps the backend's `{ success, message, data }` envelope when present. */
function unwrapApiResponse(raw: unknown): unknown {
  if (
    typeof raw === 'object' &&
    raw !== null &&
    'success' in raw &&
    typeof raw.success === 'boolean' &&
    'message' in raw &&
    'data' in raw
  ) {
    return raw.data === null ? undefined : raw.data;
  }
  return raw;
}

/** Decodes a JSON response body, decrypting AES-256-GCM envelopes when present. */
async function parseJsonResponse(res: Response): Promise<unknown> {
  const text = await res.text();
  if (!text) {
    return undefined;
  }
  const parsed: unknown = JSON.parse(text);
  const headerMarked = res.headers.get(ENCRYPTED_HEADER)?.toLowerCase() === 'true';
  if ((headerMarked || isEncryptionEnabled()) && isEncryptedEnvelope(parsed)) {
    return decryptPayloadString(parsed.payload);
  }
  return parsed;
}

let refreshInFlight: Promise<boolean> | null = null;

/**
 * Exchanges the refresh cookie for a new access token. Concurrent callers share one request,
 * because the backend rotates the refresh token and a second use would be treated as reuse.
 */
export function refreshSession(): Promise<boolean> {
  refreshInFlight ??= (async () => {
    try {
      const res = await fetch(apiUrl('/auth/refresh'), {
        method: 'POST',
        credentials: 'same-origin',
      });
      if (!res.ok) {
        useAuthStore.getState().clear();
        return false;
      }
      const parsed = await parseJsonResponse(res);
      useAuthStore.getState().setSession(unwrapApiResponse(parsed) as AuthResponse);
      return true;
    } catch {
      useAuthStore.getState().clear();
      return false;
    } finally {
      refreshInFlight = null;
    }
  })();
  return refreshInFlight;
}

/** Reads a problem body, falling back to a generic one when the body is not JSON. */
async function readProblem(res: Response): Promise<Problem> {
  try {
    const body = (await parseJsonResponse(res)) as Partial<Problem> | undefined;
    return { ...(body ?? {}), status: res.status };
  } catch {
    return { status: res.status, title: res.statusText || 'Request failed' };
  }
}

/** Sends a request to the API and parses the JSON response. */
export async function request<T>(
  method: string,
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const { body, query, headers = {}, retry = true } = options;
  const token = useAuthStore.getState().accessToken;
  const finalHeaders: Record<string, string> = { Accept: 'application/json', ...headers };
  if (token) {
    finalHeaders.Authorization = `Bearer ${token}`;
  }
  let payload: BodyInit | undefined;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    finalHeaders['Content-Type'] = 'application/json';
    if (isEncryptionEnabled()) {
      finalHeaders[ENCRYPTED_HEADER] = 'true';
      finalHeaders[KEY_ID_HEADER] = getEncryptionKeyId();
      payload = await encryptPayload(body);
    } else {
      payload = JSON.stringify(body);
    }
  }
  const res = await fetch(apiUrl(`${path}${toQueryString(query)}`), {
    method,
    headers: finalHeaders,
    body: payload,
    credentials: 'same-origin',
  });
  if (res.status === 401 && retry && token && !path.startsWith('/auth/')) {
    if (await refreshSession()) {
      return request<T>(method, path, { ...options, retry: false });
    }
  }
  if (!res.ok) {
    throw new ApiError(await readProblem(res));
  }
  if (res.status === 204) {
    return undefined as T;
  }
  const parsed = await parseJsonResponse(res);
  return (parsed !== undefined ? unwrapApiResponse(parsed) : undefined) as T;
}

/** Shorthand helpers for each HTTP method. */
export const http = {
  get: <T>(path: string, query?: RequestOptions['query']) => request<T>('GET', path, { query }),
  post: <T>(path: string, body?: unknown, headers?: Record<string, string>) =>
    request<T>('POST', path, { body, headers }),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, { body }),
  del: <T = void>(path: string) => request<T>('DELETE', path),
};
