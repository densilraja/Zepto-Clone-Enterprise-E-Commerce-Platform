import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router';
import { authApi } from '@/api/auth';
import { AuthShell } from '@/components/AuthShell';
import { Button, ErrorAlert, TextField } from '@/components/ui';
import { applyServerErrors } from '@/lib/forms';
import { registerSchema, type RegisterForm } from '@/lib/validation';
import { useAuthStore } from '@/store/authStore';

const FIELDS = ['firstName', 'lastName', 'email', 'phone', 'password'] as const;

/** Customer sign-up page. Signs the user in on success. */
export default function RegisterPage() {
  const setSession = useAuthStore((s) => s.setSession);
  const navigate = useNavigate();
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterForm>({ resolver: zodResolver(registerSchema) });
  const signUp = useMutation({
    mutationFn: authApi.register,
    onSuccess: (auth) => {
      setSession(auth);
      void navigate('/', { replace: true });
    },
    onError: (error) => {
      setFailure(applyServerErrors(error, setError, FIELDS));
    },
  });

  return (
    <AuthShell>
      <div>
        <h1>Create your account</h1>
        <p className="page-sub">It takes less than a minute.</p>
      </div>
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <form
        noValidate
        onSubmit={(e) =>
          void handleSubmit((values) => {
            setFailure(null);
            signUp.mutate(values);
          })(e)
        }
      >
        <div className="grid-2">
          <TextField
            label="First name"
            autoComplete="given-name"
            error={errors.firstName?.message}
            {...register('firstName')}
          />
          <TextField
            label="Last name"
            autoComplete="family-name"
            error={errors.lastName?.message}
            {...register('lastName')}
          />
        </div>
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          error={errors.email?.message}
          {...register('email')}
        />
        <TextField
          label="Mobile number"
          type="tel"
          autoComplete="tel-national"
          error={errors.phone?.message}
          {...register('phone')}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="new-password"
          hint="At least 8 characters with upper and lower case letters, a digit and a symbol"
          error={errors.password?.message}
          {...register('password')}
        />
        <Button type="submit" className="block" busy={signUp.isPending}>
          Create account
        </Button>
      </form>
      <p className="auth-foot">
        Already have an account? <Link to="/login">Sign in</Link>
      </p>
    </AuthShell>
  );
}
