import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { adminApi } from '@/api/admin';
import type { UserRole } from '@/api/types';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, ErrorAlert, PageHeader, Pagination } from '@/components/ui';
import { formatDate, humanize } from '@/lib/format';
import { useAuthStore } from '@/store/authStore';

/** User search with enable/disable. */
export default function UsersPage() {
  const queryClient = useQueryClient();
  const me = useAuthStore((s) => s.user);
  const [page, setPage] = useState(0);
  const [role, setRole] = useState<UserRole | ''>('');
  const [q, setQ] = useState('');
  const [draft, setDraft] = useState('');
  const users = useQuery({
    queryKey: ['admin-users', page, role, q],
    queryFn: () => adminApi.users(page, role || undefined, q || undefined),
    placeholderData: keepPreviousData,
  });
  const toggle = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      adminApi.setUserEnabled(id, enabled),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-users'] }),
  });
  const onSearch = (event: SyntheticEvent) => {
    event.preventDefault();
    setPage(0);
    setQ(draft.trim());
  };
  return (
    <div className="stack">
      <PageHeader title="Users" />
      <form role="search" onSubmit={onSearch} className="inline-form">
        <label htmlFor="user-search">Name or email</label>
        <input
          id="user-search"
          type="search"
          value={draft}
          onChange={(e) => {
            setDraft(e.target.value);
          }}
        />
        <label htmlFor="user-role">Role</label>
        <select
          id="user-role"
          value={role}
          onChange={(e) => {
            setRole(e.target.value as UserRole | '');
            setPage(0);
          }}
        >
          <option value="">All</option>
          {(['USER', 'VENDOR', 'DELIVERY_PARTNER', 'ADMIN'] as const).map((r) => (
            <option key={r} value={r}>
              {humanize(r)}
            </option>
          ))}
        </select>
        <Button type="submit" variant="secondary">
          Search
        </Button>
      </form>
      {toggle.isError ? <ErrorAlert error={toggle.error} /> : null}
      <QueryBoundary query={users}>
        {(data) => (
          <>
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Email</th>
                  <th scope="col">Role</th>
                  <th scope="col">Joined</th>
                  <th scope="col">Status</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((u) => (
                  <tr key={u.id}>
                    <td>
                      {u.firstName} {u.lastName}
                    </td>
                    <td>{u.email}</td>
                    <td>{humanize(u.role)}</td>
                    <td>{formatDate(u.createdAt)}</td>
                    <td>
                      {u.id === me?.id ? (
                        'You'
                      ) : (
                        <Button
                          variant={u.enabled ? 'ghost' : 'secondary'}
                          onClick={() => {
                            toggle.mutate({ id: u.id, enabled: !u.enabled });
                          }}
                          aria-label={`${u.enabled ? 'Disable' : 'Enable'} ${u.email}`}
                        >
                          {u.enabled ? 'Disable' : 'Enable'}
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
          </>
        )}
      </QueryBoundary>
    </div>
  );
}
