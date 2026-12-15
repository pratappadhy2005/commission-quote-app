package com.example.commissionquote.vendor.pricing;

import java.math.BigDecimal;

/**
 * Risk bands from the vendor contract. Each band carries its base commission rate
 * (placeholder values - the real vendor's pricing is unknown, see docs/assumptions.md).
 */
public enum RiskBand {
    LOW(new BigDecimal("0.0050")),
    MEDIUM(new BigDecimal("0.0075")),
    HIGH(new BigDecimal("0.0100"));

    private final BigDecimal baseRate;

    RiskBand(BigDecimal baseRate) {
        this.baseRate = baseRate;
    }

    public BigDecimal baseRate() {
        return baseRate;
    }
}
