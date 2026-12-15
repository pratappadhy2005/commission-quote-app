package com.example.commissionquote.quote.domain;

/**
 * Our own copy of the risk bands. Services never share code: quote-service owns its
 * model, and the vendor package translates to and from the vendor's.
 */
public enum RiskBand {
    LOW,
    MEDIUM,
    HIGH
}
