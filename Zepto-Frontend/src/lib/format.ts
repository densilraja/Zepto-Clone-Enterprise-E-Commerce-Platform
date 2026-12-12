import type { OrderStatus } from '@/api/types';

const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const dateTime = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
const dateOnly = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' });

/** Formats an amount in rupees, for example ₹1,234.50. */
export function formatMoney(amount: number | null | undefined): string {
  return rupees.format(amount ?? 0);
}

/** Formats an ISO instant in the user's time zone, or a dash when missing. */
export function formatDateTime(iso: string | null | undefined): string {
  return iso ? dateTime.format(new Date(iso)) : '—';
}

/** Formats an ISO date (yyyy-mm-dd) or instant as a date. */
export function formatDate(iso: string | null | undefined): string {
  return iso ? dateOnly.format(new Date(iso)) : '—';
}

/** Turns an enum constant such as OUT_FOR_DELIVERY into "Out for delivery". */
export function humanize(value: string): string {
  const text = value.toLowerCase().replace(/_/g, ' ');
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Order statuses a vendor or admin may move an order to next. Payment states are set by payments. */
export const STAFF_NEXT_STATUS: Partial<Record<OrderStatus, OrderStatus[]>> = {
  PAYMENT_SUCCESS: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['PACKED', 'CANCELLED'],
  PACKED: ['OUT_FOR_DELIVERY', 'CANCELLED'],
  OUT_FOR_DELIVERY: ['DELIVERED'],
};

/** Statuses in which the customer may still cancel. */
export const CUSTOMER_CANCELLABLE: readonly OrderStatus[] = [
  'PENDING_PAYMENT',
  'PAYMENT_SUCCESS',
  'CONFIRMED',
];

/** Returns yyyy-mm-dd for a date, in local time. */
export function isoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

/** Creates a random key for the Idempotency-Key header. */
export function newIdempotencyKey(): string {
  return crypto.randomUUID();
}

/** Default report window: the last 30 days, inclusive. */
export function defaultRange(today = new Date()): { from: string; to: string } {
  const from = new Date(today);
  from.setDate(from.getDate() - 29);
  return { from: isoDate(from), to: isoDate(today) };
}
