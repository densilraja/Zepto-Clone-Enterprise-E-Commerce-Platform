import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { partnerApi } from '@/api/admin';
import type { Delivery, DeliveryStatus } from '@/api/types';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  PageHeader,
  Pagination,
  StatusBadge,
} from '@/components/ui';
import { formatDateTime } from '@/lib/format';

const NEXT: Partial<Record<DeliveryStatus, { status: DeliveryStatus; label: string }>> = {
  ASSIGNED: { status: 'PICKED_UP', label: 'Picked up' },
  PICKED_UP: { status: 'DELIVERED', label: 'Delivered' },
};

/** A delivery partner's assignments with the next step for each. */
export default function PartnerDeliveriesPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const deliveries = useQuery({
    queryKey: ['my-deliveries', page],
    queryFn: () => partnerApi.deliveries(page),
    placeholderData: keepPreviousData,
  });
  const advance = useMutation({
    mutationFn: ({ delivery, status }: { delivery: Delivery; status: DeliveryStatus }) =>
      partnerApi.updateStatus(delivery.id, status),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['my-deliveries'] }),
  });
  return (
    <div className="stack">
      <PageHeader title="My deliveries" />
      {advance.isError ? <ErrorAlert error={advance.error} /> : null}
      <QueryBoundary query={deliveries}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No deliveries assigned" />
          ) : (
            <>
              <ul className="list">
                {data.content.map((d) => {
                  const next = NEXT[d.status];
                  return (
                    <li key={d.id} className="card row">
                      <div>
                        <strong>Order {d.orderNumber}</strong>
                        <p>{d.deliveryAddress}</p>
                        <p className="muted">Assigned {formatDateTime(d.assignedAt)}</p>
                      </div>
                      <StatusBadge status={d.status} />
                      {next ? (
                        <Button
                          busy={advance.isPending && advance.variables.delivery.id === d.id}
                          onClick={() => {
                            advance.mutate({ delivery: d, status: next.status });
                          }}
                          aria-label={`Mark order ${d.orderNumber} ${next.label.toLowerCase()}`}
                        >
                          Mark {next.label.toLowerCase()}
                        </Button>
                      ) : null}
                    </li>
                  );
                })}
              </ul>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )
        }
      </QueryBoundary>
    </div>
  );
}
