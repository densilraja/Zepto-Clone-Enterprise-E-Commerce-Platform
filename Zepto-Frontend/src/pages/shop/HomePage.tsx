import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { useSearchParams } from 'react-router';
import { shopApi } from '@/api/shop';
import { ProductCard } from '@/components/ProductCard';
import { QueryBoundary } from '@/components/QueryBoundary';
import { EmptyState, Pagination } from '@/components/ui';

/** Catalogue: search box, category chips and a paged product grid. State lives in the URL. */
export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const categoryId = params.get('category') ? Number(params.get('category')) : undefined;
  const page = Number(params.get('page') ?? '0');
  const [draft, setDraft] = useState(q);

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
  const onSearch = (event: SyntheticEvent) => {
    event.preventDefault();
    update({ q: draft.trim() || undefined, page: undefined });
  };

  return (
    <div className="stack">
      <section className="hero">
        <h1>Groceries delivered in minutes</h1>
        <form role="search" onSubmit={onSearch} className="search">
          <label htmlFor="search" className="sr-only">
            Search products
          </label>
          <input
            id="search"
            type="search"
            placeholder="Search for milk, bread, fruit…"
            value={draft}
            onChange={(e) => {
              setDraft(e.target.value);
            }}
          />
          <button type="submit" className="btn btn-primary">
            Search
          </button>
        </form>
      </section>

      <nav aria-label="Categories" className="chips">
        <button
          type="button"
          className={`chip${categoryId === undefined ? ' active' : ''}`}
          aria-pressed={categoryId === undefined}
          onClick={() => {
            update({ category: undefined, page: undefined });
          }}
        >
          All
        </button>
        {categories.data?.map((c) => (
          <button
            key={c.id}
            type="button"
            className={`chip${categoryId === c.id ? ' active' : ''}`}
            aria-pressed={categoryId === c.id}
            onClick={() => {
              update({ category: String(c.id), page: undefined });
            }}
          >
            {c.name}
          </button>
        ))}
      </nav>

      <QueryBoundary query={products} loadingLabel="Loading products…">
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No products found">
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
    </div>
  );
}
