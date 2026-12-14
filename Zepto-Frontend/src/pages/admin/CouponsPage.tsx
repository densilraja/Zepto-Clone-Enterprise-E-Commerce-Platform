import { zodResolver } from '@hookform/resolvers/zod';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { adminApi } from '@/api/admin';
import type { Coupon, CouponRequest } from '@/api/types';
import { Modal } from '@/components/Modal';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  ErrorAlert,
  PageHeader,
  Pagination,
  SelectField,
  TextField,
} from '@/components/ui';
import { formatDate, formatMoney } from '@/lib/format';
import { applyServerErrors, optionalNumber } from '@/lib/forms';
import { COUPON_CODE } from '@/lib/validation';

const optionalPositive = z.preprocess(
  optionalNumber,
  z.number().positive('Must be more than 0').optional(),
);
const optionalInt = z.preprocess(optionalNumber, z.number().int().min(1, 'At least 1').optional());

const schema = z
  .object({
    code: z
      .string()
      .transform((v) => v.toUpperCase())
      .pipe(z.string().regex(COUPON_CODE, '3-30 letters, digits, - or _')),
    description: z.string().max(500).optional(),
    discountType: z.enum(['PERCENTAGE', 'FIXED']),
    discountValue: z.preprocess(
      optionalNumber,
      z.number({ error: 'Enter a value' }).positive('Must be more than 0'),
    ),
    minimumOrderAmount: z.preprocess(
      optionalNumber,
      z.number({ error: 'Enter a minimum, 0 for none' }).min(0, 'Cannot be negative'),
    ),
    maximumDiscount: optionalPositive,
    expiresAt: z
      .string()
      .min(1, 'Choose an expiry date')
      .refine((v) => new Date(v).getTime() > Date.now(), 'Must be in the future'),
    perUserLimit: optionalInt,
    totalUsageLimit: optionalInt,
    active: z.boolean(),
  })
  .refine((v) => v.discountType !== 'PERCENTAGE' || v.discountValue <= 100, {
    path: ['discountValue'],
    error: 'A percentage cannot exceed 100',
  });
type CouponFormInput = z.input<typeof schema>;
type CouponFormValues = z.output<typeof schema>;
const FIELDS = [
  'code',
  'description',
  'discountType',
  'discountValue',
  'minimumOrderAmount',
  'maximumDiscount',
  'expiresAt',
  'perUserLimit',
  'totalUsageLimit',
];

/** Converts a datetime-local value to an ISO instant. */
function toInstant(local: string): string {
  return new Date(local).toISOString();
}

