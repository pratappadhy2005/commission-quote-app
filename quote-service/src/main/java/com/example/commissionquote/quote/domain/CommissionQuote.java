package com.example.commissionquote.quote.domain;

import java.math.BigDecimal;

/**
 * What the vendor told us, in our own terms.
 *
 * @param commissionRate decimal fraction, e.g. 0.0075 = 0.75%
 */
public record CommissionQuote(String quoteId, BigDecimal commissionRate, BigDecimal totalCommission) {
}
