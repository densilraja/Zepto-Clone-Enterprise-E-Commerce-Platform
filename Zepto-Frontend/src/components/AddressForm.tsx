import { zodResolver } from '@hookform/resolvers/zod';
import { Suspense, lazy, useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import type { Address, AddressRequest } from '@/api/types';
import { applyServerErrors } from '@/lib/forms';
import { PINCODE, phoneSchema } from '@/lib/validation';
import { Button, ErrorAlert, SelectField, TextField } from './ui';

const LocationMapPicker = lazy(() =>
  import('./map/LocationMapPicker').then((m) => ({ default: m.LocationMapPicker })),
);

const schema = z.object({
  fullName: z.string().trim().min(1, 'Required').max(100),
  phoneNumber: phoneSchema,
  houseNumber: z.string().trim().min(1, 'Required').max(150),
  street: z.string().trim().min(1, 'Required').max(255),
  landmark: z.string().max(255).optional(),
  city: z.string().trim().min(1, 'Required').max(100),
  state: z.string().trim().min(1, 'Required').max(100),
  pincode: z.string().regex(PINCODE, 'Enter a 6-digit PIN code'),
  addressType: z.enum(['HOME', 'OFFICE', 'OTHER']),
  defaultAddress: z.boolean(),
});
type AddressFormValues = z.infer<typeof schema>;
const FIELDS = Object.keys(schema.shape);

interface AddressFormProps {
  initial?: Address | undefined;
  onSubmit: (values: AddressRequest) => Promise<unknown>;
  onCancel?: () => void;
}

/** Create or edit a delivery address. */
export function AddressForm({ initial, onSubmit, onCancel }: AddressFormProps) {
  const [failure, setFailure] = useState<string | null>(null);
  const [coords, setCoords] = useState<{ lat: number; lng: number } | null>(
    initial?.latitude !== undefined && initial.longitude !== undefined
      ? { lat: initial.latitude, lng: initial.longitude }
      : null,
  );
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<AddressFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initial ?? { addressType: 'HOME', defaultAddress: false },
  });
  const submit = async (values: AddressFormValues) => {
    setFailure(null);
    try {
      await onSubmit({
        ...values,
        landmark: values.landmark || undefined,
        ...(coords ? { latitude: coords.lat, longitude: coords.lng } : {}),
      });
    } catch (error) {
      setFailure(applyServerErrors(error, setError, FIELDS));
    }
  };
  return (
    <form noValidate onSubmit={(e) => void handleSubmit(submit)(e)} aria-label="Address">
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <Suspense fallback={<div className="skeleton-box skeleton-map" aria-hidden="true" />}>
        <LocationMapPicker
          latitude={coords?.lat}
          longitude={coords?.lng}
          onSelect={(geo) => {
            setCoords({ lat: geo.lat, lng: geo.lng });
            if (geo.street) {
              setValue('street', geo.street, { shouldValidate: true });
            }
            if (geo.city) {
              setValue('city', geo.city, { shouldValidate: true });
            }
            if (geo.state) {
              setValue('state', geo.state, { shouldValidate: true });
            }
            if (geo.pincode) {
              setValue('pincode', geo.pincode, { shouldValidate: true });
            }
          }}
        />
      </Suspense>
      <div className="grid-2">
        <TextField
          label="Full name"
          autoComplete="name"
          error={errors.fullName?.message}
          {...register('fullName')}
        />
        <TextField
          label="Phone"
          type="tel"
          error={errors.phoneNumber?.message}
          {...register('phoneNumber')}
        />
        <TextField
          label="House / flat"
          error={errors.houseNumber?.message}
          {...register('houseNumber')}
        />
        <TextField label="Street" error={errors.street?.message} {...register('street')} />
        <TextField
          label="Landmark (optional)"
          error={errors.landmark?.message}
          {...register('landmark')}
        />
        <TextField label="City" error={errors.city?.message} {...register('city')} />
        <TextField label="State" error={errors.state?.message} {...register('state')} />
        <TextField
          label="PIN code"
          inputMode="numeric"
          error={errors.pincode?.message}
          {...register('pincode')}
        />
        <SelectField
          label="Type"
          options={[
            { value: 'HOME', label: 'Home' },
            { value: 'OFFICE', label: 'Office' },
            { value: 'OTHER', label: 'Other' },
          ]}
          {...register('addressType')}
        />
      </div>
      <label className="checkbox">
        <input type="checkbox" {...register('defaultAddress')} /> Make this my default address
      </label>
      <div className="actions">
        <Button type="submit" busy={isSubmitting}>
          Save address
        </Button>
        {onCancel ? (
          <Button variant="ghost" onClick={onCancel}>
            Cancel
          </Button>
        ) : null}
      </div>
    </form>
  );
}
