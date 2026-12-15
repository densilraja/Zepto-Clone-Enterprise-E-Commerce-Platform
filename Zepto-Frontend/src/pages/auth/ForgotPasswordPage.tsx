import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { authApi } from '@/api/auth';
import { AuthShell } from '@/components/AuthShell';
import { Button, ErrorAlert, Notice, TextField } from '@/components/ui';
import { applyServerErrors } from '@/lib/forms';
import { emailSchema, passwordSchema } from '@/lib/validation';

const emailFormSchema = z.object({ email: emailSchema });
type EmailForm = z.infer<typeof emailFormSchema>;

const resetFormSchema = z
  .object({
    otp: z
      .string()
      .trim()
      .regex(/^\d{6}$/, 'Enter the 6-digit code from your email'),
    newPassword: passwordSchema,
    confirmPassword: z.string(),
  })
  .refine((v) => v.newPassword === v.confirmPassword, {
    path: ['confirmPassword'],
    error: 'Passwords do not match',
  });
type ResetForm = z.infer<typeof resetFormSchema>;

/** Two-step self-service password reset verified by an emailed 6-digit OTP. */
export default function ForgotPasswordPage() {
  const [step, setStep] = useState<'email' | 'reset' | 'done'>('email');
  const [email, setEmail] = useState('');
  const [failure, setFailure] = useState<string | null>(null);

  const emailForm = useForm<EmailForm>({ resolver: zodResolver(emailFormSchema) });
  const resetForm = useForm<ResetForm>({ resolver: zodResolver(resetFormSchema) });

  const sendOtp = useMutation({
    mutationFn: (targetEmail: string) => authApi.forgotPassword(targetEmail),
    onSuccess: (_data, targetEmail) => {
      setFailure(null);
      setEmail(targetEmail);
      setStep('reset');
    },
    onError: (error) => {
      setFailure(applyServerErrors(error, emailForm.setError, ['email']));
    },
  });

  const reset = useMutation({
    mutationFn: (values: ResetForm) =>
      authApi.resetPassword({ email, otp: values.otp, newPassword: values.newPassword }),
    onSuccess: () => {
      setFailure(null);
      setStep('done');
    },
    onError: (error) => {
      setFailure(applyServerErrors(error, resetForm.setError, ['otp', 'newPassword']));
    },
  });

  return (
    <AuthShell>
      <div>
        <h1>Reset password</h1>
        <p className="page-sub">
          {step === 'email'
            ? 'Enter your email and we will send a 6-digit verification code.'
            : step === 'reset'
              ? `Enter the 6-digit code sent to ${email} and choose a new password.`
              : 'Your password has been updated.'}
        </p>
      </div>
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      {step === 'email' ? (
        <form
          noValidate
          onSubmit={(e) =>
            void emailForm.handleSubmit((values) => {
              sendOtp.mutate(values.email);
            })(e)
          }
        >
          <TextField
            label="Email"
            type="email"
            autoComplete="email"
            error={emailForm.formState.errors.email?.message}
            {...emailForm.register('email')}
          />
          <Button type="submit" className="block" busy={sendOtp.isPending}>
            Send verification code
          </Button>
        </form>
      ) : null}
      {step === 'reset' ? (
        <>
          <Notice>
            If an account exists for <strong>{email}</strong>, a 6-digit code has been emailed.
          </Notice>
          <form
            noValidate
            onSubmit={(e) =>
              void resetForm.handleSubmit((values) => {
                reset.mutate(values);
              })(e)
            }
          >
            <TextField
              label="Verification code (OTP)"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              error={resetForm.formState.errors.otp?.message}
              {...resetForm.register('otp')}
            />
            <TextField
              label="New password"
              type="password"
              autoComplete="new-password"
              error={resetForm.formState.errors.newPassword?.message}
              {...resetForm.register('newPassword')}
            />
            <TextField
              label="Confirm new password"
              type="password"
              autoComplete="new-password"
              error={resetForm.formState.errors.confirmPassword?.message}
              {...resetForm.register('confirmPassword')}
            />
            <Button type="submit" className="block" busy={reset.isPending}>
              Reset password
            </Button>
          </form>
          <div className="login-aux">
            <button
              type="button"
              className="link-btn small"
              disabled={sendOtp.isPending}
              onClick={() => {
                sendOtp.mutate(email);
              }}
            >
              Resend code
            </button>
            <button
              type="button"
              className="link-btn small"
              onClick={() => {
                setFailure(null);
                setStep('email');
              }}
            >
              Use another email
            </button>
          </div>
        </>
      ) : null}
      {step === 'done' ? (
        <div className="stack">
          <Notice>Password changed. All previous sessions have been signed out.</Notice>
          <Link to="/login" className="btn btn-primary block">
            Sign in with new password
          </Link>
        </div>
      ) : null}
      <p className="auth-foot">
        Remembered your password? <Link to="/login">Back to sign in</Link>.
      </p>
    </AuthShell>
  );
}
