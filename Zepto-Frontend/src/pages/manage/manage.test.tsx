import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { category, delivery, inventory, order, page, product, vendor } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('VendorDashboardPage', () => {
  it('shows shop status and sales', async () => {
    server.use(
      http.get(`${API}/vendors/me`, () =>
        HttpResponse.json(vendor({ status: 'SUSPENDED', rejectionReason: 'Late deliveries' })),
      ),
      http.get(`${API}/vendors/me/analytics/overview`, () =>
        HttpResponse.json({
          sales: { revenue: 1500, orders: 3, averageOrderValue: 500, unitsSold: 9 },
          lowStockProducts: 2,
          outOfStockProducts: 1,
          ordersByStatus: [{ status: 'DELIVERED', count: 3 }],
        }),
      ),
      http.get(`${API}/vendors/me/analytics/sales`, () =>
        HttpResponse.json([{ date: '2026-12-01', revenue: 1500, orders: 3 }]),
      ),
      http.get(`${API}/vendors/me/analytics/top-products`, () =>
        HttpResponse.json([{ productId: 10, productName: 'Banana', unitsSold: 9, revenue: 1500 }]),
      ),
    );
    const { user } = renderRoute('/vendor', { as: 'VENDOR' });
    expect(await screen.findByRole('heading', { name: 'Fresh Mart' })).toBeInTheDocument();
    expect(screen.getByText(/Late deliveries/)).toBeInTheDocument();
    expect(await screen.findByText('Units sold')).toBeInTheDocument();
    expect(await screen.findByRole('cell', { name: 'Banana' })).toBeInTheDocument();
    const from = screen.getByLabelText('From');
    await user.clear(from);
    await user.type(from, '2026-11-01');
    expect(from).toHaveValue('2026-11-01');
  });
});

