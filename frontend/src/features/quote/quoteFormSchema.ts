import { z } from 'zod';
import { RISK_BANDS, type RiskBand } from '../../api/types';

/**
 * Form rules. They mirror quote-service's validation for a fast, friendly experience; the
 * backend stays the source of truth and its field errors are shown too if they ever differ.
 *
 * Inputs are plain text, not <input type="number">: number inputs accept "1e5", change value
 * on scroll, and hand back an empty string for anything they can't parse. Text plus explicit
 * patterns gives predictable behaviour and clear messages.
 */
const loanAmount = z
  .string()
  .transform((value) => value.replace(/[\s,]/g, '')) // allow "250,000" and "250 000"
  .pipe(
    z
      .string()
      .min(1, 'Loan amount is required')
      .regex(/^\d+(\.\d{1,2})?$/, 'Enter a dollar amount, e.g. 250000 or 250000.50'),
  )
  .transform(Number)
  .pipe(
    z
      .number()
      .min(1_000, 'Loan amount must be at least $1,000')
      .max(10_000_000, 'Loan amount must be at most $10,000,000'),
  );

const loanTermInMonths = z
  .string()
  .trim()
  .pipe(z.string().min(1, 'Loan term is required').regex(/^\d+$/, 'Enter a whole number of months'))
  .transform(Number)
  .pipe(z.number().min(1, 'Loan term must be at least 1 month').max(480, 'Loan term must be at most 480 months'));

const riskBand = z
  .string()
  .refine((value) => (RISK_BANDS as readonly string[]).includes(value), 'Select a risk band')
  .transform((value) => value as RiskBand);

export const quoteFormSchema = z.object({ loanAmount, loanTermInMonths, riskBand });

/** What the inputs hold (strings). */
export type QuoteFormValues = z.input<typeof quoteFormSchema>;

export const EMPTY_FORM: QuoteFormValues = { loanAmount: '', loanTermInMonths: '', riskBand: '' };
