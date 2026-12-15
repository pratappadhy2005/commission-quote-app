package com.example.commissionquote.vendor.pricing;

import java.math.BigDecimal;

/**
 * @param rate  decimal fraction, e.g. 0.0075 = 0.75%
 * @param total commission amount, 2 decimal places
 */
public record Commission(BigDecimal rate, BigDecimal total) {
}
