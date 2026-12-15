import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useParams } from 'react-router';
import { ApiError } from '@/api/http';
import { shopApi } from '@/api/shop';
import { DeliveryTrackingMap } from '@/components/map/DeliveryTrackingMap';
import { OrderDetails } from '@/components/OrderDetails';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, ErrorAlert, Notice, PageHeader, StatusBadge } from '@/components/ui';
import { CUSTOMER_CANCELLABLE, formatDateTime } from '@/lib/format';
import { NotFoundPage } from '@/pages/StatusPages';
import { usePayOrder } from './usePayOrder';

/** Delivery timeline and map, shown once a partner is assigned. */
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
        <DeliveryTrackingMap
          latitude={latitude}
          longitude={longitude}
          status={d.status}
          addressLabel={addressLabel}
        />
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

/** One order: details, pay-now for unpaid orders, cancel, and delivery tracking. */
export default function OrderDetailPage() {
  const id = Number(useParams().orderId);
  const validId = Number.isInteger(id) && id > 0;
  const queryClient = useQueryClient();
  const order = useQuery({
    queryKey: ['order', id],
    queryFn: () => shopApi.order(id),
    enabled: validId,
  });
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
            actions={
              <>
                {o.status === 'PENDING_PAYMENT' ? (
                  <Button busy={pay.isPending} onClick={() => void pay.run(o.id)}>
                    Pay now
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
            <Notice>
              Pay by {formatDateTime(o.paymentDueAt)} or the order is cancelled automatically.
            </Notice>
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
