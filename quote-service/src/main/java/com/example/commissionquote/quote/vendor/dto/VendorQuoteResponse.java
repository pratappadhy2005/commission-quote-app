package com.example.commissionquote.quote.vendor.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Response body as the vendor contract defines it.
 *
 * <p>Unknown fields are ignored here, unlike our own API which rejects them: the vendor
 * adding a field to its response is a compatible change and must not break us.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VendorQuoteResponse(String quoteId, BigDecimal commissionRate, BigDecimal totalCommission) {
}
