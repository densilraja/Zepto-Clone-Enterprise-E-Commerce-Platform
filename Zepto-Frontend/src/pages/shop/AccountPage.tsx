import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { authApi } from '@/api/auth';
import { shopApi } from '@/api/shop';
import type { Address } from '@/api/types';
import { AddressForm } from '@/components/AddressForm';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, ErrorAlert, Notice, PageHeader, TextField } from '@/components/ui';
import { applyServerErrors } from '@/lib/forms';
import { nameSchema, passwordSchema, phoneSchema } from '@/lib/validation';
import { useAuthStore } from '@/store/authStore';

const profileSchema = z.object({ firstName: nameSchema, lastName: nameSchema, phone: phoneSchema });
type ProfileForm = z.infer<typeof profileSchema>;

/** Edits name and phone. */
export function ProfileSection() {
  const user = useAuthStore((s) => s.user);
  const setUser = useAuthStore((s) => s.setUser);
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<ProfileForm>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
      phone: user?.phone ?? '',
    },
  });
  const save = useMutation({
    mutationFn: authApi.updateProfile,
    onSuccess: (updated) => {
      setFailure(null);
      setUser(updated);
    },
    onError: (error) => {
      setFailure(applyServerErrors(error, setError, ['firstName', 'lastName', 'phone']));
    },
  });
  return (
    <section className="card" aria-labelledby="profile-heading">
      <h2 id="profile-heading">Profile</h2>
      <p className="muted">{user?.email}</p>
      {save.isSuccess ? <Notice>Profile saved.</Notice> : null}
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <form
        noValidate
        onSubmit={(e) =>
          void handleSubmit((v) => {
            save.mutate(v);
          })(e)
        }
      >
        <div className="grid-2">
          <TextField
            label="First name"
            error={errors.firstName?.message}
            {...register('firstName')}
          />
          <TextField label="Last name" error={errors.lastName?.message} {...register('lastName')} />
        </div>
        <TextField
          label="Mobile number"
          type="tel"
          error={errors.phone?.message}
          {...register('phone')}
        />
        <Button type="submit" busy={save.isPending}>
          Save profile
        </Button>
      </form>
    </section>
  );
}

const passwordFormSchema = z
  .object({
    currentPassword: z.string().min(1, 'Enter your current password'),
    newPassword: passwordSchema,
    confirm: z.string(),
  })
  .refine((v) => v.newPassword === v.confirm, {
    path: ['confirm'],
    error: 'Passwords do not match',
  });
type PasswordForm = z.infer<typeof passwordFormSchema>;

/** Changes the password; the backend signs out other sessions. */
export function PasswordSection() {
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<PasswordForm>({ resolver: zodResolver(passwordFormSchema) });
  const change = useMutation({
    mutationFn: (v: PasswordForm) =>
      authApi.changePassword({ currentPassword: v.currentPassword, newPassword: v.newPassword }),
    onSuccess: () => {
      setFailure(null);
      reset();
    },
    onError: (error) => {
      setFailure(applyServerErrors(error, setError, ['currentPassword', 'newPassword']));
    },
  });
  return (
    <section className="card" aria-labelledby="password-heading">
      <h2 id="password-heading">Password</h2>
      {change.isSuccess ? <Notice>Password changed.</Notice> : null}
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <form
        noValidate
        onSubmit={(e) =>
          void handleSubmit((v) => {
            change.mutate(v);
          })(e)
        }
      >
        <TextField
          label="Current password"
          type="password"
          autoComplete="current-password"
          error={errors.currentPassword?.message}
          {...register('currentPassword')}
        />
        <TextField
          label="New password"
          type="password"
          autoComplete="new-password"
          error={errors.newPassword?.message}
          {...register('newPassword')}
        />
        <TextField
          label="Confirm new password"
          type="password"
          autoComplete="new-password"
          error={errors.confirm?.message}
          {...register('confirm')}
        />
        <Button type="submit" busy={change.isPending}>
          Change password
        </Button>
      </form>
    </section>
  );
}

/** Saved addresses with add, edit, delete and make-default. */
export function AddressesSection() {
  const queryClient = useQueryClient();
  const addresses = useQuery({ queryKey: ['addresses'], queryFn: shopApi.addresses });
  const [editing, setEditing] = useState<Address | 'new' | null>(null);
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['addresses'] });
  const action = useMutation({
    mutationFn: (fn: () => Promise<unknown>) => fn(),
    onSuccess: refresh,
  });
  return (
    <section className="card" aria-labelledby="addresses-heading">
      <h2 id="addresses-heading">Addresses</h2>
      {action.isError ? <ErrorAlert error={action.error} /> : null}
      {editing ? (
        <AddressForm
          initial={editing === 'new' ? undefined : editing}
          onCancel={() => {
            setEditing(null);
          }}
          onSubmit={async (values) => {
            if (editing === 'new') {
              await shopApi.createAddress(values);
            } else {
              await shopApi.updateAddress(editing.id, values);
            }
            await refresh();
            setEditing(null);
          }}
        />
      ) : (
        <>
          <QueryBoundary query={addresses}>
            {(list) => (
              <ul className="list">
                {list.map((a) => (
                  <li key={a.id} className="row">
                    <span>
                      <strong>{a.fullName}</strong>{' '}
                      {a.defaultAddress ? <span className="badge">Default</span> : null}
                      <br />
                      {a.houseNumber}, {a.street}, {a.city} {a.pincode}
                    </span>
                    <span className="actions">
                      <Button
                        variant="ghost"
                        onClick={() => {
                          setEditing(a);
                        }}
                        aria-label={`Edit address of ${a.fullName}`}
                      >
                        Edit
                      </Button>
                      {!a.defaultAddress ? (
                        <Button
                          variant="ghost"
                          onClick={() => {
                            action.mutate(() => shopApi.makeDefaultAddress(a.id));
                          }}
                        >
                          Make default
                        </Button>
                      ) : null}
                      <Button
                        variant="ghost"
                        onClick={() => {
                          action.mutate(() => shopApi.deleteAddress(a.id));
                        }}
                        aria-label={`Delete address of ${a.fullName}`}
                      >
                        Delete
                      </Button>
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </QueryBoundary>
          <Button
            variant="secondary"
            onClick={() => {
              setEditing('new');
            }}
          >
            Add address
          </Button>
        </>
      )}
    </section>
  );
}

/** Account settings for any signed-in user. */
export default function AccountPage({ withAddresses = true }: { withAddresses?: boolean }) {
  const role = useAuthStore((s) => s.user?.role);
  const showAddresses = withAddresses && role === 'USER';
  return (
    <div className="stack">
      <PageHeader title="Your account" />
      <ProfileSection />
      <PasswordSection />
      {showAddresses ? <AddressesSection /> : null}
    </div>
  );
}
