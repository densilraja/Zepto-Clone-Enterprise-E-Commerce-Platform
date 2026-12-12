import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { manageApi } from '@/api/manage';
import type { Inventory, InventoryStatus } from '@/api/types';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  PageHeader,
  Pagination,
  StatusBadge,
} from '@/components/ui';

/** One row with an inline stock editor. */
function InventoryRow({ item, onSaved }: { item: Inventory; onSaved: () => Promise<unknown> }) {
  const [total, setTotal] = useState(String(item.totalQuantity));
  const [threshold, setThreshold] = useState(String(item.lowStockThreshold));
  const [warehouse, setWarehouse] = useState(item.warehouse ?? '');
  const save = useMutation({
    mutationFn: () =>
      manageApi.updateInventory(item.productId, {
        totalQuantity: Number(total),
        lowStockThreshold: Number(threshold),
        warehouse: warehouse.trim(),
      }),
    onSuccess: onSaved,
  });
  const onSubmit = (event: SyntheticEvent) => {
    event.preventDefault();
    save.mutate();
  };
  return (
    <tr>
      <td>{item.productName}</td>
      <td>
        <StatusBadge status={item.status} />
      </td>
      <td>{item.reservedQuantity}</td>
      <td>{item.availableQuantity}</td>
      <td colSpan={2}>
        <form
          onSubmit={onSubmit}
          className="inline-form"
          aria-label={`Stock for ${item.productName}`}
        >
          <label>
            Total{' '}
            <input
              type="number"
              min={item.reservedQuantity}
              value={total}
              onChange={(e) => {
                setTotal(e.target.value);
              }}
            />
          </label>
          <label>
            Low at{' '}
            <input
              type="number"
              min={0}
              value={threshold}
              onChange={(e) => {
                setThreshold(e.target.value);
              }}
            />
          </label>
          <label>
            Warehouse{' '}
            <input
              required
              maxLength={100}
              value={warehouse}
              onChange={(e) => {
                setWarehouse(e.target.value);
              }}
            />
          </label>
          <Button type="submit" variant="secondary" busy={save.isPending}>
            Save
          </Button>
        </form>
        {save.isError ? <ErrorAlert error={save.error} /> : null}
      </td>
    </tr>
  );
}

const FILTERS: { value: InventoryStatus | ''; label: string }[] = [
  { value: '', label: 'All' },
  { value: 'LOW_STOCK', label: 'Low stock' },
  { value: 'OUT_OF_STOCK', label: 'Out of stock' },
  { value: 'IN_STOCK', label: 'In stock' },
];

/** Stock levels with a status filter. */
export default function InventoryPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<InventoryStatus | ''>('');
  const inventory = useQuery({
    queryKey: ['inventory', page, status],
    queryFn: () => manageApi.inventory(page, status || undefined),
    placeholderData: keepPreviousData,
  });
  return (
    <div className="stack">
      <PageHeader
        title="Inventory"
        actions={
          <label>
            Show{' '}
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as InventoryStatus | '');
                setPage(0);
              }}
            >
              {FILTERS.map((f) => (
                <option key={f.value} value={f.value}>
                  {f.label}
                </option>
              ))}
            </select>
          </label>
        }
      />
      <QueryBoundary query={inventory}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="Nothing to show" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Product</th>
                    <th scope="col">Status</th>
                    <th scope="col">Reserved</th>
                    <th scope="col">Available</th>
                    <th scope="col" colSpan={2}>
                      Update
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((item) => (
                    <InventoryRow
                      key={item.id}
                      item={item}
                      onSaved={() => queryClient.invalidateQueries({ queryKey: ['inventory'] })}
                    />
                  ))}
                </tbody>
              </table>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )
        }
      </QueryBoundary>
    </div>
  );
}
