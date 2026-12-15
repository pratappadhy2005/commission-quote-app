package com.example.commissionquote.vendor.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import org.springframework.stereotype.Component;

/**
 * Pure pricing logic: no I/O, no randomness, so it can be tested exhaustively.
 *
 * <pre>
 * rate  = riskBand.baseRate + (term > 120 months ? 0.0010 : 0)
 * total = loanAmount x rate, rounded HALF_EVEN to 2 dp
 * </pre>
 *
 * HALF_EVEN (banker's rounding) avoids a systematic upward bias across many quotes.
 */
@Component
public class CommissionCalculator {

    static final int LONG_TERM_THRESHOLD_MONTHS = 120;
    static final BigDecimal LONG_TERM_LOADING = new BigDecimal("0.0010");
    private static final int MONEY_SCALE = 2;

    public Commission calculate(BigDecimal loanAmount, int loanTermInMonths, RiskBand riskBand) {
        Objects.requireNonNull(loanAmount, "loanAmount");
        Objects.requireNonNull(riskBand, "riskBand");
        if (loanAmount.signum() <= 0) {
            throw new IllegalArgumentException("loanAmount must be positive");
        }
        if (loanTermInMonths <= 0) {
            throw new IllegalArgumentException("loanTermInMonths must be positive");
        }

        BigDecimal rate = riskBand.baseRate();
        if (loanTermInMonths > LONG_TERM_THRESHOLD_MONTHS) {
            rate = rate.add(LONG_TERM_LOADING);
        }
        BigDecimal total = loanAmount.multiply(rate).setScale(MONEY_SCALE, RoundingMode.HALF_EVEN);
        return new Commission(rate, total);
    }
}
