import type { ApiError } from '../../api/ApiError';

export interface ErrorCopy {
  title: string;
  message: string;
}

const SUPPORT: ErrorCopy = {
  title: "We couldn't generate a quote",
  message: "There's a problem on our side that trying again won't fix. Please contact support with the reference below.",
};

/**
 * User-facing copy per error code. Written here rather than taken from the server so the
 * wording suits the UI and stays consistent; the server's `detail` is only a fallback.
 */
const COPY: Record<string, ErrorCopy> = {
  VALIDATION_FAILED: {
    title: 'Please check the loan details',
    message: 'Some details were not accepted. Correct the highlighted fields and try again.',
  },
  VENDOR_UNAVAILABLE: {
    title: 'Quote provider temporarily unavailable',
    message: "We couldn't reach the commission quote provider. This is usually brief, so please try again in a moment.",
  },
  UPSTREAM_UNAVAILABLE: {
    title: 'Quote service temporarily unavailable',
    message: "We couldn't reach the quote service. Please try again in a moment.",
  },
  VENDOR_TIMEOUT: {
    title: 'The request timed out',
    message: 'The commission quote provider took too long to respond. Please try again.',
  },
  UPSTREAM_TIMEOUT: {
    title: 'The request timed out',
    message: 'The quote service took too long to respond. Please try again.',
  },
  CLIENT_TIMEOUT: {
    title: 'The request timed out',
    message: 'No response was received in time. Please try again.',
  },
  RATE_LIMITED: {
    title: 'Too many requests',
    message: 'Please wait a minute before generating another quote.',
  },
  NETWORK_ERROR: {
    title: "Can't connect",
    message: 'Check your internet connection and try again.',
  },
  VENDOR_AUTH_FAILED: SUPPORT,
  VENDOR_REJECTED: SUPPORT,
  VENDOR_BAD_RESPONSE: SUPPORT,
  BAD_RESPONSE: SUPPORT,
};

export function describeError(error: ApiError): ErrorCopy {
  return COPY[error.code] ?? {
    title: 'Something went wrong',
    message: error.retryable
      ? 'An unexpected error occurred. Please try again.'
      : 'An unexpected error occurred. Please try again later or contact support.',
  };
}
