import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { errorMessage } from '@/api/http';
import { shopApi } from '@/api/shop';
import type { Cart, Product } from '@/api/types';
import { Button } from '@/components/ui';
import { useAuthStore } from '@/store/authStore';

/** Most units of one product a cart line can hold (matches the backend limit). */
const MAX_PER_LINE = 50;

/** How long a success message stays on screen. */
const MESSAGE_MS = 2500;

/**
 * Adds a product to the cart. Once the product is in the cart it shows a
 * quantity stepper instead, so the page always reflects what is in the cart.
 * Guests are sent to sign in first.
 */
export function AddToCartButton({
  product,
  quantity = 1,
}: {
  product: Product;
  quantity?: number;
}) {
  const user = useAuthStore((s) => s.user);
  const navigate = useNavigate();
  const location = useLocation();
  const queryClient = useQueryClient();
  const isCustomer = user?.role === 'USER';
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart, enabled: isCustomer });
  const inCart = isCustomer
    ? (cart.data?.items.find((item) => item.productId === product.id)?.quantity ?? 0)
    : 0;
  const [message, setMessage] = useState<{ text: string; error: boolean } | null>(null);

  useEffect(() => {
    if (!message || message.error) {
      return undefined;
    }
    const timer = setTimeout(() => {
      setMessage(null);
    }, MESSAGE_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [message]);

  interface CartMutationInput {
    action: () => Promise<Cart>;
    nextQuantity: number;
  }

  const mutation = useMutation({
    mutationFn: ({ action }: CartMutationInput) => action(),
    onMutate: async ({ nextQuantity }) => {
      await queryClient.cancelQueries({ queryKey: ['cart'] });
      const previous = queryClient.getQueryData<Cart>(['cart']);
      if (previous) {
        const exists = previous.items.some((i) => i.productId === product.id);
        let nextItems = previous.items;
        if (nextQuantity <= 0) {
          nextItems = previous.items.filter((i) => i.productId !== product.id);
        } else if (exists) {
          nextItems = previous.items.map((i) =>
            i.productId === product.id
              ? { ...i, quantity: nextQuantity, lineTotal: i.unitPrice * nextQuantity }
              : i,
          );
        } else {
          const firstImage = product.images[0]?.url;
          nextItems = [
            ...previous.items,
            {
              productId: product.id,
              productName: product.name,
              unitPrice: product.effectivePrice,
              quantity: nextQuantity,
              lineTotal: product.effectivePrice * nextQuantity,
              available: product.inStock,
              ...(firstImage ? { imageUrl: firstImage } : {}),
              ...(product.unit ? { unit: product.unit } : {}),
            },
          ];
        }
        const totalItems = nextItems.reduce((sum, i) => sum + i.quantity, 0);
        const subtotal = nextItems.reduce((sum, i) => sum + i.lineTotal, 0);
        queryClient.setQueryData<Cart>(['cart'], {
          ...previous,
          items: nextItems,
          totalItems,
          subtotal,
          total: Math.max(0, subtotal - previous.discount),
        });
      }
      return { previous };
    },
    onSuccess: (data) => {
      queryClient.setQueryData(['cart'], data);
    },
    onError: (error, _variables, context) => {
      if (context?.previous) {
        queryClient.setQueryData(['cart'], context.previous);
      }
      setMessage({ text: errorMessage(error), error: true });
    },
  });

  if (!product.inStock && inCart === 0) {
    return <p className="out-of-stock">Out of stock</p>;
  }

  const onAdd = () => {
    if (!user) {
      void navigate('/login', { state: { from: location.pathname } });
      return;
    }
    if (!isCustomer) {
      setMessage({ text: 'Only customer accounts can shop.', error: true });
      return;
    }
    mutation.mutate(
      { action: () => shopApi.addToCart(product.id, quantity), nextQuantity: quantity },
      {
        onSuccess: () => {
          setMessage({ text: 'Added to cart', error: false });
        },
      },
    );
  };
  const onIncrease = () => {
    setMessage(null);
    mutation.mutate({
      action: () => shopApi.setQuantity(product.id, inCart + 1),
      nextQuantity: inCart + 1,
    });
  };
  const onDecrease = () => {
    setMessage(null);
    const nextQty = inCart - 1;
    mutation.mutate({
      action: () =>
        inCart <= 1 ? shopApi.removeFromCart(product.id) : shopApi.setQuantity(product.id, nextQty),
      nextQuantity: nextQty,
    });
  };

  const maxQuantity = Math.min(MAX_PER_LINE, product.availableQuantity);
  return (
    <div className="add-to-cart">
      {inCart > 0 ? (
        <div className="qty-stepper" role="group" aria-label={`${product.name} in cart`}>
          <button
            type="button"
            onClick={onDecrease}
            disabled={mutation.isPending}
            aria-label={
              inCart <= 1 ? `Remove ${product.name} from cart` : `Remove one ${product.name}`
            }
          >
            −
          </button>
          <span aria-live="polite" aria-label={`${inCart} in cart`}>
            {inCart}
          </span>
          <button
            type="button"
            onClick={onIncrease}
            disabled={mutation.isPending || inCart >= maxQuantity}
            aria-label={`Add one more ${product.name}`}
          >
            +
          </button>
        </div>
      ) : (
        <Button
          variant="add"
          onClick={onAdd}
          busy={mutation.isPending}
          aria-label={`Add ${product.name} to cart`}
        >
          Add
        </Button>
      )}
      <span
        className={`sr-status cart-toast${message?.error ? ' error-text' : ''}`}
        role="status"
        aria-live="polite"
      >
        {message?.text}
      </span>
    </div>
  );
}
