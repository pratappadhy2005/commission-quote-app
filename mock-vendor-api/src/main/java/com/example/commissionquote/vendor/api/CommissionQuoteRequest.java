package com.example.commissionquote.vendor.api;

import java.math.BigDecimal;

import com.example.commissionquote.vendor.pricing.RiskBand;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Request body as defined in contracts/vendor-commission-api.yaml. */
public record CommissionQuoteRequest(
        @NotNull
        @DecimalMin("1000.00")
        @DecimalMax("10000000.00")
        @Digits(integer = 8, fraction = 2)
        BigDecimal loanAmount,

        @NotNull
        @Min(1)
        @Max(480)
        Integer loanTermInMonths,

        @NotNull
        RiskBand riskBand) {
}
