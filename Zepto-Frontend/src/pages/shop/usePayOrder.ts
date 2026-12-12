import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { errorMessage } from '@/api/http';
import { shopApi } from '@/api/shop';
import { openCheckout } from '@/lib/razorpay';
import { useAuthStore } from '@/store/authStore';

/** Result of a payment attempt shown to the shopper. */
export type PayOutcome = 'paid' | 'dismissed' | 'failed';

/** Creates a payment, opens Razorpay Checkout and verifies the result with the backend. */
export function usePayOrder() {
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);
  const [isPending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const run = async (orderId: number): Promise<PayOutcome> => {
    setPending(true);
    setError(null);
    try {
      const payment = await shopApi.createPayment(orderId);
      if (payment.status === 'SUCCESS') {
        return 'paid';
      }
      const result = await openCheckout(payment, {
        ...(user ? { name: `${user.firstName} ${user.lastName}`, email: user.email } : {}),
        ...(user?.phone ? { contact: user.phone } : {}),
      });
      if (result.kind === 'dismissed') {
        return 'dismissed';
      }
      await shopApi.verifyPayment(result.verification);
      return 'paid';
    } catch (e) {
      setError(errorMessage(e));
      return 'failed';
    } finally {
      setPending(false);
      void queryClient.invalidateQueries({ queryKey: ['order', orderId] });
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
    }
  };

  return { run, isPending, error };
}
