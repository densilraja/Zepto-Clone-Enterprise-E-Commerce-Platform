import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { shopApi } from '@/api/shop';
import { QueryBoundary } from '@/components/QueryBoundary';
import { EmptyState, PageHeader, Pagination, StatusBadge } from '@/components/ui';
import { formatDateTime, formatMoney } from '@/lib/format';

/** The shopper's order history. */
export default function OrdersPage() {
  const [page, setPage] = useState(0);
  const orders = useQuery({
    queryKey: ['orders', page],
    queryFn: () => shopApi.orders(page),
    placeholderData: keepPreviousData,
  });
  return (
    <div className="stack">
      <PageHeader title="My orders" subtitle="Track deliveries and reorder your favourites." />
      <QueryBoundary query={orders}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No orders yet" icon="📦">
              <Link to="/">Start shopping</Link>
            </EmptyState>
          ) : (
            <>
              <ul className="list">
                {data.content.map((o) => (
                  <li key={o.id} className="card order-row">
                    <span className="order-icon" aria-hidden="true">
                      📦
                    </span>
                    <div className="order-main">
                      <Link to={`/orders/${String(o.id)}`} className="order-link">
                        <strong>Order {o.orderNumber}</strong>
                      </Link>
                      <p className="muted small">{formatDateTime(o.placedAt)}</p>
                    </div>
                    <StatusBadge status={o.status} />
                    <strong className="order-amount">{formatMoney(o.totalAmount)}</strong>
                  </li>
                ))}
              </ul>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )
        }
      </QueryBoundary>
    </div>
  );
}
