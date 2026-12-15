package com.example.commissionquote.quote.api;

import java.math.BigDecimal;

import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.domain.RiskBand;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for {@code POST /v1/quotes}. These rules are the source of truth (the
 * frontend repeats them for user experience). They match the vendor's rules, so a valid
 * request here is never rejected by the vendor - if it is, that's contract drift.
 */
public record QuoteRequest(
        @NotNull(message = "Loan amount is required")
        @DecimalMin(value = "1000.00", message = "Loan amount must be at least 1,000")
        @DecimalMax(value = "10000000.00", message = "Loan amount must be at most 10,000,000")
        @Digits(integer = 8, fraction = 2, message = "Loan amount can have at most 2 decimal places")
        BigDecimal loanAmount,

        @NotNull(message = "Loan term is required")
        @Min(value = 1, message = "Loan term must be at least 1 month")
        @Max(value = 480, message = "Loan term must be at most 480 months")
        Integer loanTermInMonths,

        @NotNull(message = "Risk band is required")
        RiskBand riskBand) {

    LoanDetails toLoanDetails() {
        return new LoanDetails(loanAmount, loanTermInMonths, riskBand);
    }
}
