package com.example.commissionquote.vendor.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Response body as defined in contracts/vendor-commission-api.yaml. */
public record CommissionQuoteResponse(UUID quoteId, BigDecimal commissionRate, BigDecimal totalCommission) {
}
