import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { authApi } from '@/api/auth';
import { BUSINESS_TYPES } from '@/api/types';
import { AuthShell } from '@/components/AuthShell';
import { Button, ErrorAlert, Notice, SelectField, TextField } from '@/components/ui';
import { humanize } from '@/lib/format';
import { applyServerErrors } from '@/lib/forms';
import { GSTIN, PAN, registerSchema } from '@/lib/validation';

const schema = registerSchema.extend({
  shopName: z.string().trim().min(2, 'At least 2 characters').max(100),
  gstNumber: z.string().regex(GSTIN, 'Enter a valid 15-character GSTIN'),
  panNumber: z.string().regex(PAN, 'Enter a valid 10-character PAN'),
  businessType: z.enum(BUSINESS_TYPES as [string, ...string[]]),
});
type VendorForm = z.infer<typeof schema>;
const FIELDS = [
  'firstName',
  'lastName',
  'email',
  'phone',
  'password',
  'shopName',
  'gstNumber',
  'panNumber',
  'businessType',
] as const;

/** Seller application. The account can sign in once an admin approves it. */
export default function VendorRegisterPage() {
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<VendorForm>({
    resolver: zodResolver(schema),
    defaultValues: { businessType: 'GROCERY' },
  });
  const apply = useMutation({
    mutationFn: (values: VendorForm) =>
      authApi.registerVendor({
        ...values,
        businessType: values.businessType as (typeof BUSINESS_TYPES)[number],
      }),
    onError: (error) => {
      setFailure(applyServerErrors(error, setError, FIELDS));
    },
  });

  if (apply.isSuccess) {
    return (
      <AuthShell wide>
        <h1>Application received</h1>
        <Notice>
          Thanks, {apply.data.shopName} is waiting for approval. We will email you when an admin has
          reviewed it.
        </Notice>
        <Link to="/login">Back to sign in</Link>
      </AuthShell>
    );
  }

  return (
    <AuthShell wide>
      <h1>Sell on Zepto</h1>
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <form
        noValidate
        onSubmit={(e) =>
          void handleSubmit((values) => {
            setFailure(null);
            apply.mutate(values);
          })(e)
        }
      >
        <fieldset>
          <legend>Owner</legend>
          <div className="grid-2">
            <TextField
              label="First name"
              error={errors.firstName?.message}
              {...register('firstName')}
            />
            <TextField
              label="Last name"
              error={errors.lastName?.message}
              {...register('lastName')}
            />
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
          </div>
          <TextField
            label="Password"
            type="password"
            autoComplete="new-password"
            error={errors.password?.message}
            {...register('password')}
          />
        </fieldset>
        <fieldset>
          <legend>Business</legend>
          <TextField label="Shop name" error={errors.shopName?.message} {...register('shopName')} />
          <div className="grid-2">
            <TextField label="GSTIN" error={errors.gstNumber?.message} {...register('gstNumber')} />
            <TextField label="PAN" error={errors.panNumber?.message} {...register('panNumber')} />
          </div>
          <SelectField
            label="Business type"
            options={BUSINESS_TYPES.map((t) => ({ value: t, label: humanize(t) }))}
            error={errors.businessType?.message}
            {...register('businessType')}
          />
        </fieldset>
        <Button type="submit" className="block" busy={apply.isPending}>
          Submit application
        </Button>
      </form>
    </AuthShell>
  );
}
