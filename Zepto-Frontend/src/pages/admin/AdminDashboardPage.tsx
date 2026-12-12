import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { adminApi } from '@/api/admin';
import {
  RangePicker,
  SalesChart,
  SalesTiles,
  StatTile,
  StatusCounts,
  TopProductsTable,
} from '@/components/Analytics';
import { defaultRange } from '@/lib/format';
import { QueryBoundary } from '@/components/QueryBoundary';
import { PageHeader } from '@/components/ui';

/** Platform-wide sales, customers and vendor queue. */
export default function AdminDashboardPage() {
  const [range, setRange] = useState(defaultRange);
  const overview = useQuery({
    queryKey: ['admin-overview', range],
    queryFn: () => adminApi.overview(range),
  });
  const sales = useQuery({
    queryKey: ['admin-sales', range],
    queryFn: () => adminApi.sales(range),
  });
  const top = useQuery({
    queryKey: ['admin-top', range],
    queryFn: () => adminApi.topProducts(range),
  });
  return (
    <div className="stack">
      <PageHeader title="Dashboard" actions={<RangePicker value={range} onChange={setRange} />} />
      <QueryBoundary query={overview}>
        {(o) => (
          <>
            <div className="tiles">
              <SalesTiles sales={o.sales} />
              <StatTile label="Customers" value={o.customers} />
              <StatTile label="Vendors awaiting approval" value={o.pendingVendors} />
              <StatTile label="Low stock" value={o.lowStockProducts} />
              <StatTile label="Out of stock" value={o.outOfStockProducts} />
            </div>
            <StatusCounts counts={o.ordersByStatus} />
          </>
        )}
      </QueryBoundary>
      <QueryBoundary query={sales}>{(days) => <SalesChart days={days} />}</QueryBoundary>
      <QueryBoundary query={top}>{(list) => <TopProductsTable products={list} />}</QueryBoundary>
    </div>
  );
}
