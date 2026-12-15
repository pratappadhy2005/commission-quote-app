package com.example.commissionquote.quote.api;

import java.math.BigDecimal;

import com.example.commissionquote.quote.domain.CommissionQuote;
import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.domain.RiskBand;

/**
 * Response for {@code POST /v1/quotes}: the vendor's quote plus the loan it was for, so the
 * UI can show exactly what was quoted even if the form has changed since.
 *
 * @param commissionRate decimal fraction, e.g. 0.0075 = 0.75%
 */
public record QuoteResponse(
        String quoteId,
        BigDecimal commissionRate,
        BigDecimal totalCommission,
        BigDecimal loanAmount,
        int loanTermInMonths,
        RiskBand riskBand) {

    static QuoteResponse from(LoanDetails loan, CommissionQuote quote) {
        return new QuoteResponse(
                quote.quoteId(), quote.commissionRate(), quote.totalCommission(),
                loan.loanAmount(), loan.loanTermInMonths(), loan.riskBand());
    }
}
