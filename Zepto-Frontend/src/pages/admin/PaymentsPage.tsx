import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { adminApi } from '@/api/admin';
import type { PaymentStatus } from '@/api/types';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  PageHeader,
  Pagination,
  StatusBadge,
} from '@/components/ui';
import { formatDateTime, formatMoney, humanize } from '@/lib/format';

/** Payments with a status filter and refund retry. */
export default function PaymentsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<PaymentStatus | ''>('');
  const payments = useQuery({
    queryKey: ['admin-payments', page, status],
    queryFn: () => adminApi.payments(page, status || undefined),
    placeholderData: keepPreviousData,
  });
  const refund = useMutation({
    mutationFn: adminApi.refund,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-payments'] }),
  });
  return (
    <div className="stack">
      <PageHeader
        title="Payments"
        actions={
          <label>
            Status{' '}
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as PaymentStatus | '');
                setPage(0);
              }}
            >
              <option value="">All</option>
              {(['CREATED', 'SUCCESS', 'FAILED', 'REFUND_PENDING', 'REFUNDED'] as const).map(
                (s) => (
                  <option key={s} value={s}>
                    {humanize(s)}
                  </option>
                ),
              )}
            </select>
          </label>
        }
      />
      {refund.isError ? <ErrorAlert error={refund.error} /> : null}
      <QueryBoundary query={payments}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No payments" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Order</th>
                    <th scope="col">Amount</th>
                    <th scope="col">Status</th>
                    <th scope="col">Paid</th>
                    <th scope="col">
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <tr key={p.id}>
                      <td>{p.orderNumber}</td>
                      <td>{formatMoney(p.amount)}</td>
                      <td>
                        <StatusBadge status={p.status} />
                        {p.failureReason ? (
                          <span className="muted"> · {p.failureReason}</span>
                        ) : null}
                      </td>
                      <td>{formatDateTime(p.paidAt)}</td>
                      <td>
                        {p.status === 'REFUND_PENDING' ? (
                          <Button
                            variant="secondary"
                            busy={refund.isPending}
                            onClick={() => {
                              refund.mutate(p.orderId);
                            }}
                            aria-label={`Retry refund for ${p.orderNumber}`}
                          >
                            Retry refund
                          </Button>
                        ) : null}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )
        }
      </QueryBoundary>
    </div>
  );
}
