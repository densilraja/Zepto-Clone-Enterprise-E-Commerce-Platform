import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ApiError, errorMessage } from '@/api/http';

/**
 * Shows the backend's field errors on the matching inputs and returns a message for the rest,
 * so server-side validation is never lost.
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly string[],
): string | null {
  if (error instanceof ApiError) {
    const matches = Object.entries(error.fieldErrors).filter(([field]) => fields.includes(field));
    for (const [field, message] of matches) {
      setError(field as Path<T>, { type: 'server', message });
    }
    if (matches.length > 0) {
      return null;
    }
  }
  return errorMessage(error);
}

/** Converts an empty string from a number input to undefined. */
export function optionalNumber(value: unknown): number | undefined {
  if (value === '' || value === null || value === undefined) {
    return undefined;
  }
  const n = Number(value);
  return Number.isNaN(n) ? undefined : n;
}
