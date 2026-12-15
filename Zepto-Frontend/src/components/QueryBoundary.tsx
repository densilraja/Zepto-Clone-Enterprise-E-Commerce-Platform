import type { ReactNode } from 'react';
import type { UseQueryResult } from '@tanstack/react-query';
import { ErrorAlert, Spinner } from './ui';

interface QueryBoundaryProps<T> {
  query: UseQueryResult<T>;
  children: (data: T) => ReactNode;
  loadingLabel?: string;
  fallback?: ReactNode;
}

/** Renders a spinner (or custom skeleton fallback), an error with retry, or the data of a query. */
export function QueryBoundary<T>({
  query,
  children,
  loadingLabel,
  fallback,
}: QueryBoundaryProps<T>) {
  if (query.isPending) {
    return fallback ? (
      <>{fallback}</>
    ) : (
      <Spinner {...(loadingLabel ? { label: loadingLabel } : {})} />
    );
  }
  if (query.isError) {
    return <ErrorAlert error={query.error} onRetry={() => void query.refetch()} />;
  }
  return <>{children(query.data)}</>;
}
