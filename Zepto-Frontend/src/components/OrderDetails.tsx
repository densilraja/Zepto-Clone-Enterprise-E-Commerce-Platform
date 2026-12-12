import type { Order } from '@/api/types';
import { formatDateTime, formatMoney } from '@/lib/format';
import { StatusBadge } from './ui';

/** Items, totals and delivery details of one order; used by shopper and staff pages. */
export function OrderDetails({ order }: { order: Order }) {
  return (
    <div className="order-details">
      <div className="card stack">
        <p className="order-meta">
          <StatusBadge status={order.status} />{' '}
          <span className="muted">Placed {formatDateTime(order.placedAt)}</span>
        </p>
        {order.cancellationReason ? (
          <p className="muted">Cancelled: {order.cancellationReason}</p>
        ) : null}
        <table className="table">
          <caption className="sr-only">Items</caption>
          <thead>
            <tr>
              <th scope="col">Item</th>
              <th scope="col">Qty</th>
              <th scope="col">Price</th>
              <th scope="col">Total</th>
            </tr>
          </thead>
          <tbody>
            {order.items.map((item) => (
              <tr key={item.productId}>
                <td>{item.productName}</td>
                <td>{item.quantity}</td>
                <td>{formatMoney(item.price)}</td>
                <td>{formatMoney(item.totalPrice)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="stack">
        <div className="card bill">
          <h2 className="card-title">Bill details</h2>
          <dl>
            <dt>Subtotal</dt>
            <dd>{formatMoney(order.subtotal)}</dd>
            {order.discountAmount > 0 ? (
              <>
                <dt>Discount{order.couponCode ? ` (${order.couponCode})` : ''}</dt>
                <dd>−{formatMoney(order.discountAmount)}</dd>
              </>
            ) : null}
            <dt className="grand">Total</dt>
            <dd className="grand">
              <strong>{formatMoney(order.totalAmount)}</strong>
            </dd>
          </dl>
        </div>
        <section aria-labelledby="deliver-to" className="card">
          <h2 id="deliver-to" className="card-title">
            Deliver to
          </h2>
          <p>
            {order.recipientName} · {order.contactNumber}
            <br />
            {order.deliveryAddress}
          </p>
        </section>
      </div>
    </div>
  );
}
