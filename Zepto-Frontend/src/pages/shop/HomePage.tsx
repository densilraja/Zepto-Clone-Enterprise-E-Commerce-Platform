import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { shopApi } from '@/api/shop';
import type { Product } from '@/api/types';
import { Icon } from '@/components/Icon';
import { ProductCard } from '@/components/product/ProductCard';
import { QueryBoundary } from '@/components/QueryBoundary';
import { EmptyState, Pagination, ProductGridSkeleton } from '@/components/ui';
import { categoryEmoji, categoryTint, discountPercent } from '@/lib/catalog';

const PROMO_TONES = ['green', 'blue', 'amber'] as const;

type SortOption = 'default' | 'price-asc' | 'price-desc' | 'discount';

function sortProducts(list: readonly Product[], sort: SortOption): Product[] {
  const copy = [...list];
  if (sort === 'price-asc') {
    return copy.sort((a, b) => a.effectivePrice - b.effectivePrice);
  }
  if (sort === 'price-desc') {
    return copy.sort((a, b) => b.effectivePrice - a.effectivePrice);
  }
  if (sort === 'discount') {
    return copy.sort(
      (a, b) =>
        discountPercent(b.price, b.effectivePrice) - discountPercent(a.price, a.effectivePrice),
    );
  }
  return copy;
}

/**
 * Catalogue: category strip, Zepto hero, deal carousel, filter/sort toolbar, and paged grid.
 * The search box lives in the header; search, category, inStock and page live in the URL.
 */
