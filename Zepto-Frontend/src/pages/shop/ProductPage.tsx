import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { shopApi } from '@/api/shop';
import type { Product } from '@/api/types';
import { Icon } from '@/components/Icon';
import { AddToCartButton } from '@/components/product/AddToCartButton';
import { ProductImage } from '@/components/product/ProductImage';
import { QueryBoundary } from '@/components/QueryBoundary';
import { discountPercent } from '@/lib/catalog';
import { formatMoney } from '@/lib/format';
import { NotFoundPage } from '@/pages/StatusPages';

/** Main image with a row of thumbnails to switch between photos. */
function Gallery({ product }: { product: Product }) {
  const [active, setActive] = useState(0);
  const [failed, setFailed] = useState<readonly number[]>([]);
  const images = product.images.filter((img) => !failed.includes(img.id));
  const current = images[active] ?? images[0];
  return (
    <div className="gallery card">
      {current ? (
        <img
          className="gallery-main"
          src={current.url}
          alt={`${product.name} (${String(images.indexOf(current) + 1)} of ${String(images.length)})`}
          onError={() => {
            setFailed((ids) => [...ids, current.id]);
            setActive(0);
          }}
        />
      ) : (
        <ProductImage
          src={undefined}
          alt={product.name}
          productName={product.name}
          categoryId={product.categoryId}
          categoryName={product.categoryName}
          size="large"
        />
      )}
      {images.length > 1 ? (
        <ul className="thumbs" aria-label="More photos">
          {images.map((img, i) => (
            <li key={img.id}>
              <button
                type="button"
                className={i === active ? 'active' : undefined}
                aria-label={`Show photo ${String(i + 1)}`}
                aria-pressed={i === active}
                onClick={() => {
                  setActive(i);
                }}
              >
                <img src={img.url} alt="" />
              </button>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}

/** Product details with images, price and stock. */
export default function ProductPage() {
  const id = Number(useParams().productId);
  const validId = Number.isInteger(id) && id > 0;
  const product = useQuery({
    queryKey: ['product', id],
    queryFn: () => shopApi.product(id),
    enabled: validId,
  });
  if (!validId) {
    return <NotFoundPage />;
  }
  return (
    <QueryBoundary query={product}>
      {(p) => {
        const off = discountPercent(p.price, p.effectivePrice);
        return (
          <div className="stack">
            <nav aria-label="Breadcrumb" className="breadcrumb">
              <ol>
                <li>
                  <Link to="/">Home</Link>
                </li>
                <li>
                  <Link to={`/?category=${String(p.categoryId)}`}>{p.categoryName}</Link>
                </li>
                <li aria-current="page">{p.name}</li>
              </ol>
            </nav>
            <article className="product-detail">
              <Gallery product={p} />
              <div className="product-info card">
                <div className="pdp-top-meta">
                  {p.brand ? <p className="brand-line">{p.brand}</p> : null}
                  <span className="eta-chip">
                    <Icon name="bolt" size={12} /> 10 MINS
                  </span>
                </div>
                <h1>{p.name}</h1>
                {p.unit ? <p className="unit">{p.unit}</p> : null}
                <div className="price-block">
                  <p className="price large">
                    <strong>{formatMoney(p.effectivePrice)}</strong>
                    {off > 0 ? <s>{formatMoney(p.price)}</s> : null}
                    {off > 0 ? <span className="save-pill">{off}% OFF</span> : null}
                  </p>
                  <p className="muted small">
                    Inclusive of all taxes
                    {off > 0 ? ` · You save ${formatMoney(p.price - p.effectivePrice)}` : ''}
                  </p>
                </div>
                <p className={p.inStock ? 'stock in' : 'stock out'}>
                  {p.inStock ? `${String(p.availableQuantity)} in stock` : 'Out of stock'}
                </p>
                <div className="buy-row">
                  <AddToCartButton product={p} />
                </div>
                <div className="pdp-section">
                  <h2 className="pdp-subtitle">Why shop from Zepto?</h2>
                  <ul className="perks">
                    <li>
                      <Icon name="clock" size={18} />
                      <span>
                        <strong>Superfast 10-min delivery</strong>
                        Dispatched from the nearest store to your door in minutes
                      </span>
                    </li>
                    <li>
                      <Icon name="percent" size={18} />
                      <span>
                        <strong>Best prices &amp; offers</strong>
                        Direct-from-source pricing with instant coupon savings
                      </span>
                    </li>
                    <li>
                      <Icon name="shield" size={18} />
                      <span>
                        <strong>Quality assured</strong>
                        Sourced from trusted sellers{p.vendorName ? ` like ${p.vendorName}` : ''}
                      </span>
                    </li>
                  </ul>
                </div>
                <dl className="pdp-specs">
                  <div>
                    <dt>Category</dt>
                    <dd>{p.categoryName}</dd>
                  </div>
                  {p.unit ? (
                    <div>
                      <dt>Pack size</dt>
                      <dd>{p.unit}</dd>
                    </div>
                  ) : null}
                  {p.brand ? (
                    <div>
                      <dt>Brand</dt>
                      <dd>{p.brand}</dd>
                    </div>
                  ) : null}
                  {p.vendorName ? (
                    <div>
                      <dt>Sold by</dt>
                      <dd>{p.vendorName}</dd>
                    </div>
                  ) : null}
                </dl>
                {p.description ? (
                  <section aria-labelledby="about" className="about">
                    <h2 id="about">About this product</h2>
                    <p>{p.description}</p>
                  </section>
                ) : null}
              </div>
            </article>
          </div>
        );
      }}
    </QueryBoundary>
  );
}
