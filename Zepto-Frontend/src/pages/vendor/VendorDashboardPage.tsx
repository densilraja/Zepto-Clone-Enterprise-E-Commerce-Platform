import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { manageApi } from '@/api/manage';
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
import { Notice, PageHeader, StatusBadge } from '@/components/ui';

/** Vendor home: shop status and sales for a chosen period. */
export default function VendorDashboardPage() {
  const [range, setRange] = useState(defaultRange);
  const vendor = useQuery({ queryKey: ['vendor', 'me'], queryFn: manageApi.myVendor });
  const overview = useQuery({
    queryKey: ['vendor-overview', range],
    queryFn: () => manageApi.vendorOverview(range),
  });
  const sales = useQuery({
    queryKey: ['vendor-sales', range],
    queryFn: () => manageApi.vendorSales(range),
  });
  const top = useQuery({
    queryKey: ['vendor-top', range],
    queryFn: () => manageApi.vendorTopProducts(range),
  });

  return (
    <div className="stack">
      <PageHeader
        title={vendor.data?.shopName ?? 'Dashboard'}
        actions={<RangePicker value={range} onChange={setRange} />}
      />
      {vendor.data && vendor.data.status !== 'APPROVED' ? (
        <Notice>
          Your shop is <StatusBadge status={vendor.data.status} />
          {vendor.data.rejectionReason ? `: ${vendor.data.rejectionReason}` : '.'}
        </Notice>
      ) : null}
      <QueryBoundary query={overview}>
        {(o) => (
          <>
            <div className="tiles">
              <SalesTiles sales={o.sales} />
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
