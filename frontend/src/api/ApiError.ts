import type { FieldError } from './types';

/**
 * Every way a quote request can fail, in one shape. The UI decides what to show from
 * `code` and `retryable`, never from status codes or message text.
 *
 * Codes come from the backend's Problem Details (quote-service and api-gateway share the
 * format), plus three the browser can only detect itself: NETWORK_ERROR, CLIENT_TIMEOUT
 * and BAD_RESPONSE.
 */
export class ApiError extends Error {
  readonly status: number | undefined;
  readonly code: string;
  readonly retryable: boolean;
  readonly correlationId: string | undefined;
  readonly fieldErrors: FieldError[];

  constructor(options: {
    code: string;
    message: string;
    retryable: boolean;
    status?: number | undefined;
    correlationId?: string | undefined;
    fieldErrors?: FieldError[];
  }) {
    super(options.message);
    this.name = 'ApiError';
    this.code = options.code;
    this.retryable = options.retryable;
    this.status = options.status;
    this.correlationId = options.correlationId;
    this.fieldErrors = options.fieldErrors ?? [];
  }
}
