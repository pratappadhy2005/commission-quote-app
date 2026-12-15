export const RISK_BANDS = ['LOW', 'MEDIUM', 'HIGH'] as const;
export type RiskBand = (typeof RISK_BANDS)[number];

/** Body of POST /api/v1/quotes. */
export interface QuoteRequest {
  loanAmount: number;
  loanTermInMonths: number;
  riskBand: RiskBand;
}

/** Successful response from POST /api/v1/quotes. */
export interface Quote {
  quoteId: string;
  /** Decimal fraction: 0.0085 = 0.85% */
  commissionRate: number;
  totalCommission: number;
  loanAmount: number;
  loanTermInMonths: number;
  riskBand: RiskBand;
}

export interface FieldError {
  field: string;
  message: string;
}
