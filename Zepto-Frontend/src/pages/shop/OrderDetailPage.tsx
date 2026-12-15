import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Suspense, lazy, useEffect, useState } from 'react';
import { useParams } from 'react-router';
import { ApiError } from '@/api/http';
import { shopApi } from '@/api/shop';
import { OrderDetails } from '@/components/OrderDetails';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, ErrorAlert, Notice, PageHeader, StatusBadge } from '@/components/ui';
import { CUSTOMER_CANCELLABLE, formatDateTime } from '@/lib/format';
import { useOrderStream } from '@/lib/useOrderStream';
import { NotFoundPage } from '@/pages/StatusPages';
import { usePayOrder } from './usePayOrder';

const DeliveryTrackingMap = lazy(() =>
  import('@/components/map/DeliveryTrackingMap').then((m) => ({ default: m.DeliveryTrackingMap })),
);

/** Live countdown timer for the 15-minute payment reservation window. */
function PaymentCountdown({ dueAt }: { dueAt: string }) {
  const [remainingSec, setRemainingSec] = useState(() =>
    Math.max(0, Math.floor((new Date(dueAt).getTime() - Date.now()) / 1000)),
  );

  useEffect(() => {
    const tick = () => {
      setRemainingSec(Math.max(0, Math.floor((new Date(dueAt).getTime() - Date.now()) / 1000)));
    };
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => {
      window.clearInterval(timer);
    };
  }, [dueAt]);

  if (remainingSec <= 0) {
    return <Notice>Pay by {formatDateTime(dueAt)} or the order is cancelled automatically.</Notice>;
  }

  const mins = String(Math.floor(remainingSec / 60)).padStart(2, '0');
  const secs = String(remainingSec % 60).padStart(2, '0');
  return (
    <Notice>
      Pay by {formatDateTime(dueAt)} (
      <strong className="countdown-pill">
        {mins}:{secs}
      </strong>{' '}
      left) or the order is cancelled automatically.
    </Notice>
  );
}

/** Delivery timeline and lazy-loaded map, shown once a partner is assigned. */
function Tracking({
  orderId,
  latitude,
  longitude,
  addressLabel,
}: {
  orderId: number;
  latitude?: number;
  longitude?: number;
  addressLabel: string;
}) {
  const tracking = useQuery({
    queryKey: ['tracking', orderId],
    queryFn: () => shopApi.tracking(orderId),
    retry: (count, error) => !(error instanceof ApiError && error.status === 404) && count < 2,
  });
  if (!tracking.data) {
    return null;
  }
  const d = tracking.data;
  return (
    <section aria-labelledby="tracking" className="card">
      <h2 id="tracking" className="card-title">
        Delivery
      </h2>
      {latitude !== undefined && longitude !== undefined ? (
        <Suspense fallback={<div className="skeleton-box skeleton-map" aria-hidden="true" />}>
          <DeliveryTrackingMap
            latitude={latitude}
            longitude={longitude}
            status={d.status}
            addressLabel={addressLabel}
          />
        </Suspense>
      ) : null}
      <div className="partner">
        <span className="avatar" aria-hidden="true">
          🛵
        </span>
        <p>
          <strong>{d.partnerName}</strong>
          {d.partnerPhone ? <span className="muted"> · {d.partnerPhone}</span> : null}
        </p>
        <StatusBadge status={d.status} />
      </div>
      <ol className="timeline">
        {d.events.map((e) => (
          <li key={`${e.status}-${e.recordedAt}`}>
            <strong>{e.status.replace(/_/g, ' ').toLowerCase()}</strong> ·{' '}
            {formatDateTime(e.recordedAt)}
            {e.note ? <span className="muted"> · {e.note}</span> : null}
          </li>
        ))}
      </ol>
    </section>
  );
}

/** One order: details, live SSE updates, pay-now countdown, cancel, and delivery tracking. */
export default function OrderDetailPage() {
  const id = Number(useParams().orderId);
  const validId = Number.isInteger(id) && id > 0;
  const queryClient = useQueryClient();
  const order = useQuery({
    queryKey: ['order', id],
    queryFn: () => shopApi.order(id),
    enabled: validId,
  });
  const isTerminal =
    order.data !== undefined && ['DELIVERED', 'CANCELLED', 'REFUNDED'].includes(order.data.status);
  const liveConnected = useOrderStream(id, validId && order.data !== undefined && !isTerminal);

  const pay = usePayOrder();
  const cancel = useMutation({
    mutationFn: () => shopApi.cancelOrder(id, 'Cancelled by customer'),
    onSuccess: (updated) => {
      queryClient.setQueryData(['order', id], updated);
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
    },
  });

  if (!validId) {
    return <NotFoundPage />;
  }

  return (
    <QueryBoundary query={order}>
      {(o) => (
        <div className="stack">
          <PageHeader
            title={`Order ${o.orderNumber}`}
            {...(liveConnected
              ? {
                  subtitle: (
                    <span className="live-indicator" role="status">
                      <span className="live-dot" aria-hidden="true" /> Live updates connected
                    </span>
                  ),
                }
              : {})}
            actions={
              <>
                {o.status === 'PENDING_PAYMENT' ? (
                  <Button busy={pay.isPending} onClick={() => void pay.run(o.id)}>
                    {pay.error ? 'Retry payment' : 'Pay now'}
                  </Button>
                ) : null}
                {CUSTOMER_CANCELLABLE.includes(o.status) ? (
                  <Button
                    variant="danger"
                    busy={cancel.isPending}
                    onClick={() => {
                      cancel.mutate();
                    }}
                  >
                    Cancel order
                  </Button>
                ) : null}
              </>
            }
          />
          {o.status === 'PENDING_PAYMENT' && o.paymentDueAt ? (
            <PaymentCountdown dueAt={o.paymentDueAt} />
          ) : null}
          {pay.error ? <ErrorAlert error={new Error(pay.error)} /> : null}
          {cancel.isError ? <ErrorAlert error={cancel.error} /> : null}
          <OrderDetails order={o} />
          {['OUT_FOR_DELIVERY', 'DELIVERED', 'PACKED'].includes(o.status) ? (
            <Tracking
              orderId={o.id}
              latitude={o.deliveryLatitude}
              longitude={o.deliveryLongitude}
              addressLabel={o.deliveryAddress}
            />
          ) : null}
        </div>
      )}
    </QueryBoundary>
  );
}
