import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { manageApi } from '@/api/manage';
import type { Product } from '@/api/types';
import { Modal } from '@/components/Modal';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, EmptyState, ErrorAlert, PageHeader, Pagination } from '@/components/ui';
import { formatMoney } from '@/lib/format';
import { ProductForm } from './ProductForm';
import { ProductImages } from './ProductImages';

/** Product list for vendors (their own) and admins (all), with create, edit, images and delete. */
export default function ManageProductsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [q, setQ] = useState('');
  const [draft, setDraft] = useState('');
  const [editing, setEditing] = useState<Product | 'new' | null>(null);
  const [imagesFor, setImagesFor] = useState<number | null>(null);
  const products = useQuery({
    queryKey: ['manage-products', page, q],
    queryFn: () => manageApi.products(page, q || undefined),
    placeholderData: keepPreviousData,
  });
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['manage-products'] });
  const remove = useMutation({ mutationFn: manageApi.deleteProduct, onSuccess: refresh });
  const imagesProduct = products.data?.content.find((p) => p.id === imagesFor);

  const onSearch = (event: SyntheticEvent) => {
    event.preventDefault();
    setPage(0);
    setQ(draft.trim());
  };

  return (
    <div className="stack">
      <PageHeader
        title="Products"
        actions={
          <Button
            onClick={() => {
              setEditing('new');
            }}
          >
            New product
          </Button>
        }
      />
      <form role="search" onSubmit={onSearch} className="inline-form">
        <label htmlFor="product-search">Search</label>
        <input
          id="product-search"
          type="search"
          value={draft}
          onChange={(e) => {
            setDraft(e.target.value);
          }}
        />
        <Button type="submit" variant="secondary">
          Search
        </Button>
      </form>
      {remove.isError ? <ErrorAlert error={remove.error} /> : null}
      <QueryBoundary query={products}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No products yet" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Name</th>
                    <th scope="col">Category</th>
                    <th scope="col">Price</th>
                    <th scope="col">Stock</th>
                    <th scope="col">Visible</th>
                    <th scope="col">
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <tr key={p.id}>
                      <td>{p.name}</td>
                      <td>{p.categoryName}</td>
                      <td>{formatMoney(p.effectivePrice)}</td>
                      <td>{p.availableQuantity}</td>
                      <td>{p.active ? 'Yes' : 'No'}</td>
                      <td className="actions">
                        <Button
                          variant="ghost"
                          onClick={() => {
                            setEditing(p);
                          }}
                          aria-label={`Edit ${p.name}`}
                        >
                          Edit
                        </Button>
                        <Button
                          variant="ghost"
                          onClick={() => {
                            setImagesFor(p.id);
                          }}
                          aria-label={`Images of ${p.name}`}
                        >
                          Images
                        </Button>
                        <Button
                          variant="ghost"
                          onClick={() => {
                            remove.mutate(p.id);
                          }}
                          aria-label={`Delete ${p.name}`}
                        >
                          Delete
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )
        }
      </QueryBoundary>
      <Modal
        title={editing === 'new' ? 'New product' : 'Edit product'}
        open={editing !== null}
        onClose={() => {
          setEditing(null);
        }}
      >
        <ProductForm
          initial={editing === 'new' || editing === null ? undefined : editing}
          onCancel={() => {
            setEditing(null);
          }}
          onSubmit={async (values) => {
            if (editing === 'new' || editing === null) {
              await manageApi.createProduct(values);
            } else {
              await manageApi.updateProduct(editing.id, values);
            }
            await refresh();
            setEditing(null);
          }}
        />
      </Modal>
      <Modal
        title="Product images"
        open={imagesProduct !== undefined}
        onClose={() => {
          setImagesFor(null);
        }}
      >
        {imagesProduct ? <ProductImages product={imagesProduct} /> : null}
      </Modal>
    </div>
  );
}
