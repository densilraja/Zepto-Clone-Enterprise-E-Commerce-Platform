import { Link } from 'react-router';
import type { Product } from '@/api/types';
import { discountPercent } from '@/lib/catalog';
import { formatMoney } from '@/lib/format';
import { AddToCartButton } from './AddToCartButton';
import { ProductImage } from './ProductImage';

/** Product tile for the catalogue grid. */
export function ProductCard({ product }: { product: Product }) {
  const off = discountPercent(product.price, product.effectivePrice);
  const lowStock = product.inStock && product.availableQuantity <= 5;
  return (
    <article className={`product-card${product.inStock ? '' : ' sold-out'}`}>
      <Link to={`/products/${product.id}`} className="product-link">
        <div className="product-media">
          <ProductImage
            src={product.images[0]?.url}
            alt={product.name}
            categoryId={product.categoryId}
            categoryName={product.categoryName}
          />
          {off > 0 ? <span className="off-badge">{off}% OFF</span> : null}
        </div>
        <span className="eta-chip">
          <span aria-hidden="true">⏱</span> 10 mins
        </span>
        <h3>{product.name}</h3>
      </Link>
      {product.unit ? <p className="unit">{product.unit}</p> : <p className="unit">&nbsp;</p>}
      {lowStock ? <p className="low-stock">Hurry, only {product.availableQuantity} left</p> : null}
      <div className="product-foot">
        <p className="price">
          <strong>{formatMoney(product.effectivePrice)}</strong>
          {off > 0 ? (
            <s aria-label={`was ${formatMoney(product.price)}`}>{formatMoney(product.price)}</s>
          ) : null}
        </p>
        <AddToCartButton product={product} />
      </div>
    </article>
  );
}
