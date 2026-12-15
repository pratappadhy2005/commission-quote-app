import { z } from 'zod';
import { ApiError } from './ApiError';
import { RISK_BANDS, type Quote, type QuoteRequest } from './types';

/** Longer than the gateway's 12 s, so the backend always gets to answer first. */
export const CLIENT_TIMEOUT_MS = 15_000;

const quoteSchema = z.object({
  quoteId: z.string().min(1),
  commissionRate: z.number().nonnegative(),
  totalCommission: z.number().nonnegative(),
  loanAmount: z.number().positive(),
  loanTermInMonths: z.number().int().positive(),
  riskBand: z.enum(RISK_BANDS),
});

const problemSchema = z.object({
  code: z.string().optional(),
  detail: z.string().optional(),
  retryable: z.boolean().optional(),
  correlationId: z.string().optional(),
  errors: z.array(z.object({ field: z.string(), message: z.string() })).optional(),
});

interface RequestOptions {
  signal?: AbortSignal;
  timeoutMs?: number;
  /** Same origin by default (Vite dev proxy / nginx). Overridable for other deployments. */
  baseUrl?: string;
}

/**
 * Asks the backend for a commission quote. Resolves with a validated quote or rejects with
 * an {@link ApiError}; nothing else ever escapes.
 *
 * There is deliberately no retry here: quote-service already retries the vendor, and
 * retrying at every layer would multiply the load on a vendor that is already struggling.
 * The user gets a "Try again" button instead.
 */
export async function requestQuote(request: QuoteRequest, options: RequestOptions = {}): Promise<Quote> {
  const timeout = AbortSignal.timeout(options.timeoutMs ?? CLIENT_TIMEOUT_MS);
  const signal = options.signal ? AbortSignal.any([options.signal, timeout]) : timeout;
  const url = new URL('/api/v1/quotes', options.baseUrl ?? import.meta.env.VITE_API_BASE_URL ?? window.location.origin);

  let response: Response;
  try {
    response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(request),
      signal,
    });
  } catch (error) {
    if (timeout.aborted) {
      throw new ApiError({ code: 'CLIENT_TIMEOUT', message: 'Request timed out', retryable: true });
    }
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error; // cancelled on purpose by the caller: not an error to show
    }
    throw new ApiError({ code: 'NETWORK_ERROR', message: 'Network request failed', retryable: true });
  }

  const correlationId = response.headers.get('X-Correlation-Id') ?? undefined;
  const body = await readJson(response);

  if (response.ok) {
    const parsed = quoteSchema.safeParse(body);
    if (!parsed.success) {
      throw new ApiError({
        code: 'BAD_RESPONSE', message: 'Unexpected response from server', retryable: false,
        status: response.status, correlationId,
      });
    }
    return parsed.data;
  }

  throw toApiError(response.status, body, correlationId);
}

function toApiError(status: number, body: unknown, headerCorrelationId: string | undefined): ApiError {
  const problem = problemSchema.safeParse(body);
  if (problem.success && problem.data.code) {
    return new ApiError({
      code: problem.data.code,
      message: problem.data.detail ?? `Request failed with status ${status}`,
      retryable: problem.data.retryable ?? false,
      status,
      correlationId: problem.data.correlationId ?? headerCorrelationId,
      fieldErrors: problem.data.errors ?? [],
    });
  }
  // Not one of our Problem Details (for example an HTML error page from a proxy).
  return new ApiError({
    code: 'UNKNOWN_ERROR',
    message: `Request failed with status ${status}`,
    retryable: status === 429 || status >= 500,
    status,
    correlationId: headerCorrelationId,
  });
}

async function readJson(response: Response): Promise<unknown> {
  try {
    return await response.json();
  } catch {
    return undefined;
  }
}
