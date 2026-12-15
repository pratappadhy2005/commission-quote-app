package com.example.commissionquote.quote.vendor.exception;

import java.time.Duration;
import java.util.Optional;

/** Vendor returned 5xx or 429, couldn't be reached, or the circuit breaker is open. */
public final class VendorUnavailableException extends VendorException {

    private final Duration retryAfter;

    public VendorUnavailableException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public VendorUnavailableException(String message, Throwable cause) {
        super(message, cause);
        this.retryAfter = null;
    }

    /** How long the vendor asked us to wait, if it said. */
    public Optional<Duration> retryAfter() {
        return Optional.ofNullable(retryAfter);
    }

    @Override
    public boolean isRetryable() {
        return true;
    }
}
