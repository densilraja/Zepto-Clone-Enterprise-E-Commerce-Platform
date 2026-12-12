import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router';
import { shopApi } from '@/api/shop';
import { Icon } from '@/components/Icon';
import { ProductCard } from '@/components/ProductCard';
import { QueryBoundary } from '@/components/QueryBoundary';
import { EmptyState, Pagination } from '@/components/ui';
import { categoryEmoji, categoryTint } from '@/lib/catalog';

const PROMOS = [
  {
    title: 'Fresh fruits & veggies',
    text: 'Farm fresh, picked every morning',
    emoji: '🥬',
    tone: 'green',
  },
  {
    title: 'Daily essentials',
    text: 'Milk, bread and eggs at your door',
    emoji: '🥛',
    tone: 'blue',
  },
  { title: 'Snack attack', text: 'Up to 30% off on munchies', emoji: '🍿', tone: 'amber' },
] as const;

/**
 * Catalogue: hero, category rail and a paged product grid. The search box lives in the header;
 * search, category and page all live in the URL.
 */
export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const categoryId = params.get('category') ? Number(params.get('category')) : undefined;
  const page = Number(params.get('page') ?? '0');

  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: shopApi.categories,
    staleTime: 5 * 60_000,
  });
  const products = useQuery({
    queryKey: ['products', { q, categoryId, page }],
    queryFn: () => shopApi.products({ q, categoryId, page, size: 20 }),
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
  let listTitle = 'All products';
  if (q) {
    listTitle = `Results for “${q}”`;
  } else if (activeCategory) {
    listTitle = activeCategory.name;
  }

  return (
    <div className="stack-lg">
      <section className="hero" aria-labelledby="hero-title">
        <div className="hero-copy">
          <p className="hero-kicker">
            <Icon name="bolt" size={16} /> Superfast delivery
          </p>
          <h1 id="hero-title">Groceries delivered in minutes</h1>
          <p className="hero-sub">
            Fresh produce, daily essentials and snacks from stores near you, at your door before the
            kettle boils.
          </p>
        </div>
        <ul className="promo-row" aria-label="Offers">
          {PROMOS.map((promo) => (
            <li key={promo.title} className={`promo promo-${promo.tone}`}>
              <div>
                <strong>{promo.title}</strong>
                <span>{promo.text}</span>
              </div>
              <span className="promo-emoji" aria-hidden="true">
                {promo.emoji}
              </span>
            </li>
          ))}
        </ul>
      </section>

      <section aria-labelledby="cat-title" className="stack">
        <h2 id="cat-title" className="section-title">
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
            <span className="category-art" aria-hidden="true" style={{ background: '#f0ecff' }}>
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

      <section aria-labelledby="list-title" className="stack">
        <div className="section-head">
          <h2 id="list-title" className="section-title">
            {listTitle}
          </h2>
          {q || activeCategory ? (
            <button
              type="button"
              className="link-btn"
              onClick={() => {
                update({ q: undefined, category: undefined, page: undefined });
              }}
            >
              Clear filters
            </button>
          ) : null}
        </div>
        <QueryBoundary query={products} loadingLabel="Loading products…">
          {(data) =>
            data.content.length === 0 ? (
              <EmptyState title="No products found" icon="🔍">
                <p>Try a different search or category.</p>
              </EmptyState>
            ) : (
              <>
                <div className="product-grid">
                  {data.content.map((p) => (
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
