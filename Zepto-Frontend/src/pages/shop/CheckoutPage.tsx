import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { shopApi } from '@/api/shop';
import { AddressForm } from '@/components/AddressForm';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, EmptyState, ErrorAlert, PageHeader, Spinner } from '@/components/ui';
import { formatMoney, newIdempotencyKey } from '@/lib/format';
import { usePayOrder } from './usePayOrder';

/** Checkout: choose an address, review the total, place the order and pay. */
export default function CheckoutPage() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const addresses = useQuery({ queryKey: ['addresses'], queryFn: shopApi.addresses });
  const [chosen, setChosen] = useState<number | null>(null);
  const [adding, setAdding] = useState(false);
  // One key per checkout visit, so a double click or retry never places two orders.
  const [idempotencyKey] = useState(newIdempotencyKey);
  const pay = usePayOrder();

  const place = useMutation({
    mutationFn: (addressId: number) =>
      shopApi.placeOrder(addressId, idempotencyKey, cart.data?.couponCode),
    onSuccess: async (order) => {
      queryClient.removeQueries({ queryKey: ['cart'] });
      void queryClient.invalidateQueries({ queryKey: ['orders'] });
      await pay.run(order.id);
      void navigate(`/orders/${order.id}`, { replace: true });
    },
  });

  if (cart.isPending || addresses.isPending) {
    return <Spinner />;
  }
  if (cart.data?.items.length === 0) {
    return (
      <EmptyState title="Nothing to check out">
        <Link to="/">Browse products</Link>
      </EmptyState>
    );
  }
  const list = addresses.data ?? [];
  const selected = chosen ?? list.find((a) => a.defaultAddress)?.id ?? list[0]?.id ?? null;

  return (
    <div className="stack">
      <PageHeader title="Checkout" />
      {place.isError ? <ErrorAlert error={place.error} /> : null}
      <div className="cart-layout">
        <section className="card" aria-labelledby="addr-heading">
          <h2 id="addr-heading">Delivery address</h2>
          <QueryBoundary query={addresses}>
            {(data) => (
              <fieldset className="address-options">
                <legend className="sr-only">Choose an address</legend>
                {data.map((a) => (
                  <label key={a.id} className="radio-card">
                    <input
                      type="radio"
                      name="address"
                      value={a.id}
                      checked={selected === a.id}
                      onChange={() => {
                        setChosen(a.id);
                      }}
                    />
                    <span>
                      <strong>{a.fullName}</strong> · {a.phoneNumber}
                      <br />
                      {a.houseNumber}, {a.street}, {a.city}, {a.state} {a.pincode}
                    </span>
                  </label>
                ))}
              </fieldset>
            )}
          </QueryBoundary>
          {adding || list.length === 0 ? (
            <AddressForm
              onSubmit={async (values) => {
                const created = await shopApi.createAddress(values);
                await queryClient.invalidateQueries({ queryKey: ['addresses'] });
                setChosen(created.id);
                setAdding(false);
              }}
              {...(list.length > 0
                ? {
                    onCancel: () => {
                      setAdding(false);
                    },
                  }
                : {})}
            />
          ) : (
            <Button
              variant="secondary"
              onClick={() => {
                setAdding(true);
              }}
            >
              Add a new address
            </Button>
          )}
        </section>
        <aside className="card summary" aria-label="Order summary">
          {cart.data ? (
            <dl>
              <dt>Items</dt>
              <dd>{cart.data.totalItems}</dd>
              <dt>Subtotal</dt>
              <dd>{formatMoney(cart.data.subtotal)}</dd>
              {cart.data.couponCode ? (
                <>
                  <dt>Coupon {cart.data.couponCode}</dt>
                  <dd>−{formatMoney(cart.data.discount)}</dd>
                </>
              ) : null}
              <dt>To pay</dt>
              <dd>
                <strong>{formatMoney(cart.data.total)}</strong>
              </dd>
            </dl>
          ) : null}
          <Button
            className="block"
            disabled={selected === null}
            busy={place.isPending || pay.isPending}
            onClick={() => {
              if (selected !== null) {
                place.mutate(selected);
              }
            }}
          >
            Place order and pay
          </Button>
        </aside>
      </div>
    </div>
  );
}