export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const [sort, setSort] = useState<SortOption>('default');
  const q = params.get('q') ?? '';
  const categoryId = params.get('category') ? Number(params.get('category')) : undefined;
  const inStockOnly = params.get('inStock') === 'true';
  const page = Number(params.get('page') ?? '0');

  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: shopApi.categories,
    staleTime: 5 * 60_000,
  });
  const products = useQuery({
    queryKey: ['products', { q, categoryId, inStock: inStockOnly || undefined, page }],
    queryFn: () =>
      shopApi.products({
        q,
        categoryId,
        inStock: inStockOnly ? true : undefined,
        page,
        size: 20,
      }),
    placeholderData: keepPreviousData,
  });

  const update = (next: Record<string, string | undefined>) => {
    const merged = new URLSearchParams(params);
    Object.entries(next).forEach(([key, value]) => {
      if (value) {
        merged.set(key, value);
      } else {
        merged.delete(key);
      }
    });
    setParams(merged);
  };

  const activeCategory = categories.data?.find((c) => c.id === categoryId);
  const isUnfilteredHome = !q && !activeCategory && !inStockOnly && page === 0;
  let listTitle = 'All products';
  if (q) {
    listTitle = `Results for “${q}”`;
  } else if (activeCategory) {
    listTitle = activeCategory.name;
  }

  const topDeals =
    isUnfilteredHome && products.data
      ? [...products.data.content]
          .filter((p) => p.inStock && discountPercent(p.price, p.effectivePrice) >= 10)
          .sort(
            (a, b) =>
              discountPercent(b.price, b.effectivePrice) -
              discountPercent(a.price, a.effectivePrice),
          )
          .slice(0, 6)
      : [];

  return (
    <div className="stack-lg">
      <section aria-labelledby="cat-title" className="category-strip">
        <h2 id="cat-title" className="sr-only">
          Shop by category
        </h2>
        <nav aria-label="Categories" className="category-rail">
          <button
            type="button"
            className={`category-tile${categoryId === undefined ? ' active' : ''}`}
            aria-pressed={categoryId === undefined}
            onClick={() => {
              update({ category: undefined, page: undefined });
            }}
          >
            <span
              className="category-art"
              aria-hidden="true"
              style={{ background: 'linear-gradient(145deg, #f4f0ff 0%, #e5dbff 100%)' }}
            >
              🛒
            </span>
            <span className="category-name">All</span>
          </button>
          {categories.data?.map((c) => (
            <button
              key={c.id}
              type="button"
              className={`category-tile${categoryId === c.id ? ' active' : ''}`}
              aria-pressed={categoryId === c.id}
              onClick={() => {
                update({ category: String(c.id), page: undefined });
              }}
            >
              <span
                className="category-art"
                aria-hidden="true"
                style={{ background: categoryTint(c.id) }}
              >
                {categoryEmoji(c.name)}
              </span>
              <span className="category-name">{c.name}</span>
            </button>
          ))}
        </nav>
      </section>

      {isUnfilteredHome ? (
        <section className="hero" aria-labelledby="hero-title">
          <div className="hero-top">
            <div className="hero-copy">
              <p className="hero-kicker">
                <Icon name="bolt" size={14} /> SUPERFAST 10-MINUTE DELIVERY
              </p>
              <h1 id="hero-title">Groceries delivered in minutes</h1>
              <p className="hero-sub">
                Fresh produce, daily dairy, artisan bakery and snacks from neighbourhood dark stores
                — at your doorstep before the kettle boils.
              </p>
              <div className="hero-badges">
                <span>
                  <Icon name="clock" size={14} /> 10-min express
                </span>
                <span>
                  <Icon name="percent" size={14} /> Everyday low prices
                </span>
                <span>
                  <Icon name="shield" size={14} /> Freshness guaranteed
                </span>
              </div>
            </div>
            {products.data && categories.data ? (
              <div className="hero-visual" aria-hidden="true">
                <div className="hero-stat-card">
                  <span className="hero-stat-num">{products.data.totalElements}</span>
                  <span className="hero-stat-label">Products in store</span>
                </div>
                <div className="hero-stat-card accent">
                  <span className="hero-stat-num">{categories.data.length}</span>
                  <span className="hero-stat-label">Categories live</span>
                </div>
              </div>
            ) : null}
          </div>
          {categories.data && categories.data.length > 0 ? (
            <ul className="promo-row" aria-label="Featured categories">
              {categories.data.slice(0, 3).map((cat, idx) => (
                <li
                  key={cat.id}
                  className={`promo promo-${PROMO_TONES[idx % PROMO_TONES.length] ?? 'green'}`}
                >
                  <button
                    type="button"
                    className="promo-btn"
                    onClick={() => {
                      update({ category: String(cat.id), page: undefined });
                    }}
                  >
                    <div className="promo-copy">
                      <span className="promo-kicker">EXPLORE CATEGORY</span>
                      <strong>{cat.name}</strong>
                      <span>{cat.description ?? 'Freshly stocked and ready to deliver'}</span>
                    </div>
                    <span className="promo-emoji" aria-hidden="true">
                      {categoryEmoji(cat.name)}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          ) : null}
        </section>
      ) : null}

      {topDeals.length >= 3 ? (
        <section aria-labelledby="deals-title" className="stack deals-section">
          <div className="section-head">
            <div className="section-title-group">
              <span className="deal-pill">
                <Icon name="sparkle" size={13} /> SUPER SAVER
              </span>
              <h2 id="deals-title" className="section-title">
                Top Deals &amp; Best Savings
              </h2>
            </div>
            <button
              type="button"
              className="link-btn"
              onClick={() => {
                setSort('discount');
                document.getElementById('list-title')?.scrollIntoView({ behavior: 'smooth' });
              }}
            >
              See all deals <Icon name="chevronRight" size={15} />
            </button>
          </div>
          <div className="deals-rail">
            {topDeals.map((p) => (
              <ProductCard key={`deal-${String(p.id)}`} product={p} />
            ))}
          </div>
        </section>
      ) : null}

      <section aria-labelledby="list-title" className="stack">
        <div className="catalog-toolbar">
          <div className="section-title-group">
            <h2 id="list-title" className="section-title">
              {listTitle}
            </h2>
            {products.data ? (
              <span className="count-pill">{products.data.totalElements} items</span>
            ) : null}
          </div>
          <div className="toolbar-controls">
            <button
              type="button"
              className={`filter-chip${inStockOnly ? ' active' : ''}`}
              aria-pressed={inStockOnly}
              onClick={() => {
                update({ inStock: inStockOnly ? undefined : 'true', page: undefined });
              }}
            >
              <Icon name="check" size={14} /> In stock only
            </button>
            <label className="sort-control">
              <span className="sr-only">Sort products</span>
              <select
                aria-label="Sort products"
                value={sort}
                onChange={(e) => {
                  setSort(e.target.value as SortOption);
                }}
              >
                <option value="default">Sort: Relevance</option>
                <option value="price-asc">Price: Low to High</option>
                <option value="price-desc">Price: High to Low</option>
                <option value="discount">Highest Discount</option>
              </select>
            </label>
            {q || activeCategory || inStockOnly ? (
              <button
                type="button"
                className="link-btn"
                onClick={() => {
                  setSort('default');
                  update({
                    q: undefined,
                    category: undefined,
                    inStock: undefined,
                    page: undefined,
                  });
                }}
              >
                Clear filters
              </button>
            ) : null}
          </div>
        </div>
        <QueryBoundary
          query={products}
          loadingLabel="Loading products…"
          fallback={<ProductGridSkeleton />}
        >
          {(data) =>
            data.content.length === 0 ? (
              <EmptyState title="No products found" icon="🔍">
                <p>Try a different search or category.</p>
              </EmptyState>
            ) : (
              <>
                <div className="product-grid">
                  {sortProducts(data.content, sort).map((p) => (
                    <ProductCard key={p.id} product={p} />
                  ))}
                </div>
                <Pagination
                  page={data.page}
                  totalPages={data.totalPages}
                  onChange={(next) => {
                    update({ page: String(next) });
                  }}
                />
              </>
            )
          }
        </QueryBoundary>
      </section>
    </div>
  );
}
