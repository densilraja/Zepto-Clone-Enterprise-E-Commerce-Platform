import type { Payment, VerifyPaymentRequest } from '@/api/types';

const CHECKOUT_URL = 'https://checkout.razorpay.com/v1/checkout.js';

interface RazorpaySuccess {
  razorpay_order_id: string;
  razorpay_payment_id: string;
  razorpay_signature: string;
}

interface RazorpayOptions {
  key: string;
  order_id: string;
  amount: number;
  currency: string;
  name: string;
  description: string;
  prefill?: { name?: string; email?: string; contact?: string };
  handler: (response: RazorpaySuccess) => void;
  modal: { ondismiss: () => void };
}

interface RazorpayInstance {
  open: () => void;
}

declare global {
  interface Window {
    Razorpay?: new (options: RazorpayOptions) => RazorpayInstance;
  }
}

let loading: Promise<void> | null = null;

/** Loads Razorpay Checkout once. */
export function loadRazorpay(): Promise<void> {
  if (window.Razorpay) {
    return Promise.resolve();
  }
  loading ??= new Promise<void>((resolve, reject) => {
    const script = document.createElement('script');
    script.src = CHECKOUT_URL;
    script.async = true;
    script.onload = () => {
      resolve();
    };
    script.onerror = () => {
      loading = null;
      reject(new Error('Could not load the payment window. Check your connection.'));
    };
    document.body.appendChild(script);
  });
  return loading;
}

/** Outcome of the checkout window. */
export type CheckoutResult =
  { kind: 'paid'; verification: VerifyPaymentRequest } | { kind: 'dismissed' };

/** Opens Razorpay Checkout for a payment the backend created. */
export async function openCheckout(
  payment: Payment,
  prefill: RazorpayOptions['prefill'],
): Promise<CheckoutResult> {
  await loadRazorpay();
  const Razorpay = window.Razorpay;
  if (!Razorpay || !payment.razorpayKeyId || !payment.razorpayOrderId) {
    throw new Error('Payment is not available right now.');
  }
  const keyId = payment.razorpayKeyId;
  const orderId = payment.razorpayOrderId;
  return new Promise<CheckoutResult>((resolve) => {
    new Razorpay({
      key: keyId,
      order_id: orderId,
      amount: Math.round(payment.amount * 100),
      currency: payment.currency,
      name: 'Zepto',
      description: `Order ${payment.orderNumber}`,
      prefill,
      handler: (response) => {
        resolve({
          kind: 'paid',
          verification: {
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature,
          },
        });
      },
      modal: {
        ondismiss: () => {
          resolve({ kind: 'dismissed' });
        },
      },
    }).open();
  });
}
