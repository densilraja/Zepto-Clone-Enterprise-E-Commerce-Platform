import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { errorMessage } from '@/api/http';
import { shopApi } from '@/api/shop';
import type { Cart } from '@/api/types';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, EmptyState, ErrorAlert, PageHeader } from '@/components/ui';
import { formatMoney } from '@/lib/format';

/** Cart with quantity controls, coupon box and order summary. */
export default function CartPage() {
  const queryClient = useQueryClient();
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const [code, setCode] = useState('');
  const [actionError, setActionError] = useState<unknown>(null);
  const mutate = useMutation({
    mutationFn: (action: () => Promise<Cart | undefined>) => action(),
    onSuccess: (data) => {
      setActionError(null);
      if (data) {
        queryClient.setQueryData(['cart'], data);
      } else {
        void queryClient.invalidateQueries({ queryKey: ['cart'] });
      }
    },
    onError: setActionError,
  });

  const onApply = (event: SyntheticEvent) => {
    event.preventDefault();
    if (code.trim()) {
      mutate.mutate(() => shopApi.applyCoupon(code.trim().toUpperCase()));
    }
  };

  return (
    <div className="stack">
      <PageHeader title="Your cart" />
      {actionError ? <ErrorAlert error={actionError} /> : null}
      <QueryBoundary query={cart}>
        {(data) =>
          data.items.length === 0 ? (
            <EmptyState title="Your cart is empty">
              <Link to="/" className="btn btn-primary">
                Start shopping
              </Link>
            </EmptyState>
          ) : (
            <div className="cart-layout">
              <ul className="cart-items" aria-label="Cart items">
                {data.items.map((item) => (
                  <li key={item.productId} className="card cart-item">
                    <div>
                      <Link to={`/products/${item.productId}`}>{item.productName}</Link>
                      <p className="muted">
                        {formatMoney(item.unitPrice)}
                        {item.unit ? ` · ${item.unit}` : ''}
                      </p>
                      {!item.available ? <p className="field-error">Not enough stock</p> : null}
                    </div>
                    <div
                      className="qty"
                      role="group"
                      aria-label={`Quantity of ${item.productName}`}
                    >
                      <Button
                        variant="secondary"
                        aria-label={`Decrease ${item.productName}`}
                        disabled={mutate.isPending}
                        onClick={() => {
                          mutate.mutate(() =>
                            item.quantity <= 1
                              ? shopApi.removeFromCart(item.productId)
                              : shopApi.setQuantity(item.productId, item.quantity - 1),
                          );
                        }}
                      >
                        −
                      </Button>
                      <span aria-live="polite">{item.quantity}</span>
                      <Button
                        variant="secondary"
                        aria-label={`Increase ${item.productName}`}
                        disabled={mutate.isPending}
                        onClick={() => {
                          mutate.mutate(() =>
                            shopApi.setQuantity(item.productId, item.quantity + 1),
                          );
                        }}
                      >
                        +
                      </Button>
                    </div>
                    <strong>{formatMoney(item.lineTotal)}</strong>
                    <Button
                      variant="ghost"
                      aria-label={`Remove ${item.productName}`}
                      onClick={() => {
                        mutate.mutate(() => shopApi.removeFromCart(item.productId));
                      }}
                    >
                      Remove
                    </Button>
                  </li>
                ))}
              </ul>
              <aside className="card summary" aria-label="Order summary">
                {data.couponCode ? (
                  <div className="coupon-applied">
                    <p>
                      Coupon <strong>{data.couponCode}</strong>
                      {data.couponMessage ? (
                        <span className="muted"> · {data.couponMessage}</span>
                      ) : null}
                    </p>
                    <Button
                      variant="ghost"
                      onClick={() => {
                        mutate.mutate(shopApi.removeCoupon);
                      }}
                    >
                      Remove coupon
                    </Button>
                  </div>
                ) : (
                  <form onSubmit={onApply} className="inline-form">
                    <label htmlFor="coupon">Coupon code</label>
                    <input
                      id="coupon"
                      value={code}
                      onChange={(e) => {
                        setCode(e.target.value);
                      }}
                    />
                    <Button type="submit" variant="secondary">
                      Apply
                    </Button>
                  </form>
                )}
                <dl>
                  <dt>Subtotal</dt>
                  <dd>{formatMoney(data.subtotal)}</dd>
                  <dt>Discount</dt>
                  <dd>−{formatMoney(data.discount)}</dd>
                  <dt>Total</dt>
                  <dd>
                    <strong>{formatMoney(data.total)}</strong>
                  </dd>
                </dl>
                <Link to="/checkout" className="btn btn-primary block">
                  Checkout
                </Link>
                <Button
                  variant="ghost"
                  onClick={() => {
                    mutate.mutate(shopApi.clearCart);
                  }}
                >
                  Empty cart
                </Button>
                <p className="sr-only" role="status">
                  {mutate.isError ? errorMessage(mutate.error) : ''}
                </p>
              </aside>
            </div>
          )
        }
      </QueryBoundary>
    </div>
  );
}
