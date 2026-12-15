import { describe, expect, it } from 'vitest';
import { quoteFormSchema } from './quoteFormSchema';

const valid = { loanAmount: '250000', loanTermInMonths: '360', riskBand: 'MEDIUM' };

function errorFor(field: keyof typeof valid, value: string): string | undefined {
  const result = quoteFormSchema.safeParse({ ...valid, [field]: value });
  return result.success ? undefined : result.error.issues.find((issue) => issue.path[0] === field)?.message;
}

describe('quoteFormSchema', () => {
  it('turns valid input into a typed request', () => {
    expect(quoteFormSchema.parse(valid)).toEqual({ loanAmount: 250000, loanTermInMonths: 360, riskBand: 'MEDIUM' });
  });

  it.each([
    ['250,000', 250000],
    ['250 000.50', 250000.5],
    [' 1000 ', 1000],
    ['10000000', 10_000_000],
    ['1234.5', 1234.5],
  ])('accepts loan amount %j', (input, expected) => {
    expect(quoteFormSchema.parse({ ...valid, loanAmount: input }).loanAmount).toBe(expected);
  });

  it.each([
    ['', 'Loan amount is required'],
    ['abc', 'Enter a dollar amount, e.g. 250000 or 250000.50'],
    ['1e5', 'Enter a dollar amount, e.g. 250000 or 250000.50'],
    ['-5000', 'Enter a dollar amount, e.g. 250000 or 250000.50'],
    ['1000.001', 'Enter a dollar amount, e.g. 250000 or 250000.50'],
    ['$5000', 'Enter a dollar amount, e.g. 250000 or 250000.50'],
    ['999.99', 'Loan amount must be at least $1,000'],
    ['0', 'Loan amount must be at least $1,000'],
    ['10000000.01', 'Loan amount must be at most $10,000,000'],
  ])('rejects loan amount %j', (input, message) => {
    expect(errorFor('loanAmount', input)).toBe(message);
  });

  it.each([
    ['', 'Loan term is required'],
    ['12.5', 'Enter a whole number of months'],
    ['-12', 'Enter a whole number of months'],
    ['ten', 'Enter a whole number of months'],
    ['0', 'Loan term must be at least 1 month'],
    ['481', 'Loan term must be at most 480 months'],
  ])('rejects loan term %j', (input, message) => {
    expect(errorFor('loanTermInMonths', input)).toBe(message);
  });

  it.each(['', 'low', 'EXTREME'])('rejects risk band %j', (input) => {
    expect(errorFor('riskBand', input)).toBe('Select a risk band');
  });
});
