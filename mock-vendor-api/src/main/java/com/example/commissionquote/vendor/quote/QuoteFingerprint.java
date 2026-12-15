package com.example.commissionquote.vendor.quote;

import java.math.BigDecimal;

import com.example.commissionquote.vendor.api.CommissionQuoteRequest;
import com.example.commissionquote.vendor.pricing.RiskBand;

/**
 * What makes two requests "the same" for idempotency. The amount is normalised so that
 * 1000 and 1000.00 are treated as equal (BigDecimal.equals would say they differ).
 */
record QuoteFingerprint(BigDecimal loanAmount, int loanTermInMonths, RiskBand riskBand) {

    static QuoteFingerprint of(CommissionQuoteRequest request) {
        return new QuoteFingerprint(
                request.loanAmount().stripTrailingZeros(),
                request.loanTermInMonths(),
                request.riskBand());
    }
}