describe('ManageProductsPage', () => {
  it('creates, edits and deletes products', async () => {
    const calls: string[] = [];
    server.use(
      http.get(`${API}/manage/products`, () => HttpResponse.json(page([product()]))),
      http.post(`${API}/manage/products`, async ({ request }) => {
        calls.push(`create ${JSON.stringify(await request.json())}`);
        return HttpResponse.json(product(), { status: 201 });
      }),
      http.put(`${API}/manage/products/10`, () => {
        calls.push('update');
        return HttpResponse.json(product());
      }),
      http.delete(`${API}/manage/products/10`, () => {
        calls.push('delete');
        return new HttpResponse(null, { status: 204 });
      }),
    );
    const { user } = renderRoute('/vendor/products', { as: 'VENDOR' });
    await user.click(await screen.findByRole('button', { name: 'New product' }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Save product' }));
    expect(await within(dialog).findByText('Choose a category')).toBeInTheDocument();
    await user.type(within(dialog).getByLabelText('Name'), 'Mango');
    await user.type(within(dialog).getByLabelText('Price (₹)'), '120');
    await user.type(within(dialog).getByLabelText('Discount price (₹)'), '150');
    await user.selectOptions(within(dialog).getByLabelText('Category'), String(category.id));
    await user.click(within(dialog).getByRole('button', { name: 'Save product' }));
    expect(await within(dialog).findByText('Must be lower than the price')).toBeInTheDocument();
    await user.clear(within(dialog).getByLabelText('Discount price (₹)'));
    await user.click(within(dialog).getByRole('button', { name: 'Save product' }));
    await waitFor(() => {
      expect(calls[0]).toContain('"name":"Mango"');
    });
    expect(calls[0]).toContain('"price":120');

    await user.click(await screen.findByRole('button', { name: 'Edit Banana' }));
    await user.click(
      within(await screen.findByRole('dialog')).getByRole('button', { name: 'Save product' }),
    );
    await waitFor(() => {
      expect(calls).toContain('update');
    });

    await user.click(screen.getByRole('button', { name: 'Delete Banana' }));
    await waitFor(() => {
      expect(calls).toContain('delete');
    });
  });

  it('shows server errors in the form and searches', async () => {
    let lastQuery = '';
    server.use(
      http.get(`${API}/manage/products`, ({ request }) => {
        lastQuery = new URL(request.url).search;
        return HttpResponse.json(page([]));
      }),
      http.post(`${API}/manage/products`, () => problem(403, 'Your shop is not approved yet')),
    );
    const { user } = renderRoute('/admin/products', { as: 'ADMIN' });
    expect(await screen.findByText('No products yet')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Search'), 'rice');
    await user.click(screen.getByRole('button', { name: 'Search' }));
    await waitFor(() => {
      expect(lastQuery).toContain('q=rice');
    });
    await user.click(screen.getByRole('button', { name: 'New product' }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText('Name'), 'Rice');
    await user.type(within(dialog).getByLabelText('Price (₹)'), '80');
    await user.selectOptions(within(dialog).getByLabelText('Category'), '1');
    await user.click(within(dialog).getByRole('button', { name: 'Save product' }));
    expect(await within(dialog).findByText('Your shop is not approved yet')).toBeInTheDocument();
    await user.click(within(dialog).getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('uploads and removes images and rejects bad files', async () => {
    const calls: string[] = [];
    server.use(
      http.get(`${API}/manage/products`, () => HttpResponse.json(page([product()]))),
      http.post(`${API}/manage/products/10/images`, () => {
        calls.push('upload');
        return HttpResponse.json({ id: 2, url: '/img/2.jpg', sortOrder: 1 }, { status: 201 });
      }),
      http.delete(`${API}/manage/products/10/images/1`, () => {
        calls.push('remove');
        return new HttpResponse(null, { status: 204 });
      }),
    );
    const { user } = renderRoute('/vendor/products', { as: 'VENDOR' });
    await user.click(await screen.findByRole('button', { name: 'Images of Banana' }));
    const dialog = await screen.findByRole('dialog');
    const input = within(dialog).getByLabelText('Add image');
    fireEvent.change(input, {
      target: { files: [new File(['gif'], 'a.gif', { type: 'image/gif' })] },
    });
    expect(
      await within(dialog).findByText('Choose a JPEG, PNG or WebP image.'),
    ).toBeInTheDocument();
    fireEvent.change(input, {
      target: {
        files: [new File([new Uint8Array(3 * 1024 * 1024)], 'big.png', { type: 'image/png' })],
      },
    });
    expect(await within(dialog).findByText('Images must be 2 MB or smaller.')).toBeInTheDocument();
    fireEvent.change(input, {
      target: { files: [new File(['png'], 'ok.png', { type: 'image/png' })] },
    });
    await user.click(within(dialog).getByRole('button', { name: 'Remove image 1' }));
    await waitFor(() => {
      expect(calls).toEqual(['upload', 'remove']);
    });
  });
});

describe('InventoryPage', () => {
  it('filters and updates stock', async () => {
    let body: unknown = null;
    let lastQuery = '';
    server.use(
      http.get(`${API}/manage/inventory`, ({ request }) => {
        lastQuery = new URL(request.url).search;
        return HttpResponse.json(page([inventory({ warehouse: 'BLR-1' })]));
      }),
      http.put(`${API}/manage/inventory/products/10`, async ({ request }) => {
        body = await request.json();
        return HttpResponse.json(inventory());
      }),
    );
    const { user } = renderRoute('/vendor/inventory', { as: 'VENDOR' });
    const total = await screen.findByLabelText('Total');
    await user.clear(total);
    await user.type(total, '25');
    await user.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => {
      expect(body).toEqual({ totalQuantity: 25, lowStockThreshold: 5, warehouse: 'BLR-1' });
    });
    await user.selectOptions(screen.getByLabelText('Show'), 'LOW_STOCK');
    await waitFor(() => {
      expect(lastQuery).toContain('status=LOW_STOCK');
    });
  });

  it('shows save errors and empty results', async () => {
    server.use(
      http.get(`${API}/manage/inventory`, () => HttpResponse.json(page([inventory()]))),
      http.put(`${API}/manage/inventory/products/10`, () =>
        problem(400, 'Total cannot be below reserved'),
      ),
    );
    const { user } = renderRoute('/admin/inventory', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Save' }));
    expect(await screen.findByText('Total cannot be below reserved')).toBeInTheDocument();
    server.use(http.get(`${API}/manage/inventory`, () => HttpResponse.json(page([]))));
    await user.selectOptions(screen.getByLabelText('Show'), 'OUT_OF_STOCK');
    expect(await screen.findByText('Nothing to show')).toBeInTheDocument();
  });
});

describe('StaffOrdersPage', () => {
  it('lets a vendor move an order to its next status', async () => {
    let status = 'PAYMENT_SUCCESS';
    server.use(
      http.get(`${API}/manage/orders`, () =>
        HttpResponse.json(page([order({ status: 'PAYMENT_SUCCESS' })])),
      ),
      http.get(`${API}/manage/orders/100`, () =>
        HttpResponse.json(order({ status: 'PAYMENT_SUCCESS' })),
      ),
      http.put(`${API}/manage/orders/100/status`, async ({ request }) => {
        status = ((await request.json()) as { status: string }).status;
        return HttpResponse.json(order({ status: 'CONFIRMED' }));
      }),
    );
    const { user } = renderRoute('/vendor/orders', { as: 'VENDOR' });
    await user.click(await screen.findByRole('button', { name: 'Open order 01HZX' }));
    const dialog = await screen.findByRole('dialog');
    await user.click(await within(dialog).findByRole('button', { name: 'Mark confirmed' }));
    await waitFor(() => {
      expect(status).toBe('CONFIRMED');
    });
    expect(await within(dialog).findByRole('button', { name: 'Mark packed' })).toBeInTheDocument();
    expect(within(dialog).queryByText('Delivery and payment')).not.toBeInTheDocument();
  });

  it('shows status errors and filters by status', async () => {
    let lastQuery = '';
    server.use(
      http.get(`${API}/manage/orders`, ({ request }) => {
        lastQuery = new URL(request.url).search;
        return HttpResponse.json(page([order({ status: 'PACKED' })]));
      }),
      http.get(`${API}/manage/orders/100`, () => HttpResponse.json(order({ status: 'PACKED' }))),
      http.put(`${API}/manage/orders/100/status`, () =>
        problem(409, 'Assign a delivery partner first'),
      ),
    );
    const { user } = renderRoute('/vendor/orders', { as: 'VENDOR' });
    await user.selectOptions(await screen.findByLabelText('Status'), 'PACKED');
    await waitFor(() => {
      expect(lastQuery).toContain('status=PACKED');
    });
    await user.click(await screen.findByRole('button', { name: 'Open order 01HZX' }));
    await user.click(await screen.findByRole('button', { name: 'Mark out for delivery' }));
    expect(await screen.findByText('Assign a delivery partner first')).toBeInTheDocument();
  });

  it('lets an admin assign a partner', async () => {
    let assigned: unknown = null;
    server.use(
      http.get(`${API}/manage/orders`, () =>
        HttpResponse.json(page([order({ status: 'CONFIRMED' })])),
      ),
      http.get(`${API}/manage/orders/100`, () => HttpResponse.json(order({ status: 'CONFIRMED' }))),
      http.get(`${API}/admin/deliveries/orders/100`, () => problem(404, 'No delivery')),
      http.get(`${API}/admin/delivery-partners`, () =>
        HttpResponse.json(
          page([{ id: 2, userId: 9, name: 'Ravi K', phone: '9123456780', available: true }]),
        ),
      ),
      http.post(`${API}/admin/deliveries`, async ({ request }) => {
        assigned = await request.json();
        return HttpResponse.json(delivery(), { status: 201 });
      }),
    );
    const { user } = renderRoute('/admin/orders', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Open order 01HZX' }));
    await user.selectOptions(await screen.findByLabelText('Assign partner'), '2');
    await user.click(screen.getByRole('button', { name: 'Assign' }));
    await waitFor(() => {
      expect(assigned).toEqual({ orderId: 100, partnerId: 2 });
    });
    expect(await screen.findByText(/with Ravi K/)).toBeInTheDocument();
  });

  it('lets an admin retry a refund on a cancelled order', async () => {
    server.use(
      http.get(`${API}/manage/orders`, () =>
        HttpResponse.json(page([order({ status: 'CANCELLED' })])),
      ),
      http.get(`${API}/manage/orders/100`, () => HttpResponse.json(order({ status: 'CANCELLED' }))),
      http.get(`${API}/admin/deliveries/orders/100`, () => problem(404, 'No delivery')),
      http.get(`${API}/admin/delivery-partners`, () => HttpResponse.json(page([]))),
      http.post(
        `${API}/admin/payments/orders/100/refund`,
        () => new HttpResponse(null, { status: 202 }),
      ),
    );
    const { user } = renderRoute('/admin/orders', { as: 'ADMIN' });
    await user.click(await screen.findByRole('button', { name: 'Open order 01HZX' }));
    await user.click(await screen.findByRole('button', { name: 'Retry refund' }));
    expect(await screen.findByText('Refund requested.')).toBeInTheDocument();
  });

  it('shows an empty list', async () => {
    server.use(http.get(`${API}/manage/orders`, () => HttpResponse.json(page([]))));
    renderRoute('/admin/orders', { as: 'ADMIN' });
    expect(await screen.findByText('No orders')).toBeInTheDocument();
  });
});
