package com.example.commissionquote.quote.domain;

/**
 * Port to whoever calculates commission. Today that's the vendor's HTTP API (see the
 * {@code vendor} package); the rest of the service only ever sees this interface.
 *
 * <p>Implementations throw a subclass of
 * {@link com.example.commissionquote.quote.vendor.exception.VendorException} on failure.
 */
public interface CommissionQuoteClient {

    CommissionQuote requestQuote(LoanDetails loan);
}
