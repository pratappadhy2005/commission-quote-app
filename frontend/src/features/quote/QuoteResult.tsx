import type { Quote } from '../../api/types';
import { formatCurrency, formatRate, formatRiskBand, formatTerm } from '../../lib/format';

/** The quote, plus the loan it was calculated for. */
export function QuoteResult({ quote }: { quote: Quote }) {
  return (
    <section aria-labelledby="quote-result-heading" className="rounded-xl border border-emerald-300 bg-white p-6 shadow-sm">
      <h2 id="quote-result-heading" className="text-sm font-semibold tracking-wide text-emerald-800 uppercase">
        Commission quote
      </h2>

      <dl className="mt-4 grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <dt className="text-sm font-medium text-gray-700">Total commission</dt>
          <dd className="mt-1 text-4xl font-bold tracking-tight text-gray-900">{formatCurrency(quote.totalCommission)}</dd>
        </div>
        <div>
          <dt className="text-sm font-medium text-gray-700">Commission rate</dt>
          <dd className="mt-1 text-xl font-semibold text-gray-900">{formatRate(quote.commissionRate)}</dd>
        </div>
        <div>
          <dt className="text-sm font-medium text-gray-700">Quote ID</dt>
          <dd className="mt-1 font-mono text-sm break-all text-gray-900">{quote.quoteId}</dd>
        </div>
      </dl>

      <div className="mt-6 border-t border-gray-300 pt-4">
        <h3 className="text-sm font-semibold text-gray-900">Quoted for</h3>
        <dl className="mt-2 grid grid-cols-1 gap-x-6 gap-y-2 text-sm sm:grid-cols-3">
          <div>
            <dt className="text-gray-700">Loan amount</dt>
            <dd className="font-semibold text-gray-900">{formatCurrency(quote.loanAmount)}</dd>
          </div>
          <div>
            <dt className="text-gray-700">Term</dt>
            <dd className="font-semibold text-gray-900">{formatTerm(quote.loanTermInMonths)}</dd>
          </div>
          <div>
            <dt className="text-gray-700">Risk band</dt>
            <dd className="font-semibold text-gray-900">{formatRiskBand(quote.riskBand)}</dd>
          </div>
        </dl>
      </div>
    </section>
  );
}
