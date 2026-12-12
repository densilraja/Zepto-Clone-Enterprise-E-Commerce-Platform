import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { adminApi } from '@/api/admin';
import { ApiError } from '@/api/http';
import { manageApi } from '@/api/manage';
import { ORDER_STATUSES, type OrderStatus } from '@/api/types';
import { Modal } from '@/components/Modal';
import { OrderDetails } from '@/components/OrderDetails';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  Notice,
  PageHeader,
  Pagination,
  StatusBadge,
} from '@/components/ui';
import { STAFF_NEXT_STATUS, formatDateTime, formatMoney, humanize } from '@/lib/format';
import { useAuthStore } from '@/store/authStore';

/** Admin-only tools on an order: assign a delivery partner or refund. */
function AdminOrderTools({ orderId, status }: { orderId: number; status: OrderStatus }) {
  const queryClient = useQueryClient();
  const [partnerId, setPartnerId] = useState('');
  const delivery = useQuery({
    queryKey: ['delivery', orderId],
    queryFn: () => adminApi.deliveryForOrder(orderId),
    retry: (count, error) => !(error instanceof ApiError && error.status === 404) && count < 2,
  });
  const partners = useQuery({
    queryKey: ['partners', 'available'],
    queryFn: () => adminApi.partners(0, true),
  });
  const assign = useMutation({
    mutationFn: () => adminApi.assignDelivery(orderId, Number(partnerId)),
    onSuccess: (d) => {
      queryClient.setQueryData(['delivery', orderId], d);
    },
  });
  const refund = useMutation({ mutationFn: () => adminApi.refund(orderId) });
  return (
    <section className="stack" aria-labelledby="admin-tools">
      <h2 id="admin-tools">Delivery and payment</h2>
      {delivery.data ? (
        <p>
          Delivery: <StatusBadge status={delivery.data.status} /> with {delivery.data.partnerName}
        </p>
      ) : ['CONFIRMED', 'PACKED'].includes(status) ? (
        <div className="inline-form">
          <label htmlFor="partner">Assign partner</label>
          <select
            id="partner"
            value={partnerId}
            onChange={(e) => {
              setPartnerId(e.target.value);
            }}
          >
            <option value="">Choose…</option>
            {partners.data?.content.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
          <Button
            variant="secondary"
            disabled={!partnerId}
            busy={assign.isPending}
            onClick={() => {
              assign.mutate();
            }}
          >
            Assign
          </Button>
        </div>
      ) : null}
      {assign.isError ? <ErrorAlert error={assign.error} /> : null}
      {status === 'CANCELLED' ? (
        <Button
          variant="secondary"
          busy={refund.isPending}
          onClick={() => {
            refund.mutate();
          }}
        >
          Retry refund
        </Button>
      ) : null}
      {refund.isSuccess ? <Notice>Refund requested.</Notice> : null}
      {refund.isError ? <ErrorAlert error={refund.error} /> : null}
    </section>
  );
}

/** Order detail with the next allowed status changes. */
function StaffOrder({ orderId }: { orderId: number }) {
  const queryClient = useQueryClient();
  const isAdmin = useAuthStore((s) => s.user?.role === 'ADMIN');
  const order = useQuery({
    queryKey: ['manage-order', orderId],
    queryFn: () => manageApi.order(orderId),
  });
  const update = useMutation({
    mutationFn: (status: OrderStatus) => manageApi.updateOrderStatus(orderId, status),
    onSuccess: (updated) => {
      queryClient.setQueryData(['manage-order', orderId], updated);
      void queryClient.invalidateQueries({ queryKey: ['manage-orders'] });
    },
  });
  return (
    <QueryBoundary query={order}>
      {(o) => (
        <div className="stack">
          <OrderDetails order={o} />
          {update.isError ? <ErrorAlert error={update.error} /> : null}
          <div className="actions">
            {(STAFF_NEXT_STATUS[o.status] ?? []).map((next) => (
              <Button
                key={next}
                variant={next === 'CANCELLED' ? 'danger' : 'primary'}
                busy={update.isPending && update.variables === next}
                onClick={() => {
                  update.mutate(next);
                }}
              >
                Mark {humanize(next).toLowerCase()}
              </Button>
            ))}
          </div>
          {isAdmin ? <AdminOrderTools orderId={o.id} status={o.status} /> : null}
        </div>
      )}
    </QueryBoundary>
  );
}

/** Orders for vendors (containing their products) and admins (all), with status updates. */
export default function StaffOrdersPage() {
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<OrderStatus | ''>('');
  const [open, setOpen] = useState<number | null>(null);
  const orders = useQuery({
    queryKey: ['manage-orders', page, status],
    queryFn: () => manageApi.orders(page, status || undefined),
    placeholderData: keepPreviousData,
  });
  return (
    <div className="stack">
      <PageHeader
        title="Orders"
        actions={
          <label>
            Status{' '}
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as OrderStatus | '');
                setPage(0);
              }}
            >
              <option value="">All</option>
              {ORDER_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {humanize(s)}
                </option>
              ))}
            </select>
          </label>
        }
      />
      <QueryBoundary query={orders}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No orders" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Order</th>
                    <th scope="col">Placed</th>
                    <th scope="col">Status</th>
                    <th scope="col">Total</th>
                    <th scope="col">
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((o) => (
                    <tr key={o.id}>
                      <td>{o.orderNumber}</td>
                      <td>{formatDateTime(o.placedAt)}</td>
                      <td>
                        <StatusBadge status={o.status} />
                      </td>
                      <td>{formatMoney(o.totalAmount)}</td>
                      <td>
                        <Button
                          variant="ghost"
                          onClick={() => {
                            setOpen(o.id);
                          }}
                          aria-label={`Open order ${o.orderNumber}`}
                        >
                          Open
                        </Button>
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
      <Modal
        title="Order"
        open={open !== null}
        onClose={() => {
          setOpen(null);
        }}
      >
        {open !== null ? <StaffOrder orderId={open} /> : null}
      </Modal>
    </div>
  );
}
