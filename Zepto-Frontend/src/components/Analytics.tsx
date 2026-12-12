import type { DailySales, SalesSummary, StatusCount, TopProduct } from '@/api/types';
import { formatDate, formatMoney, humanize } from '@/lib/format';

interface RangePickerProps {
  value: { from: string; to: string };
  onChange: (value: { from: string; to: string }) => void;
}

/** From/to date inputs for reports. */
export function RangePicker({ value, onChange }: RangePickerProps) {
  return (
    <div className="range" role="group" aria-label="Report period">
      <label>
        From{' '}
        <input
          type="date"
          value={value.from}
          max={value.to}
          onChange={(e) => {
            onChange({ ...value, from: e.target.value });
          }}
        />
      </label>
      <label>
        To{' '}
        <input
          type="date"
          value={value.to}
          min={value.from}
          onChange={(e) => {
            onChange({ ...value, to: e.target.value });
          }}
        />
      </label>
    </div>
  );
}

/** A labelled number tile. */
export function StatTile({ label, value }: { label: string; value: string | number }) {
  return (
    <div className="card stat">
      <p className="muted">{label}</p>
      <p className="stat-value">{value}</p>
    </div>
  );
}

/** Revenue, orders, average order value and units for the period. */
export function SalesTiles({ sales }: { sales: SalesSummary }) {
  return (
    <>
      <StatTile label="Revenue" value={formatMoney(sales.revenue)} />
      <StatTile label="Orders" value={sales.orders} />
      <StatTile label="Average order" value={formatMoney(sales.averageOrderValue)} />
      <StatTile label="Units sold" value={sales.unitsSold} />
    </>
  );
}

/** Daily revenue as bars with an accessible table behind them. */
export function SalesChart({ days }: { days: DailySales[] }) {
  const max = Math.max(1, ...days.map((d) => d.revenue));
  return (
    <figure className="card chart">
      <figcaption>Daily revenue</figcaption>
      <div className="bars" aria-hidden="true">
        {days.map((d) => (
          <div
            key={d.date}
            className="bar"
            style={{ height: `${(d.revenue / max) * 100}%` }}
            title={`${formatDate(d.date)}: ${formatMoney(d.revenue)}`}
          />
        ))}
      </div>
      <details>
        <summary>Show as table</summary>
        <table className="table">
          <thead>
            <tr>
              <th scope="col">Date</th>
              <th scope="col">Orders</th>
              <th scope="col">Revenue</th>
            </tr>
          </thead>
          <tbody>
            {days.map((d) => (
              <tr key={d.date}>
                <td>{formatDate(d.date)}</td>
                <td>{d.orders}</td>
                <td>{formatMoney(d.revenue)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}

/** Best sellers by revenue. */
export function TopProductsTable({ products }: { products: TopProduct[] }) {
  return (
    <section className="card" aria-labelledby="top-products">
      <h2 id="top-products">Top products</h2>
      {products.length === 0 ? (
        <p className="muted">No sales in this period.</p>
      ) : (
        <table className="table">
          <thead>
            <tr>
              <th scope="col">Product</th>
              <th scope="col">Units</th>
              <th scope="col">Revenue</th>
            </tr>
          </thead>
          <tbody>
            {products.map((p) => (
              <tr key={p.productId}>
                <td>{p.productName}</td>
                <td>{p.unitsSold}</td>
                <td>{formatMoney(p.revenue)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}

/** Order counts by status. */
export function StatusCounts({ counts }: { counts: StatusCount[] }) {
  return (
    <section className="card" aria-labelledby="by-status">
      <h2 id="by-status">Orders by status</h2>
      <ul className="list compact">
        {counts.map((c) => (
          <li key={c.status} className="row">
            <span>{humanize(c.status)}</span>
            <strong>{c.count}</strong>
          </li>
        ))}
      </ul>
    </section>
  );
}
