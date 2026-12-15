import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { errorMessage } from '@/api/http';
import { shopApi } from '@/api/shop';
import type { Cart } from '@/api/types';
import { Icon } from '@/components/Icon';
import { ProductImage } from '@/components/product/ProductImage';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, EmptyState, ErrorAlert, PageHeader } from '@/components/ui';
import { formatMoney } from '@/lib/format';

/** Cart with quantity controls, coupon box and order summary. */
export default function CartPage() {
  const queryClient = useQueryClient();
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const hasItems = (cart.data?.items.length ?? 0) > 0;
  const coupons = useQuery({
    queryKey: ['coupons'],
    queryFn: shopApi.coupons,
    enabled: hasItems && !cart.data?.couponCode,
  });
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
      <PageHeader
        title="Your cart"
        {...(cart.data && cart.data.items.length > 0
          ? { subtitle: `${String(cart.data.totalItems)} items · delivery in 10 minutes` }
          : {})}
      />
      {actionError ? <ErrorAlert error={actionError} /> : null}
      <QueryBoundary query={cart}>
        {(data) =>
          data.items.length === 0 ? (
            <EmptyState title="Your cart is empty" icon="🛒">
              <p className="muted">Add a few things and we will bring them over in minutes.</p>
              <Link to="/" className="btn btn-primary">
                Start shopping
              </Link>
            </EmptyState>
          ) : (
            <div className="cart-layout">
              <section className="card cart-panel" aria-labelledby="items-title">
                <div className="free-delivery-strip">
                  <Icon name="check" size={16} />
                  <span>
                    <strong>Free delivery unlocked!</strong> Your order ships in 10 minutes at ₹0
                    delivery fee.
                  </span>
                </div>
                <div className="panel-head">
                  <span className="panel-icon" aria-hidden="true">
                    <Icon name="clock" size={18} />
                  </span>
                  <div>
                    <h2 id="items-title">Delivery in 10 minutes</h2>
                    <p className="muted small">Shipment of {data.totalItems} items</p>
                  </div>
                </div>
                <ul className="cart-items" aria-label="Cart items">
                  {data.items.map((item) => (
                    <li key={item.productId} className="cart-item">
                      <ProductImage
                        src={item.imageUrl}
                        alt=""
                        productName={item.productName}
                        categoryId={item.productId}
                        categoryName={item.productName}
                        size="thumb"
                      />
                      <div className="cart-item-info">
                        <Link to={`/products/${String(item.productId)}`}>{item.productName}</Link>
                        <p className="muted small">
                          {item.unit ? `${item.unit} · ` : ''}
                          {formatMoney(item.unitPrice)} each
                        </p>
                        {!item.available ? (
                          <p className="field-error small">Not enough stock</p>
                        ) : null}
                        <button
                          type="button"
                          className="link-btn danger small"
                          aria-label={`Remove ${item.productName}`}
                          onClick={() => {
                            mutate.mutate(() => shopApi.removeFromCart(item.productId));
                          }}
                        >
                          Remove
                        </button>
                      </div>
                      <div
                        className="qty-stepper"
                        role="group"
                        aria-label={`Quantity of ${item.productName}`}
                      >
                        <button
                          type="button"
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
                        </button>
                        <span aria-live="polite">{item.quantity}</span>
                        <button
                          type="button"
                          aria-label={`Increase ${item.productName}`}
                          disabled={mutate.isPending}
                          onClick={() => {
                            mutate.mutate(() =>
                              shopApi.setQuantity(item.productId, item.quantity + 1),
                            );
                          }}
                        >
                          +
                        </button>
                      </div>
                      <strong className="line-total">{formatMoney(item.lineTotal)}</strong>
                    </li>
                  ))}
                </ul>
                <Button
                  variant="ghost"
                  className="small"
                  onClick={() => {
                    mutate.mutate(shopApi.clearCart);
                  }}
                >
                  <Icon name="trash" size={16} /> Empty cart
                </Button>
              </section>
              <aside className="summary" aria-label="Order summary">
                <div className="card coupon-card">
                  <h2 className="card-title">
                    <Icon name="percent" size={18} /> Coupons
                  </h2>
                  {data.couponCode ? (
                    <div className="coupon-applied">
                      <p>
                        <span className="coupon-code">{data.couponCode}</span>
                        {data.couponMessage ? (
                          <span className="muted small"> {data.couponMessage}</span>
                        ) : null}
                      </p>
                      <Button
                        variant="ghost"
                        className="small"
                        onClick={() => {
                          mutate.mutate(shopApi.removeCoupon);
                        }}
                      >
                        Remove coupon
                      </Button>
                    </div>
                  ) : (
                    <>
                      <form onSubmit={onApply} className="coupon-form">
                        <label htmlFor="coupon" className="sr-only">
                          Coupon code
                        </label>
                        <input
                          id="coupon"
                          placeholder="Coupon code"
                          value={code}
                          onChange={(e) => {
                            setCode(e.target.value);
                          }}
                        />
                        <Button type="submit" variant="secondary">
                          Apply
                        </Button>
                      </form>
                      {coupons.data && coupons.data.length > 0 ? (
                        <ul className="list" aria-label="Available coupons">
                          {coupons.data.map((c) => (
                            <li key={c.id} className="row">
                              <span>
                                <strong className="coupon-code">{c.code}</strong>
                                <span className="muted small">
                                  {' '}
                                  {c.discountType === 'PERCENTAGE'
                                    ? `${String(c.discountValue)}% off`
                                    : `${formatMoney(c.discountValue)} off`}
                                  {c.minimumOrderAmount > 0
                                    ? ` · min ${formatMoney(c.minimumOrderAmount)}`
                                    : ''}
                                </span>
                              </span>
                              <Button
                                variant="ghost"
                                className="small"
                                disabled={mutate.isPending}
                                aria-label={`Apply ${c.code}`}
                                onClick={() => {
                                  mutate.mutate(() => shopApi.applyCoupon(c.code));
                                }}
                              >
                                Apply
                              </Button>
                            </li>
                          ))}
                        </ul>
                      ) : null}
                    </>
                  )}
                </div>
                <div className="card bill">
                  <h2 className="card-title">Bill details</h2>
                  <dl>
                    <dt>Subtotal</dt>
                    <dd>{formatMoney(data.subtotal)}</dd>
                    <dt>Discount</dt>
                    <dd className="saving">−{formatMoney(data.discount)}</dd>
                    <dt>Handling fee</dt>
                    <dd className="saving">Free</dd>
                    <dt>Delivery fee</dt>
                    <dd className="saving">Free</dd>
                    <dt className="grand">Total</dt>
                    <dd className="grand">
                      <strong>{formatMoney(data.total)}</strong>
                    </dd>
                  </dl>
                  {data.discount > 0 ? (
                    <p className="savings-banner">
                      You are saving {formatMoney(data.discount)} on this order
                    </p>
                  ) : null}
                  <Link to="/checkout" className="btn btn-primary btn-lg block">
                    Checkout
                  </Link>
                </div>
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
