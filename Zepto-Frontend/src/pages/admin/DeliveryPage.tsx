import { zodResolver } from '@hookform/resolvers/zod';
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { adminApi } from '@/api/admin';
import { Modal } from '@/components/Modal';
import { QueryBoundary } from '@/components/QueryBoundary';
import {
  Button,
  EmptyState,
  ErrorAlert,
  PageHeader,
  Pagination,
  TextField,
} from '@/components/ui';
import { applyServerErrors } from '@/lib/forms';
import { registerSchema, VEHICLE_NUMBER } from '@/lib/validation';

const schema = registerSchema.extend({
  vehicleNumber: z
    .string()
    .transform((v) => v.toUpperCase().replace(/\s/g, ''))
    .pipe(z.string().regex(VEHICLE_NUMBER, 'Enter a vehicle number like KA01AB1234')),
});
type PartnerForm = z.output<typeof schema>;
const FIELDS = ['firstName', 'lastName', 'email', 'phone', 'password', 'vehicleNumber'];

/** Creates a delivery partner account. */
function PartnerEditor({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient();
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<z.input<typeof schema>, unknown, PartnerForm>({ resolver: zodResolver(schema) });
  const submit = async (values: PartnerForm) => {
    try {
      await adminApi.createPartner(values);
      await queryClient.invalidateQueries({ queryKey: ['partners'] });
      onDone();
    } catch (error) {
      setFailure(applyServerErrors(error, setError, FIELDS));
    }
  };
  return (
    <form noValidate onSubmit={(e) => void handleSubmit(submit)(e)} aria-label="Delivery partner">
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <div className="grid-2">
        <TextField
          label="First name"
          error={errors.firstName?.message}
          {...register('firstName')}
        />
        <TextField label="Last name" error={errors.lastName?.message} {...register('lastName')} />
        <TextField
          label="Email"
          type="email"
          error={errors.email?.message}
          {...register('email')}
        />
        <TextField
          label="Mobile number"
          type="tel"
          error={errors.phone?.message}
          {...register('phone')}
        />
        <TextField
          label="Temporary password"
          type="password"
          autoComplete="new-password"
          error={errors.password?.message}
          {...register('password')}
        />
        <TextField
          label="Vehicle number"
          error={errors.vehicleNumber?.message}
          {...register('vehicleNumber')}
        />
      </div>
      <Button type="submit" busy={isSubmitting}>
        Create partner
      </Button>
    </form>
  );
}

/** Delivery partners. Orders are assigned from the order screen. */
export default function DeliveryPage() {
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const partners = useQuery({
    queryKey: ['partners', 'all', page],
    queryFn: () => adminApi.partners(page),
    placeholderData: keepPreviousData,
  });
  return (
    <div className="stack">
      <PageHeader
        title="Delivery partners"
        actions={
          <Button
            onClick={() => {
              setCreating(true);
            }}
          >
            New partner
          </Button>
        }
      />
      <p className="muted">
        Assign a partner to a confirmed or packed order from the Orders screen.
      </p>
      <QueryBoundary query={partners}>
        {(data) =>
          data.content.length === 0 ? (
            <EmptyState title="No delivery partners yet" />
          ) : (
            <>
              <table className="table">
                <thead>
                  <tr>
                    <th scope="col">Name</th>
                    <th scope="col">Phone</th>
                    <th scope="col">Vehicle</th>
                    <th scope="col">Available</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <tr key={p.id}>
                      <td>{p.name}</td>
                      <td>{p.phone}</td>
                      <td>{p.vehicleNumber ?? '—'}</td>
                      <td>{p.available ? 'Yes' : 'On a delivery'}</td>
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
        title="New delivery partner"
        open={creating}
        onClose={() => {
          setCreating(false);
        }}
      >
        <PartnerEditor
          onDone={() => {
            setCreating(false);
          }}
        />
      </Modal>
    </div>
  );
}
