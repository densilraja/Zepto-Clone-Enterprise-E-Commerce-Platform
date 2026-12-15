import { useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { apiUrl } from '@/api/http';
import { useAuthStore } from '@/store/authStore';

/**
 * Subscribes to the backend SSE stream (`GET /api/v1/orders/:id/events`) using `fetch` so the
 * `Authorization: Bearer` header is attached, invalidating order and tracking queries whenever a
 * live update arrives.
 */
export function useOrderStream(orderId: number, enabled: boolean): boolean {
  const queryClient = useQueryClient();
  const token = useAuthStore((s) => s.accessToken);
  const [live, setLive] = useState(false);

  const canStream = enabled && Boolean(token) && typeof ReadableStream !== 'undefined';

  useEffect(() => {
    if (!canStream || !token) {
      return;
    }

    const controller = new AbortController();
    let active = true;

    async function connect() {
      try {
        const res = await fetch(apiUrl(`/orders/${orderId}/events`), {
          headers: {
            Accept: 'text/event-stream',
            Authorization: `Bearer ${token}`,
          },
          credentials: 'same-origin',
          signal: controller.signal,
        });
        if (!res.ok || !res.body) {
          return;
        }
        if (active) {
          setLive(true);
        }
        const reader = res.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        while (active) {
          const { done, value } = await reader.read();
          if (done) {
            break;
          }
          buffer += decoder.decode(value, { stream: true });
          const frames = buffer.split('\n\n');
          buffer = frames.pop() ?? '';
          for (const frame of frames) {
            if (
              frame.includes('event:order.status') ||
              frame.includes('event: order.status') ||
              frame.includes('event:payment.succeeded') ||
              frame.includes('event: payment.succeeded')
            ) {
              void queryClient.invalidateQueries({ queryKey: ['order', orderId] });
              void queryClient.invalidateQueries({ queryKey: ['tracking', orderId] });
              void queryClient.invalidateQueries({ queryKey: ['orders'] });
            }
          }
        }
      } catch {
        // Connection closed or aborted; UI falls back to standard query refetching.
      } finally {
        if (active) {
          setLive(false);
        }
      }
    }

    void connect();
    return () => {
      active = false;
      controller.abort();
    };
  }, [canStream, orderId, queryClient, token]);

  return canStream && live;
}
