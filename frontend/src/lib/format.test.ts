import { describe, expect, it } from 'vitest';
import { formatCurrency, formatRate, formatTerm } from './format';

describe('format', () => {
  it('formats money as Australian dollars', () => {
    expect(formatCurrency(2125)).toBe('$2,125.00');
    expect(formatCurrency(110000)).toBe('$110,000.00');
  });

  it('shows decimal-fraction rates as percentages', () => {
    expect(formatRate(0.0085)).toBe('0.85%');
    expect(formatRate(0.005)).toBe('0.50%');
    expect(formatRate(0.01125)).toBe('1.125%');
  });

  it('adds years to whole-year terms', () => {
    expect(formatTerm(360)).toBe('360 months (30 years)');
    expect(formatTerm(12)).toBe('12 months (1 year)');
    expect(formatTerm(18)).toBe('18 months');
    expect(formatTerm(1)).toBe('1 month');
  });
});
