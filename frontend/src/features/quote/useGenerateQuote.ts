import { useMutation } from '@tanstack/react-query';
import type { ApiError } from '../../api/ApiError';
import { requestQuote } from '../../api/quoteApi';
import type { Quote, QuoteRequest } from '../../api/types';

/**
 * Generating a quote is a mutation, not a query: every call creates a new quote at the
 * vendor, so it must never be cached or re-run automatically (no retry, no refetch).
 */
export function useGenerateQuote() {
  return useMutation<Quote, ApiError, QuoteRequest>({
    mutationFn: (request) => requestQuote(request),
    retry: false,
  });
}
