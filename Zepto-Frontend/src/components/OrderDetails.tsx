import type { Order } from '@/api/types';
import { formatDateTime, formatMoney } from '@/lib/format';
import { StatusBadge } from './ui';

/** Items, totals and delivery details of one order; used by shopper and staff pages. */
export function OrderDetails({ order }: { order: Order }) {
  return (
    <div className="stack">
      <p>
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
      <dl className="totals">
        <dt>Subtotal</dt>
        <dd>{formatMoney(order.subtotal)}</dd>
        {order.discountAmount > 0 ? (
          <>
            <dt>Discount{order.couponCode ? ` (${order.couponCode})` : ''}</dt>
            <dd>−{formatMoney(order.discountAmount)}</dd>
          </>
        ) : null}
        <dt>Total</dt>
        <dd>
          <strong>{formatMoney(order.totalAmount)}</strong>
        </dd>
      </dl>
      <section aria-labelledby="deliver-to">
        <h2 id="deliver-to">Deliver to</h2>
        <p>
          {order.recipientName} · {order.contactNumber}
          <br />
          {order.deliveryAddress}
        </p>
      </section>
    </div>
  );
}
