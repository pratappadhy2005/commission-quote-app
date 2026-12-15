import type { ApiError } from '../../api/ApiError';
import { Button } from '../../components/Button';
import { describeError } from './errorMessages';

interface QuoteErrorProps {
  error: ApiError;
  onRetry: () => void;
}

/**
 * Explains what went wrong in plain language, offers "Try again" only when retrying can
 * help, and shows the correlation id so support can find the request in the logs.
 */
export function QuoteError({ error, onRetry }: QuoteErrorProps) {
  const { title, message } = describeError(error);
  return (
    <div role="alert" className="rounded-xl border border-red-300 bg-red-50 p-6">
      <h2 className="text-base font-semibold text-red-900">{title}</h2>
      <p className="mt-1 text-sm text-red-900">{message}</p>
      {error.correlationId && (
        <p className="mt-3 text-sm text-gray-800">
          Reference: <span className="font-mono break-all">{error.correlationId}</span>
        </p>
      )}
      {error.retryable && (
        <Button variant="secondary" className="mt-4" onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}
