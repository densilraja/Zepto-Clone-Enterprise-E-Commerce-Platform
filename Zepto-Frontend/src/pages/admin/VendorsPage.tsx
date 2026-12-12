import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { adminApi } from '@/api/admin';
import type { Vendor, VendorStatus } from '@/api/types';
import { Modal } from '@/components/Modal';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  PageHeader,
  Pagination,
  StatusBadge,
} from '@/components/ui';
import { formatDate, humanize } from '@/lib/format';

type Decision = { vendor: Vendor; kind: 'reject' | 'suspend' };

/** Vendor approval queue and vendor list. */
export default function VendorsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<VendorStatus | ''>('PENDING');
  const [decision, setDecision] = useState<Decision | null>(null);
  const [reason, setReason] = useState('');
  const vendors = useQuery({
    queryKey: ['admin-vendors', page, status],
    queryFn: () => adminApi.vendors(page, status || undefined),
    placeholderData: keepPreviousData,
  });
  const act = useMutation({
    mutationFn: (fn: () => Promise<Vendor>) => fn(),
    onSuccess: () => {
      setDecision(null);
      setReason('');
      return queryClient.invalidateQueries({ queryKey: ['admin-vendors'] });
    },
  });
  const onDecide = (event: SyntheticEvent) => {
    event.preventDefault();
    if (!decision || !reason.trim()) {
      return;
    }
    const { vendor, kind } = decision;
    act.mutate(() =>
      kind === 'reject'
        ? adminApi.rejectVendor(vendor.id, reason.trim())
        : adminApi.suspendVendor(vendor.id, reason.trim()),
    );
  };

  return (
    <div className="stack">
      <PageHeader
        title="Vendors"
        actions={
          <label>
            Status{' '}
            <select
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as VendorStatus | '');
                setPage(0);
              }}
            >
              <option value="">All</option>
              {(['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED'] as const).map((s) => (
                <option key={s} value={s}>
                  {humanize(s)}
                </option>
              ))}
            </select>
          </label>
        }
      />
      {act.isError ? <ErrorAlert error={act.error} /> : null}
      <QueryBoundary query={vendors}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No vendors" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Shop</th>
                    <th scope="col">Owner</th>
                    <th scope="col">GSTIN</th>
                    <th scope="col">Applied</th>
                    <th scope="col">Status</th>
                    <th scope="col">
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((v) => (
                    <tr key={v.id}>
                      <td>{v.shopName}</td>
                      <td>
                        {v.ownerName}
                        <br />
                        <span className="muted">{v.email}</span>
                      </td>
                      <td>{v.gstNumber}</td>
                      <td>{formatDate(v.createdAt)}</td>
                      <td>
                        <StatusBadge status={v.status} />
                      </td>
                      <td className="actions">
                        {v.status !== 'APPROVED' ? (
                          <Button
                            variant="secondary"
                            onClick={() => {
                              act.mutate(() => adminApi.approveVendor(v.id));
                            }}
                            aria-label={`Approve ${v.shopName}`}
                          >
                            Approve
                          </Button>
                        ) : (
                          <Button
                            variant="ghost"
                            onClick={() => {
                              setDecision({ vendor: v, kind: 'suspend' });
                            }}
                            aria-label={`Suspend ${v.shopName}`}
                          >
                            Suspend
                          </Button>
                        )}
                        {v.status === 'PENDING' ? (
                          <Button
                            variant="ghost"
                            onClick={() => {
                              setDecision({ vendor: v, kind: 'reject' });
                            }}
                            aria-label={`Reject ${v.shopName}`}
                          >
                            Reject
                          </Button>
                        ) : null}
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
        title={
          decision
            ? `${decision.kind === 'reject' ? 'Reject' : 'Suspend'} ${decision.vendor.shopName}`
            : ''
        }
        open={decision !== null}
        onClose={() => {
          setDecision(null);
        }}
      >
        <form onSubmit={onDecide}>
          <label htmlFor="reason">Reason (sent to the vendor)</label>
          <textarea
            id="reason"
            required
            maxLength={500}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value);
            }}
          />
          <Button type="submit" variant="danger" busy={act.isPending} disabled={!reason.trim()}>
            Confirm
          </Button>
        </form>
      </Modal>
    </div>
  );
}
