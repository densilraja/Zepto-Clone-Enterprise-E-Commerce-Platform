import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/http';
import { payment } from '@/test/fixtures';
import {
  defaultRange,
  formatDate,
  formatDateTime,
  formatMoney,
  humanize,
  isoDate,
  newIdempotencyKey,
} from './format';
import { applyServerErrors, optionalNumber } from './forms';
import { loadRazorpay, openCheckout } from './razorpay';
import { createQueryClient } from './queryClient';

describe('format', () => {
  it('formats money, dates and enum names', () => {
    expect(formatMoney(1234.5)).toContain('1,234.50');
    expect(formatMoney(undefined)).toContain('0.00');
    expect(formatDateTime(null)).toBe('—');
    expect(formatDate(undefined)).toBe('—');
    expect(formatDate('2026-12-01')).toMatch(/2026/);
    expect(formatDateTime('2026-12-01T10:00:00Z')).toMatch(/2026/);
    expect(humanize('OUT_FOR_DELIVERY')).toBe('Out for delivery');
  });

  it('builds date ranges and keys', () => {
    expect(isoDate(new Date(2026, 0, 5))).toBe('2026-01-05');
    expect(defaultRange(new Date(2026, 0, 30))).toEqual({ from: '2026-01-01', to: '2026-01-30' });
    expect(newIdempotencyKey()).toMatch(/^[0-9a-f-]{36}$/);
  });
});

describe('forms', () => {
  it('maps known field errors onto inputs', () => {
    const setError = vi.fn();
    const error = new ApiError({
      status: 400,
      detail: 'Invalid',
      errors: [{ field: 'email', message: 'taken' }],
    });
    expect(applyServerErrors(error, setError, ['email'])).toBeNull();
    expect(setError).toHaveBeenCalledWith('email', { type: 'server', message: 'taken' });
  });

  it('returns a message when no field matches', () => {
    const setError = vi.fn();
    expect(
      applyServerErrors(new ApiError({ status: 409, detail: 'Email exists' }), setError, ['email']),
    ).toBe('Email exists');
    expect(applyServerErrors(new Error('x'), setError, [])).toBe('x');
    expect(setError).not.toHaveBeenCalled();
  });

  it('parses optional numbers', () => {
    expect(optionalNumber('')).toBeUndefined();
    expect(optionalNumber(null)).toBeUndefined();
    expect(optionalNumber('abc')).toBeUndefined();
    expect(optionalNumber('12.5')).toBe(12.5);
  });
});

describe('queryClient', () => {
  it('does not retry client errors but retries server errors', () => {
    const retry = createQueryClient().getDefaultOptions().queries?.retry as (
      n: number,
      e: unknown,
    ) => boolean;
    expect(retry(0, new ApiError({ status: 404 }))).toBe(false);
    expect(retry(0, new ApiError({ status: 503 }))).toBe(true);
    expect(retry(2, new Error('net'))).toBe(false);
  });
});

describe('razorpay', () => {
  it('opens checkout and returns the signed result', async () => {
    let options: { handler: (r: Record<string, string>) => void; amount: number } | undefined;
    window.Razorpay = vi.fn(function (this: unknown, o: typeof options) {
      options = o;
      return {
        open: () =>
          options?.handler({
            razorpay_order_id: 'o',
            razorpay_payment_id: 'p',
            razorpay_signature: 's',
          }),
      };
    }) as unknown as typeof window.Razorpay;
    const result = await openCheckout(payment(), { email: 'a@b.c' });
    expect(options?.amount).toBe(10000);
    expect(result).toEqual({
      kind: 'paid',
      verification: { razorpayOrderId: 'o', razorpayPaymentId: 'p', razorpaySignature: 's' },
    });
  });

  it('reports a dismissed window', async () => {
    window.Razorpay = vi.fn(function (this: unknown, o: { modal: { ondismiss: () => void } }) {
      return {
        open: () => {
          o.modal.ondismiss();
        },
      };
    });
    await expect(openCheckout(payment(), undefined)).resolves.toEqual({ kind: 'dismissed' });
  });

  it('rejects a payment without gateway details', async () => {
    window.Razorpay = vi.fn();
    await expect(openCheckout(payment({ razorpayOrderId: undefined }), undefined)).rejects.toThrow(
      'not available',
    );
  });

  it('loads the checkout script once and reports load failures', async () => {
    delete window.Razorpay;
    const first = loadRazorpay();
    const script = document.querySelector<HTMLScriptElement>('script[src*="razorpay"]');
    expect(script).not.toBeNull();
    script?.onerror?.(new Event('error'));
    await expect(first).rejects.toThrow('Could not load');
    const second = loadRazorpay();
    const scripts = document.querySelectorAll<HTMLScriptElement>('script[src*="razorpay"]');
    scripts[scripts.length - 1]?.onload?.(new Event('load'));
    await expect(second).resolves.toBeUndefined();
  });
});

describe('catalog', () => {
  it('picks category artwork, tints and discounts', async () => {
    const { categoryEmoji, categoryTint, discountPercent } = await import('./catalog');
    expect(categoryEmoji('Fresh Fruits')).toBe('🍎');
    expect(categoryEmoji('Unknown aisle')).toBe('🛍️');
    expect(categoryEmoji(undefined)).toBe('🛍️');
    expect(categoryTint(1)).toBe(categoryTint(9));
    expect(categoryTint(undefined)).toMatch(/^#/);
    expect(discountPercent(60, 48)).toBe(20);
    expect(discountPercent(60, 60)).toBe(0);
    expect(discountPercent(0, 0)).toBe(0);
  });
});
