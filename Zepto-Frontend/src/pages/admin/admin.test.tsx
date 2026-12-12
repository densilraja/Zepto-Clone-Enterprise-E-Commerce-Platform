import { screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import {
  category,
  coupon,
  delivery,
  page,
  payment,
  user as userFixture,
  vendor,
} from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('AdminDashboardPage', () => {
  it('shows platform figures', async () => {
    server.use(
      http.get(`${API}/admin/analytics/overview`, () =>
        HttpResponse.json({
          sales: { revenue: 0, orders: 0, averageOrderValue: 0, unitsSold: 0 },
          customers: 42,
          pendingVendors: 3,
          lowStockProducts: 1,
          outOfStockProducts: 0,
          ordersByStatus: [],
        }),
      ),
      http.get(`${API}/admin/analytics/sales`, () => HttpResponse.json([])),
      http.get(`${API}/admin/analytics/top-products`, () => HttpResponse.json([])),
    );
    renderRoute('/admin', { as: 'ADMIN' });
    expect(await screen.findByText('42')).toBeInTheDocument();
    expect(screen.getByText('Vendors awaiting approval')).toBeInTheDocument();
    expect(await screen.findByText('No sales in this period.')).toBeInTheDocument();
  });
});

describe('CategoriesPage', () => {
  it('creates, edits and deletes categories', async () => {
    const calls: string[] = [];
    server.use(
      http.get(`${API}/admin/categories`, () => HttpResponse.json(page([category]))),
      http.post(`${API}/admin/categories`, async ({ request }) => {
        calls.push(`create ${JSON.stringify(await request.json())}`);
        return HttpResponse.json(category, { status: 201 });
      }),
      http.put(`${API}/admin/categories/1`, () => {
        calls.push('update');
        return HttpResponse.json(category);
      }),
      http.delete(`${API}/admin/categories/1`, () => problem(409, 'Category still has products')),
    );
    const { user } = renderRoute('/admin/categories', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'New category' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Name'), 'Dairy');
    await user.type(within(dialog).getByLabelText('Image URL'), 'http://bad');
    await user.click(within(dialog).getByRole('button', { name: 'Save category' }));
    expect(
      await within(dialog).findByText('Must be an https:// or relative URL'),
    ).toBeInTheDocument();
    await user.clear(within(dialog).getByLabelText('Image URL'));
    await user.type(within(dialog).getByLabelText('Image URL'), '/img/dairy.png');
    await user.type(within(dialog).getByLabelText('Description'), 'Milk and more');
    await user.click(within(dialog).getByRole('button', { name: 'Save category' }));
    await waitFor(() => {
      expect(calls[0]).toBe(
        'create {"name":"Dairy","active":true,"description":"Milk and more","imageUrl":"/img/dairy.png"}',
      );
    });

    await user.click(await screen.findByRole('button', { name: 'Edit Fruits' }));
    await user.click(
      within(await screen.findByRole('dialog')).getByRole('button', { name: 'Save category' }),
    );
    await waitFor(() => {
      expect(calls).toContain('update');
    });

    await user.click(screen.getByRole('button', { name: 'Delete Fruits' }));
    expect(await screen.findByText('Category still has products')).toBeInTheDocument();
  });

  it('shows a duplicate name error', async () => {
    server.use(
      http.get(`${API}/admin/categories`, () => HttpResponse.json(page([]))),
      http.post(`${API}/admin/categories`, () => problem(409, 'A category with this name exists')),
    );
    const { user } = renderRoute('/admin/categories', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'New category' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Name'), 'Fruits');
    await user.type(within(dialog).getByLabelText('Image URL'), 'https://cdn.example.com/f.png');
    await user.click(within(dialog).getByRole('button', { name: 'Save category' }));
    expect(await within(dialog).findByText('A category with this name exists')).toBeInTheDocument();
  });
});

describe('CouponsPage', () => {
  it('creates a coupon with upper-cased code and deactivates one', async () => {
    const calls: unknown[] = [];
    server.use(
      http.get(`${API}/admin/coupons`, () =>
        HttpResponse.json(
          page([
            coupon(),
            coupon({
              id: 5,
              code: 'FLAT50',
              discountType: 'FIXED',
              discountValue: 50,
              active: false,
            }),
          ]),
        ),
      ),
      http.post(`${API}/admin/coupons`, async ({ request }) => {
        calls.push(await request.json());
        return HttpResponse.json(coupon(), { status: 201 });
      }),
      http.put(`${API}/admin/coupons/4`, () => {
        calls.push('update');
        return HttpResponse.json(coupon());
      }),
      http.delete(`${API}/admin/coupons/4`, () => {
        calls.push('deactivate');
        return new HttpResponse(null, { status: 204 });
      }),
    );
    const { user } = renderRoute('/admin/coupons', { as: 'ADMIN' });
    expect(await screen.findByText('10%')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'New coupon' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Code'), 'monsoon15');
    await user.type(within(dialog).getByLabelText('Discount value'), '150');
    await user.click(within(dialog).getByRole('button', { name: 'Save coupon' }));
    expect(await within(dialog).findByText('A percentage cannot exceed 100')).toBeInTheDocument();
    await user.clear(within(dialog).getByLabelText('Discount value'));
    await user.type(within(dialog).getByLabelText('Discount value'), '15');
    await user.type(within(dialog).getByLabelText('Minimum order (₹)'), '200');
    await user.type(within(dialog).getByLabelText('Expires at'), '2027-01-31T23:59');
    await user.click(within(dialog).getByRole('button', { name: 'Save coupon' }));
    await waitFor(() => {
      expect(calls[0]).toMatchObject({
        code: 'MONSOON15',
        discountValue: 15,
        minimumOrderAmount: 200,
        perUserLimit: 1,
      });
    });
    expect((calls[0] as { expiresAt: string }).expiresAt).toMatch(/^2027-0[12]-\d\dT/);

    await user.click(await screen.findByRole('button', { name: 'Edit SAVE10' }));
    await user.click(
      within(await screen.findByRole('dialog')).getByRole('button', { name: 'Save coupon' }),
    );
    await waitFor(() => {
      expect(calls).toContain('update');
    });
    await user.click(screen.getByRole('button', { name: 'Deactivate SAVE10' }));
    await waitFor(() => {
      expect(calls).toContain('deactivate');
    });
    expect(screen.queryByRole('button', { name: 'Deactivate FLAT50' })).not.toBeInTheDocument();
  });

  it('shows server errors', async () => {
    server.use(
      http.get(`${API}/admin/coupons`, () => HttpResponse.json(page([]))),
      http.post(`${API}/admin/coupons`, () => problem(409, 'Code already exists')),
    );
    const { user } = renderRoute('/admin/coupons', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'New coupon' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Code'), 'SAVE10');
    await user.type(within(dialog).getByLabelText('Discount value'), '10');
    await user.click(within(dialog).getByRole('button', { name: 'Save coupon' }));
    expect(await within(dialog).findByText('Choose an expiry date')).toBeInTheDocument();
    await user.type(within(dialog).getByLabelText('Expires at'), '2020-01-01T00:00');
    await user.click(within(dialog).getByRole('button', { name: 'Save coupon' }));
    expect(await within(dialog).findByText('Must be in the future')).toBeInTheDocument();
    await user.clear(within(dialog).getByLabelText('Expires at'));
    await user.type(within(dialog).getByLabelText('Expires at'), '2099-01-01T00:00');
    await user.click(within(dialog).getByRole('button', { name: 'Save coupon' }));
    expect(await within(dialog).findByText('Code already exists')).toBeInTheDocument();
  });
});

describe('VendorsPage', () => {
  it('approves, rejects with a reason and suspends', async () => {
    const calls: string[] = [];
    server.use(
      http.get(`${API}/admin/vendors`, () =>
        HttpResponse.json(
          page([vendor(), vendor({ id: 6, shopName: 'Daily Dairy', status: 'APPROVED' })]),
        ),
      ),
      http.post(`${API}/admin/vendors/3/approve`, () => {
        calls.push('approve');
        return HttpResponse.json(vendor({ status: 'APPROVED' }));
      }),
      http.post(`${API}/admin/vendors/3/reject`, async ({ request }) => {
        calls.push(`reject ${((await request.json()) as { reason: string }).reason}`);
        return HttpResponse.json(vendor({ status: 'REJECTED' }));
      }),
      http.post(`${API}/admin/vendors/6/suspend`, () => {
        calls.push('suspend');
        return HttpResponse.json(vendor({ status: 'SUSPENDED' }));
      }),
    );
    const { user } = renderRoute('/admin/vendors', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Approve Fresh Mart' }));
    await user.click(screen.getByRole('button', { name: 'Reject Fresh Mart' }));
    let dialog = await screen.findByRole('dialog', { name: 'Reject Fresh Mart' });
    expect(within(dialog).getByRole('button', { name: 'Confirm' })).toBeDisabled();
    await user.type(within(dialog).getByLabelText('Reason (sent to the vendor)'), 'GSTIN mismatch');
    await user.click(within(dialog).getByRole('button', { name: 'Confirm' }));
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
    await user.click(screen.getByRole('button', { name: 'Suspend Daily Dairy' }));
    dialog = await screen.findByRole('dialog', { name: 'Suspend Daily Dairy' });
    await user.type(within(dialog).getByLabelText('Reason (sent to the vendor)'), 'Complaints');
    await user.click(within(dialog).getByRole('button', { name: 'Confirm' }));
    await waitFor(() => {
      expect(calls).toEqual(['approve', 'reject GSTIN mismatch', 'suspend']);
    });
  });

  it('filters by status and shows errors and empty lists', async () => {
    server.use(
      http.get(`${API}/admin/vendors`, ({ request }) =>
        HttpResponse.json(
          page(new URL(request.url).searchParams.get('status') === 'REJECTED' ? [] : [vendor()]),
        ),
      ),
      http.post(`${API}/admin/vendors/3/approve`, () => problem(409, 'Already approved')),
    );
    const { user } = renderRoute('/admin/vendors', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Approve Fresh Mart' }));
    expect(await screen.findByText('Already approved')).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText('Status'), 'REJECTED');
    expect(await screen.findByText('No vendors')).toBeInTheDocument();
  });
});

describe('UsersPage', () => {
  it('searches and disables a user but not yourself', async () => {
    let lastQuery = '';
    let toggled: unknown = null;
    server.use(
      http.get(`${API}/admin/users`, ({ request }) => {
        lastQuery = new URL(request.url).search;
        return HttpResponse.json(
          page([
            userFixture('ADMIN'),
            userFixture('USER', { id: 2, email: 'b@example.com', enabled: false }),
          ]),
        );
      }),
      http.put(`${API}/admin/users/2/status`, async ({ request }) => {
        toggled = await request.json();
        return HttpResponse.json(userFixture('USER', { id: 2 }));
      }),
    );
    const { user } = renderRoute('/admin/users', { as: 'ADMIN' });
    expect(await screen.findByText('You')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Enable b@example.com' }));
    await waitFor(() => {
      expect(toggled).toEqual({ enabled: true });
    });
    await user.type(screen.getByLabelText('Name or email'), 'asha');
    await user.selectOptions(screen.getByLabelText('Role'), 'VENDOR');
    await user.click(screen.getByRole('button', { name: 'Search' }));
    await waitFor(() => {
      expect(lastQuery).toContain('role=VENDOR');
    });
    expect(lastQuery).toContain('q=asha');
  });

  it('shows toggle errors', async () => {
    server.use(
      http.get(`${API}/admin/users`, () =>
        HttpResponse.json(page([userFixture('USER', { id: 2, email: 'b@example.com' })])),
      ),
      http.put(`${API}/admin/users/2/status`, () => problem(409, 'Cannot disable the last admin')),
    );
    const { user } = renderRoute('/admin/users', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Disable b@example.com' }));
    expect(await screen.findByText('Cannot disable the last admin')).toBeInTheDocument();
  });
});

describe('PaymentsPage', () => {
  it('filters and retries refunds', async () => {
    let refunded = false;
    server.use(
      http.get(`${API}/admin/payments`, ({ request }) =>
        HttpResponse.json(
          page(
            new URL(request.url).searchParams.get('status') === 'FAILED'
              ? []
              : [
                  payment({ status: 'REFUND_PENDING', failureReason: 'Gateway timeout' }),
                  payment({ id: 8, status: 'SUCCESS', paidAt: '2026-12-01T10:05:00Z' }),
                ],
          ),
        ),
      ),
      http.post(`${API}/admin/payments/orders/100/refund`, () => {
        refunded = true;
        return new HttpResponse(null, { status: 202 });
      }),
    );
    const { user } = renderRoute('/admin/payments', { as: 'ADMIN' });
    expect(await screen.findByText(/Gateway timeout/)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Retry refund for 01HZX' }));
    await waitFor(() => {
      expect(refunded).toBe(true);
    });
    await user.selectOptions(screen.getByLabelText('Status'), 'FAILED');
    expect(await screen.findByText('No payments')).toBeInTheDocument();
  });

  it('shows refund errors', async () => {
    server.use(
      http.get(`${API}/admin/payments`, () =>
        HttpResponse.json(page([payment({ status: 'REFUND_PENDING' })])),
      ),
      http.post(`${API}/admin/payments/orders/100/refund`, () => problem(502, 'Gateway down')),
    );
    const { user } = renderRoute('/admin/payments', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Retry refund for 01HZX' }));
    expect(await screen.findByText('Gateway down')).toBeInTheDocument();
  });
});

describe('DeliveryPage', () => {
  it('lists partners and creates one', async () => {
    let created: unknown = null;
    server.use(
      http.get(`${API}/admin/delivery-partners`, () =>
        HttpResponse.json(
          page([{ id: 2, userId: 9, name: 'Ravi K', phone: '9123456780', available: false }]),
        ),
      ),
      http.post(`${API}/admin/delivery-partners`, async ({ request }) => {
        created = await request.json();
        return HttpResponse.json({ id: 3 }, { status: 201 });
      }),
    );
    const { user } = renderRoute('/admin/delivery', { as: 'ADMIN' });
    expect(await screen.findByText('On a delivery')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'New partner' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('First name'), 'Sam');
    await user.type(within(dialog).getByLabelText('Last name'), 'Lee');
    await user.type(within(dialog).getByLabelText('Email'), 'sam@example.com');
    await user.type(within(dialog).getByLabelText('Mobile number'), '9123456789');
    await user.type(within(dialog).getByLabelText('Temporary password'), 'Rider@123');
    await user.type(within(dialog).getByLabelText('Vehicle number'), 'bad');
    await user.click(within(dialog).getByRole('button', { name: 'Create partner' }));
    expect(
      await within(dialog).findByText('Enter a vehicle number like KA01AB1234'),
    ).toBeInTheDocument();
    await user.clear(within(dialog).getByLabelText('Vehicle number'));
    await user.type(within(dialog).getByLabelText('Vehicle number'), 'ka 01 ab 1234');
    await user.click(within(dialog).getByRole('button', { name: 'Create partner' }));
    await waitFor(() => {
      expect(created).toMatchObject({ email: 'sam@example.com', vehicleNumber: 'KA01AB1234' });
    });
  });

  it('shows an empty state and server errors', async () => {
    server.use(
      http.get(`${API}/admin/delivery-partners`, () => HttpResponse.json(page([]))),
      http.post(`${API}/admin/delivery-partners`, () => problem(409, 'Email already registered')),
    );
    const { user } = renderRoute('/admin/delivery', { as: 'ADMIN' });
    expect(await screen.findByText('No delivery partners yet')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'New partner' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('First name'), 'Sam');
    await user.type(within(dialog).getByLabelText('Last name'), 'Lee');
    await user.type(within(dialog).getByLabelText('Email'), 'sam@example.com');
    await user.type(within(dialog).getByLabelText('Mobile number'), '9123456789');
    await user.type(within(dialog).getByLabelText('Temporary password'), 'Rider@123');
    await user.type(within(dialog).getByLabelText('Vehicle number'), 'KA01AB1234');
    await user.click(within(dialog).getByRole('button', { name: 'Create partner' }));
    expect(await within(dialog).findByText('Email already registered')).toBeInTheDocument();
  });
});

describe('PartnerDeliveriesPage', () => {
  it('moves a delivery through pick-up and drop-off', async () => {
    const statuses: string[] = [];
    server.use(
      http.get(`${API}/deliveries/me`, () =>
        HttpResponse.json(
          page([
            delivery(),
            delivery({ id: 10, orderNumber: '01HZY', status: 'PICKED_UP' }),
            delivery({ id: 11, orderNumber: '01HZZ', status: 'DELIVERED' }),
          ]),
        ),
      ),
      http.put(`${API}/deliveries/me/:id/status`, async ({ request, params }) => {
        statuses.push(
          `${String(params.id)} ${((await request.json()) as { status: string }).status}`,
        );
        return HttpResponse.json(delivery());
      }),
    );
    const { user } = renderRoute('/partner', { as: 'DELIVERY_PARTNER' });
    await user.click(await screen.findByRole('button', { name: 'Mark order 01HZX picked up' }));
    await user.click(screen.getByRole('button', { name: 'Mark order 01HZY delivered' }));
    await waitFor(() => {
      expect(statuses).toEqual(['9 PICKED_UP', '10 DELIVERED']);
    });
    expect(screen.queryByRole('button', { name: /01HZZ/ })).not.toBeInTheDocument();
  });

  it('shows errors and the empty state', async () => {
    server.use(
      http.get(`${API}/deliveries/me`, () => HttpResponse.json(page([delivery()]))),
      http.put(`${API}/deliveries/me/9/status`, () => problem(409, 'Delivery was cancelled')),
    );
    const { user } = renderRoute('/partner', { as: 'DELIVERY_PARTNER' });
    await user.click(await screen.findByRole('button', { name: 'Mark order 01HZX picked up' }));
    expect(await screen.findByText('Delivery was cancelled')).toBeInTheDocument();
  });

  it('shows the empty state', async () => {
    server.use(http.get(`${API}/deliveries/me`, () => HttpResponse.json(page([]))));
    renderRoute('/partner', { as: 'DELIVERY_PARTNER' });
    expect(await screen.findByText('No deliveries assigned')).toBeInTheDocument();
  });
});
