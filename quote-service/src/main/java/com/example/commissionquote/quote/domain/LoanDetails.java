package com.example.commissionquote.quote.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** The loan a quote is requested for. Already validated by the time it gets here. */
public record LoanDetails(BigDecimal loanAmount, int loanTermInMonths, RiskBand riskBand) {

    public LoanDetails {
        Objects.requireNonNull(loanAmount, "loanAmount");
        Objects.requireNonNull(riskBand, "riskBand");
    }
}
