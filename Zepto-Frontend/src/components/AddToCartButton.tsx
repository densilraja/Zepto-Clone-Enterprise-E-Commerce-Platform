import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useLocation, useNavigate } from 'react-router';
import { errorMessage } from '@/api/http';
import { shopApi } from '@/api/shop';
import type { Product } from '@/api/types';
import { useAuthStore } from '@/store/authStore';
import { Button } from './ui';
import { useState } from 'react';

/** Adds one unit to the cart; sends guests to sign in first. */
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
  const [message, setMessage] = useState<string | null>(null);
  const mutation = useMutation({
    mutationFn: () => shopApi.addToCart(product.id, quantity),
    onSuccess: (cart) => {
      queryClient.setQueryData(['cart'], cart);
      setMessage('Added to cart');
    },
    onError: (error) => {
      setMessage(errorMessage(error));
    },
  });

  if (!product.inStock) {
    return <p className="muted">Out of stock</p>;
  }
  const onClick = () => {
    if (!user) {
      void navigate('/login', { state: { from: location.pathname } });
      return;
    }
    if (user.role !== 'USER') {
      setMessage('Only customer accounts can shop.');
      return;
    }
    mutation.mutate();
  };
  return (
    <div className="add-to-cart">
      <Button
        onClick={onClick}
        busy={mutation.isPending}
        aria-label={`Add ${product.name} to cart`}
      >
        Add
      </Button>
      <span className="sr-status" role="status" aria-live="polite">
        {message}
      </span>
    </div>
  );
}
