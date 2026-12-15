import { screen, waitFor } from '@testing-library/react';
import { delay, http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderApp } from '../test/render';
import { QUOTE_URL, server } from '../test/server';

const QUOTE = {
  quoteId: '3f1c2a9e-6b1d-4c3e-9a4f-2d8e7b6c5a10', commissionRate: 0.0085, totalCommission: 2125,
  loanAmount: 250000, loanTermInMonths: 360, riskBand: 'MEDIUM',
};

function problem(status: number, code: string, retryable: boolean, extra: object = {}) {
  return HttpResponse.json({ status, code, retryable, correlationId: 'ref-123', ...extra }, { status });
}

async function fillForm(user: ReturnType<typeof renderApp>['user'], amount = '250,000', term = '360', band = 'Medium') {
  await user.type(screen.getByLabelText(/loan amount/i), amount);
  await user.type(screen.getByLabelText(/loan term/i), term);
  await user.click(screen.getByRole('radio', { name: band }));
}

const submit = () => screen.getByRole('button', { name: /generate quote/i });

describe('Commission Quote app', () => {
  it('shows inline errors for invalid input and sends nothing', async () => {
    let requests = 0;
    server.use(http.post(QUOTE_URL, () => {
      requests++;
      return HttpResponse.json(QUOTE);
    }));
    const { user } = renderApp();

    await user.type(screen.getByLabelText(/loan amount/i), '500');
    await user.type(screen.getByLabelText(/loan term/i), '12.5');
    await user.click(submit());

    expect(await screen.findByText('Loan amount must be at least $1,000')).toBeInTheDocument();
    expect(screen.getByText('Enter a whole number of months')).toBeInTheDocument();
    expect(screen.getByText('Select a risk band')).toBeInTheDocument();
    expect(screen.getByLabelText(/loan amount/i)).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByLabelText(/loan amount/i)).toHaveFocus();
    expect(requests).toBe(0);
  });

  it('shows a loading state, then the formatted quote', async () => {
    server.use(http.post(QUOTE_URL, async () => {
      await delay(50);
      return HttpResponse.json(QUOTE);
    }));
    const { user } = renderApp();
    await fillForm(user);

    await user.click(submit());

    expect(screen.getByRole('button', { name: /generating quote/i })).toBeDisabled();
    expect(screen.getByLabelText(/loan amount/i)).toBeDisabled();
    expect(await screen.findByText('$2,125.00')).toBeInTheDocument();
    expect(screen.getByText('0.85%')).toBeInTheDocument();
    expect(screen.getByText(QUOTE.quoteId)).toBeInTheDocument();
    expect(screen.getByText('360 months (30 years)')).toBeInTheDocument();
    expect(submit()).toBeEnabled();
  });

  it('sends the cleaned-up numbers to the API', async () => {
    let sent: unknown;
    server.use(http.post(QUOTE_URL, async ({ request }) => {
      sent = await request.json();
      return HttpResponse.json(QUOTE);
    }));
    const { user } = renderApp();
    await fillForm(user, '250,000.50', '360', 'High');

    await user.click(submit());

    await screen.findByText('$2,125.00');
    expect(sent).toEqual({ loanAmount: 250000.5, loanTermInMonths: 360, riskBand: 'HIGH' });
  });

  it('explains a temporary failure, shows the reference and lets the user retry', async () => {
    let calls = 0;
    server.use(http.post(QUOTE_URL, () => (++calls === 1
      ? problem(503, 'VENDOR_UNAVAILABLE', true)
      : HttpResponse.json(QUOTE))));
    const { user } = renderApp();
    await fillForm(user);

    await user.click(submit());

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Quote provider temporarily unavailable');
    expect(alert).toHaveTextContent('Reference: ref-123');

    await user.click(screen.getByRole('button', { name: /try again/i }));

    expect(await screen.findByText('$2,125.00')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(calls).toBe(2);
  });

  it('does not offer "Try again" when retrying cannot help', async () => {
    server.use(http.post(QUOTE_URL, () => problem(502, 'VENDOR_AUTH_FAILED', false)));
    const { user } = renderApp();
    await fillForm(user);

    await user.click(submit());

    expect(await screen.findByRole('alert')).toHaveTextContent('contact support');
    expect(screen.queryByRole('button', { name: /try again/i })).not.toBeInTheDocument();
  });

  it('shows field errors returned by the server on the matching inputs', async () => {
    server.use(http.post(QUOTE_URL, () => problem(400, 'VALIDATION_FAILED', false, {
      errors: [{ field: 'loanTermInMonths', message: 'Loan term must be at most 480 months' }],
    })));
    const { user } = renderApp();
    await fillForm(user);

    await user.click(submit());

    expect(await screen.findByText('Loan term must be at most 480 months')).toBeInTheDocument();
    expect(screen.getByLabelText(/loan term/i)).toHaveAttribute('aria-invalid', 'true');
  });

  it('explains a network failure', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.error()));
    const { user } = renderApp();
    await fillForm(user);

    await user.click(submit());

    expect(await screen.findByRole('alert')).toHaveTextContent("Can't connect");
  });

  it('clears the quote when the loan details change', async () => {
    server.use(http.post(QUOTE_URL, () => HttpResponse.json(QUOTE)));
    const { user } = renderApp();
    await fillForm(user);
    await user.click(submit());
    await screen.findByText('$2,125.00');

    await user.type(screen.getByLabelText(/loan term/i), '0');

    await waitFor(() => expect(screen.queryByText('$2,125.00')).not.toBeInTheDocument());
    expect(screen.getByText('Your quote will appear here.')).toBeInTheDocument();
  });
});
