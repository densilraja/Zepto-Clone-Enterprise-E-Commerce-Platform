import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { z } from 'zod';
import { authApi } from '@/api/auth';
import { AuthShell } from '@/components/AuthShell';
import { Button, ErrorAlert, TextField } from '@/components/ui';
import { emailSchema } from '@/lib/validation';
import { HOME_BY_ROLE, useAuthStore } from '@/store/authStore';

const schema = z.object({
  email: emailSchema,
  password: z.string().min(1, 'Enter your password'),
});
type LoginForm = z.infer<typeof schema>;

/** Sign-in page. Returns the user to the page they came from. */
export default function LoginPage() {
  const setSession = useAuthStore((s) => s.setSession);
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;
  const [failure, setFailure] = useState<unknown>(null);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginForm>({ resolver: zodResolver(schema) });
  const login = useMutation({
    mutationFn: authApi.login,
    onSuccess: (auth) => {
      setSession(auth);
      void navigate(from ?? HOME_BY_ROLE[auth.user.role], { replace: true });
    },
    onError: setFailure,
  });

  return (
    <AuthShell>
      <div>
        <h1>Sign in</h1>
        <p className="page-sub">Welcome back. Sign in to continue shopping.</p>
      </div>
      {failure ? <ErrorAlert error={failure} /> : null}
      <form
        noValidate
        onSubmit={(e) =>
          void handleSubmit((values) => {
            login.mutate(values);
          })(e)
        }
      >
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          error={errors.email?.message}
          {...register('email')}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="current-password"
          error={errors.password?.message}
          {...register('password')}
        />
        <div className="login-aux">
          <Link to="/forgot-password" className="small">
            Forgot password?
          </Link>
        </div>
        <Button type="submit" className="block" busy={login.isPending}>
          Sign in
        </Button>
      </form>
      <p className="auth-foot">
        New here? <Link to="/register">Create an account</Link> or{' '}
        <Link to="/vendor/register">sell on Zepto</Link>.
      </p>
    </AuthShell>
  );
}
