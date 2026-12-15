import type { UseFormRegisterReturn } from 'react-hook-form';
import { RISK_BANDS } from '../../api/types';
import { formatRiskBand } from '../../lib/format';

interface RiskBandFieldProps {
  registration: UseFormRegisterReturn<'riskBand'>;
  error?: string | undefined;
}

/** Radio group shown as segmented buttons: one tap on mobile, arrow keys on desktop. */
export function RiskBandField({ registration, error }: RiskBandFieldProps) {
  const errorId = error ? 'riskBand-error' : undefined;
  return (
    <fieldset aria-describedby={errorId} aria-invalid={error ? true : undefined}>
      <legend className="text-sm font-semibold text-gray-900">Risk band</legend>
      <div className="mt-2 grid grid-cols-3 gap-2">
        {RISK_BANDS.map((band) => (
          <label
            key={band}
            className={`flex min-h-11 cursor-pointer items-center justify-center rounded-lg bg-white px-3 text-sm font-semibold
              text-gray-900 ring-1 ring-inset transition-colors hover:bg-gray-50
              has-checked:bg-blue-900 has-checked:text-white has-checked:ring-blue-900
              has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-blue-900
              ${error ? 'ring-red-600' : 'ring-gray-400'}`}
          >
            <input type="radio" value={band} className="sr-only" {...registration} />
            {formatRiskBand(band)}
          </label>
        ))}
      </div>
      {error && (
        <p id={errorId} className="mt-1.5 text-sm font-medium text-red-700">
          {error}
        </p>
      )}
    </fieldset>
  );
}
