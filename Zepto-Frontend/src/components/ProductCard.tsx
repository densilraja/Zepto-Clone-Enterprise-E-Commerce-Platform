import { Link } from 'react-router';
import type { Product } from '@/api/types';
import { formatMoney } from '@/lib/format';
import { AddToCartButton } from './AddToCartButton';

/** Product tile for the catalogue grid. */
export function ProductCard({ product }: { product: Product }) {
  const image = product.images[0]?.url;
  const discounted = product.discountPrice != null && product.discountPrice < product.price;
  return (
    <article className="card product-card">
      <Link to={`/products/${product.id}`} className="product-link">
        {image ? (
          <img src={image} alt={product.name} loading="lazy" width={160} height={160} />
        ) : (
          <div className="img-placeholder" aria-hidden="true">
            🛒
          </div>
        )}
        <h3>{product.name}</h3>
      </Link>
      {product.unit ? <p className="muted">{product.unit}</p> : null}
      <p className="price">
        <strong>{formatMoney(product.effectivePrice)}</strong>
        {discounted ? (
          <s className="muted" aria-label={`was ${formatMoney(product.price)}`}>
            {formatMoney(product.price)}
          </s>
        ) : null}
      </p>
      <AddToCartButton product={product} />
    </article>
  );
}
