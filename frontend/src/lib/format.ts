const currency = new Intl.NumberFormat('en-AU', { style: 'currency', currency: 'AUD' });
const percent = new Intl.NumberFormat('en-AU', { style: 'percent', minimumFractionDigits: 2, maximumFractionDigits: 3 });

/** 2125 -> "$2,125.00" */
export function formatCurrency(amount: number): string {
  return currency.format(amount);
}

/** 0.0085 -> "0.85%" (the API sends rates as decimal fractions) */
export function formatRate(rate: number): string {
  return percent.format(rate);
}

/** 360 -> "360 months (30 years)", 18 -> "18 months" */
export function formatTerm(months: number): string {
  const unit = months === 1 ? 'month' : 'months';
  if (months >= 12 && months % 12 === 0) {
    const years = months / 12;
    return `${months} ${unit} (${years} ${years === 1 ? 'year' : 'years'})`;
  }
  return `${months} ${unit}`;
}

const RISK_LABELS = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High' } as const;

export function formatRiskBand(band: keyof typeof RISK_LABELS): string {
  return RISK_LABELS[band];
}
