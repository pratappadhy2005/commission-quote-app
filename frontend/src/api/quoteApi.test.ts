import { delay, http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { QUOTE_URL, server } from '../../test/server';
import { ApiError } from './ApiError';
import { requestQuote } from './quoteApi';
import type { QuoteRequest } from './types';

const REQUEST: QuoteRequest = { loanAmount: 250000, loanTermInMonths: 360, riskBand: 'MEDIUM' };
const QUOTE = {
  quoteId: 'q-1', commissionRate: 0.0085, totalCommission: 2125,
  loanAmount: 250000, loanTermInMonths: 360, riskBand: 'MEDIUM',
};

async function failure(promise: Promise<unknown>): Promise<ApiError> {
  const error = await promise.then(() => undefined, (e: unknown) => e);
  expect(error).toBeInstanceOf(ApiError);
  return error as ApiError;
}

describe('requestQuote', () => {
  it('posts the loan as JSON and returns the quote', async () => {
    let sent: unknown;
    server.use(http.post(QUOTE_URL, async ({ request }) => {
      sent = await request.json();
      return HttpResponse.json(QUOTE);
    }));

    await expect(requestQuote(REQUEST)).resolves.toEqual(QUOTE);
    expect(sent).toEqual(REQUEST);
  });

  it('turns a Problem Details response into an ApiError', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.json(
      { status: 503, code: 'VENDOR_UNAVAILABLE', detail: 'down', retryable: true, correlationId: 'corr-1' },
      { status: 503, headers: { 'Content-Type': 'application/problem+json' } },
    )));

    const error = await failure(requestQuote(REQUEST));

    expect(error).toMatchObject({ status: 503, code: 'VENDOR_UNAVAILABLE', retryable: true, correlationId: 'corr-1' });
  });

  it('keeps field errors from a validation failure', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.json(
      { code: 'VALIDATION_FAILED', retryable: false, errors: [{ field: 'loanAmount', message: 'Too small' }] },
      { status: 400 },
    )));

    const error = await failure(requestQuote(REQUEST));

    expect(error.fieldErrors).toEqual([{ field: 'loanAmount', message: 'Too small' }]);
  });

  it('handles an error page that is not JSON (e.g. from a proxy)', async () => {
    server.use(http.post(QUOTE_URL, () => new HttpResponse('<html>Bad Gateway</html>', {
      status: 502, headers: { 'Content-Type': 'text/html', 'X-Correlation-Id': 'from-header' },
    })));

    const error = await failure(requestQuote(REQUEST));

    expect(error).toMatchObject({ code: 'UNKNOWN_ERROR', status: 502, retryable: true, correlationId: 'from-header' });
  });

  it('rejects a 200 response that does not match the contract', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.json({ quoteId: 'q-1' })));

    const error = await failure(requestQuote(REQUEST));

    expect(error).toMatchObject({ code: 'BAD_RESPONSE', retryable: false });
  });

  it('reports a network failure as retryable', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.error()));

    const error = await failure(requestQuote(REQUEST));

    expect(error).toMatchObject({ code: 'NETWORK_ERROR', retryable: true });
  });

  it('gives up after the client timeout', async () => {
    server.use(http.post(QUOTE_URL, async () => {
      await delay('infinite');
      return HttpResponse.json(QUOTE);
    }));

    const error = await failure(requestQuote(REQUEST, { timeoutMs: 50 }));

    expect(error).toMatchObject({ code: 'CLIENT_TIMEOUT', retryable: true });
  });
});