/** Formats an ISO instant as a local datetime-local input value. */
function toLocalDateTimeInput(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${String(d.getFullYear())}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** Create or edit a coupon. */
function CouponEditor({ initial, onDone }: { initial: Coupon | undefined; onDone: () => void }) {
  const queryClient = useQueryClient();
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<CouponFormInput, unknown, CouponFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initial
      ? {
          code: initial.code,
          description: initial.description ?? '',
          discountType: initial.discountType,
          discountValue: initial.discountValue,
          minimumOrderAmount: initial.minimumOrderAmount,
          maximumDiscount: initial.maximumDiscount ?? '',
          expiresAt: toLocalDateTimeInput(initial.expiresAt),
          perUserLimit: initial.perUserLimit,
          totalUsageLimit: initial.totalUsageLimit ?? '',
          active: initial.active,
        }
      : { discountType: 'PERCENTAGE', active: true, perUserLimit: 1, minimumOrderAmount: 0 },
  });
  const submit = async (v: CouponFormValues) => {
    const body: CouponRequest = {
      ...v,
      description: v.description || undefined,
      expiresAt: toInstant(v.expiresAt),
    };
    try {
      if (initial) {
        await adminApi.updateCoupon(initial.id, body);
      } else {
        await adminApi.createCoupon(body);
      }
      await queryClient.invalidateQueries({ queryKey: ['admin-coupons'] });
      onDone();
    } catch (error) {
      setFailure(applyServerErrors(error, setError, FIELDS));
    }
  };
  return (
    <form noValidate onSubmit={(e) => void handleSubmit(submit)(e)} aria-label="Coupon">
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <div className="grid-2">
        <TextField label="Code" error={errors.code?.message} {...register('code')} />
        <TextField
          label="Description"
          error={errors.description?.message}
          {...register('description')}
        />
        <SelectField
          label="Discount type"
          options={[
            { value: 'PERCENTAGE', label: 'Percentage' },
            { value: 'FIXED', label: 'Fixed amount' },
          ]}
          {...register('discountType')}
        />
        <TextField
          label="Discount value"
          type="number"
          step="0.01"
          error={errors.discountValue?.message}
          {...register('discountValue')}
        />
        <TextField
          label="Minimum order (₹)"
          type="number"
          step="0.01"
          error={errors.minimumOrderAmount?.message}
          {...register('minimumOrderAmount')}
        />
        <TextField
          label="Maximum discount (₹)"
          type="number"
          step="0.01"
          error={errors.maximumDiscount?.message}
          {...register('maximumDiscount')}
        />
        <TextField
          label="Expires at"
          type="datetime-local"
          error={errors.expiresAt?.message}
          {...register('expiresAt')}
        />
        <TextField
          label="Uses per customer"
          type="number"
          error={errors.perUserLimit?.message}
          {...register('perUserLimit')}
        />
        <TextField
          label="Total uses (optional)"
          type="number"
          error={errors.totalUsageLimit?.message}
          {...register('totalUsageLimit')}
        />
      </div>
      <label className="checkbox">
        <input type="checkbox" {...register('active')} /> Active
      </label>
      <Button type="submit" busy={isSubmitting}>
        Save coupon
      </Button>
    </form>
  );
}

/** Coupon management. */
export default function CouponsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Coupon | 'new' | null>(null);
  const coupons = useQuery({
    queryKey: ['admin-coupons', page],
    queryFn: () => adminApi.coupons(page),
    placeholderData: keepPreviousData,
  });
  const deactivate = useMutation({
    mutationFn: adminApi.deactivateCoupon,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-coupons'] }),
  });
  return (
    <div className="stack">
      <PageHeader
        title="Coupons"
        actions={
          <Button
            onClick={() => {
              setEditing('new');
            }}
          >
            New coupon
          </Button>
        }
      />
      {deactivate.isError ? <ErrorAlert error={deactivate.error} /> : null}
      <QueryBoundary query={coupons}>
        {(data) => (
          <>
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Code</th>
                  <th scope="col">Discount</th>
                  <th scope="col">Expires</th>
                  <th scope="col">Used</th>
                  <th scope="col">Active</th>
                  <th scope="col">
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((c) => (
                  <tr key={c.id}>
                    <td>{c.code}</td>
                    <td>
                      {c.discountType === 'PERCENTAGE'
                        ? `${c.discountValue}%`
                        : formatMoney(c.discountValue)}
                    </td>
                    <td>{formatDate(c.expiresAt)}</td>
                    <td>{c.timesUsed}</td>
                    <td>{c.active ? 'Yes' : 'No'}</td>
                    <td className="actions">
                      <Button
                        variant="ghost"
                        onClick={() => {
                          setEditing(c);
                        }}
                        aria-label={`Edit ${c.code}`}
                      >
                        Edit
                      </Button>
                      {c.active ? (
                        <Button
                          variant="ghost"
                          onClick={() => {
                            deactivate.mutate(c.id);
                          }}
                          aria-label={`Deactivate ${c.code}`}
                        >
                          Deactivate
                        </Button>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
          </>
        )}
      </QueryBoundary>
      <Modal
        title={editing === 'new' ? 'New coupon' : 'Edit coupon'}
        open={editing !== null}
        onClose={() => {
          setEditing(null);
        }}
      >
        <CouponEditor
          initial={editing === 'new' || editing === null ? undefined : editing}
          onDone={() => {
            setEditing(null);
          }}
        />
      </Modal>
    </div>
  );
}
