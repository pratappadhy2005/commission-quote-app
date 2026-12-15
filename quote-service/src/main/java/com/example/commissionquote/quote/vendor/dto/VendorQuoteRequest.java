package com.example.commissionquote.quote.vendor.dto;

import java.math.BigDecimal;

import com.example.commissionquote.quote.domain.LoanDetails;

/** Request body exactly as the vendor contract defines it. */
public record VendorQuoteRequest(BigDecimal loanAmount, int loanTermInMonths, String riskBand) {

    public static VendorQuoteRequest from(LoanDetails loan) {
        return new VendorQuoteRequest(loan.loanAmount(), loan.loanTermInMonths(), loan.riskBand().name());
    }
}
