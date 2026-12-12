import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { shopApi } from '@/api/shop';
import { AddToCartButton } from '@/components/AddToCartButton';
import { QueryBoundary } from '@/components/QueryBoundary';
import { formatMoney } from '@/lib/format';

/** Product details with images, price and stock. */
export default function ProductPage() {
  const id = Number(useParams().productId);
  const product = useQuery({ queryKey: ['product', id], queryFn: () => shopApi.product(id) });
  return (
    <QueryBoundary query={product}>
      {(p) => (
        <article className="product-detail">
          <div className="gallery">
            {p.images.length > 0 ? (
              p.images.map((img, i) => (
                <img
                  key={img.id}
                  src={img.url}
                  alt={`${p.name} (${i + 1} of ${p.images.length})`}
                />
              ))
            ) : (
              <div className="img-placeholder large" aria-hidden="true">
                🛒
              </div>
            )}
          </div>
          <div className="stack">
            <Link to={`/?category=${p.categoryId}`} className="muted">
              {p.categoryName}
            </Link>
            <h1>{p.name}</h1>
            {p.brand ? <p className="muted">by {p.brand}</p> : null}
            <p className="price large">
              <strong>{formatMoney(p.effectivePrice)}</strong>
              {p.effectivePrice < p.price ? <s className="muted">{formatMoney(p.price)}</s> : null}
              {p.unit ? <span className="muted"> · {p.unit}</span> : null}
            </p>
            <p>{p.inStock ? `${p.availableQuantity} in stock` : 'Out of stock'}</p>
            {p.description ? <p>{p.description}</p> : null}
            <AddToCartButton product={p} />
          </div>
        </article>
      )}
    </QueryBoundary>
  );
}
