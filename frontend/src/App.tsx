import { useCallback } from 'react';
import { QuoteError } from './features/quote/QuoteError';
import { QuoteForm } from './features/quote/QuoteForm';
import { QuoteResult } from './features/quote/QuoteResult';
import { useGenerateQuote } from './features/quote/useGenerateQuote';

export function App() {
  const quote = useGenerateQuote();
  const { reset, mutate } = quote;

  const handleEdit = useCallback(() => {
    reset();
  }, [reset]);

  const retry = () => {
    if (quote.variables) mutate(quote.variables);
  };

  return (
    <div className="min-h-dvh bg-gray-100 text-gray-900">
      <header className="bg-blue-900 text-white">
        <div className="mx-auto max-w-5xl px-4 py-5 sm:px-6">
          <h1 className="text-xl font-bold sm:text-2xl">Commission Quote</h1>
          <p className="mt-1 text-sm text-blue-100">Enter the loan details to get a commission quote from our provider.</p>
        </div>
      </header>

      <main className="mx-auto grid max-w-5xl gap-6 px-4 py-6 sm:px-6 sm:py-8 lg:grid-cols-5">
        <section aria-labelledby="loan-details-heading" className="rounded-xl bg-white p-6 shadow-sm ring-1 ring-gray-300 lg:col-span-2">
          <h2 id="loan-details-heading" className="mb-6 text-lg font-semibold text-gray-900">
            Loan details
          </h2>
          <QuoteForm
            onSubmit={mutate}
            onEdit={handleEdit}
            isSubmitting={quote.isPending}
            serverErrors={quote.error?.fieldErrors}
          />
        </section>

        <div className="lg:col-span-3" aria-live="polite">
          {quote.isPending && (
            <p className="rounded-xl bg-white p-6 text-sm font-medium text-gray-800 shadow-sm ring-1 ring-gray-300">
              Generating your quote…
            </p>
          )}
          {quote.isSuccess && <QuoteResult quote={quote.data} />}
          {quote.isError && <QuoteError error={quote.error} onRetry={retry} />}
          {quote.isIdle && (
            <p className="rounded-xl border border-dashed border-gray-400 p-6 text-sm text-gray-700">
              Your quote will appear here.
            </p>
          )}
        </div>
      </main>
    </div>
  );
}
