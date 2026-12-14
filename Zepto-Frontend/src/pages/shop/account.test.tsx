import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { useAuthStore } from '@/store/authStore';
import { address, user as userFixture } from '@/test/fixtures';
import { renderRoute } from '@/test/render';
import { API, problem, server } from '@/test/server';

describe('AccountPage', () => {
  it('saves the profile and updates the header', async () => {
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([])),
      http.put(`${API}/users/me`, async ({ request }) => {
        const body = (await request.json()) as { firstName: string };
        return HttpResponse.json(userFixture('USER', { firstName: body.firstName }));
      }),
    );
    const { user } = renderRoute('/account', { as: 'USER' });
    const first = await screen.findByLabelText('First name');
    await user.clear(first);
    await user.type(first, 'Meera');
    await user.click(screen.getByRole('button', { name: 'Save profile' }));
    expect(await screen.findByText('Profile saved.')).toBeInTheDocument();
    expect(useAuthStore.getState().user?.firstName).toBe('Meera');
  });

  it('shows profile server errors', async () => {
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([])),
      http.put(`${API}/users/me`, () =>
        problem(400, 'Invalid', { errors: [{ field: 'phone', message: 'is already used' }] }),
      ),
    );
    const { user } = renderRoute('/account', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Save profile' }));
    expect(await screen.findByText('is already used')).toBeInTheDocument();
  });

  it('changes the password after checking the confirmation', async () => {
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([])),
      http.put(`${API}/users/me/password`, () => new HttpResponse(null, { status: 204 })),
    );
    const { user } = renderRoute('/account', { as: 'USER' });
    await user.type(await screen.findByLabelText('Current password'), 'Old@12345');
    await user.type(screen.getByLabelText('New password'), 'New@12345');
    await user.type(screen.getByLabelText('Confirm new password'), 'Other@12345');
    await user.click(screen.getByRole('button', { name: 'Change password' }));
    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument();
    await user.clear(screen.getByLabelText('Confirm new password'));
    await user.type(screen.getByLabelText('Confirm new password'), 'New@12345');
    await user.click(screen.getByRole('button', { name: 'Change password' }));
    expect(await screen.findByText('Password changed.')).toBeInTheDocument();
  });

  it('reports a wrong current password', async () => {
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([])),
      http.put(`${API}/users/me/password`, () => problem(400, 'Current password is incorrect')),
    );
    const { user } = renderRoute('/account', { as: 'USER' });
    await user.type(await screen.findByLabelText('Current password'), 'Old@12345');
    await user.type(screen.getByLabelText('New password'), 'New@12345');
    await user.type(screen.getByLabelText('Confirm new password'), 'New@12345');
    await user.click(screen.getByRole('button', { name: 'Change password' }));
    expect(await screen.findByText('Current password is incorrect')).toBeInTheDocument();
  });

  it('manages addresses', async () => {
    const calls: string[] = [];
    const other = { ...address, id: 8, fullName: 'Office Desk', defaultAddress: false };
    server.use(
      http.get(`${API}/addresses`, () => HttpResponse.json([address, other])),
      http.put(`${API}/addresses/8/default`, () => {
        calls.push('default');
        return HttpResponse.json({ ...other, defaultAddress: true });
      }),
      http.delete(`${API}/addresses/8`, () => {
        calls.push('delete');
        return new HttpResponse(null, { status: 204 });
      }),
      http.put(`${API}/addresses/5`, async ({ request }) => {
        calls.push(`update ${((await request.json()) as { city: string }).city}`);
        return HttpResponse.json(address);
      }),
      http.post(`${API}/addresses`, () => problem(409, 'You can save up to 10 addresses')),
    );
    const { user } = renderRoute('/account', { as: 'USER' });
    await user.click(await screen.findByRole('button', { name: 'Make default' }));
    await user.click(screen.getByRole('button', { name: 'Delete address of Office Desk' }));
    await waitFor(() => {
      expect(calls).toEqual(['default', 'delete']);
    });

    await user.click(screen.getByRole('button', { name: 'Edit address of Asha Rao' }));
    const city = await screen.findByLabelText('City');
    await user.clear(city);
    await user.type(city, 'Mysuru');
    await user.click(screen.getByRole('button', { name: 'Save address' }));
    await waitFor(() => {
      expect(calls).toContain('update Mysuru');
    });

    await user.click(await screen.findByRole('button', { name: 'Add address' }));
    await user.type(await screen.findByLabelText('Full name'), 'New Place');
    await user.type(screen.getByLabelText('Phone'), '9876543210');
    await user.type(screen.getByLabelText('House / flat'), '1');
    await user.type(screen.getByLabelText('Street'), 'Main');
    await user.type(screen.getByLabelText('City'), 'Pune');
    await user.type(screen.getByLabelText('State'), 'MH');
    await user.type(screen.getByLabelText('PIN code'), '411001');
    await user.click(screen.getByRole('button', { name: 'Save address' }));
    expect(await screen.findByText('You can save up to 10 addresses')).toBeInTheDocument();
  });

  it('hides addresses for non-customer roles without calling the addresses API', async () => {
    renderRoute('/account', { as: 'ADMIN' });
    expect(await screen.findByRole('heading', { name: 'Profile' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Addresses' })).not.toBeInTheDocument();
  });
});
