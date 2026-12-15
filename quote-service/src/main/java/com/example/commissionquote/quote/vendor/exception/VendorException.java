package com.example.commissionquote.quote.vendor.exception;

/**
 * Base for every way a call to the vendor can fail. Sealed, so the API layer's mapping
 * from failure to HTTP response is checked by the compiler: a new failure type won't
 * compile until it has a mapping.
 */
public abstract sealed class VendorException extends RuntimeException
        permits VendorUnavailableException, VendorTimeoutException, VendorAuthException,
        VendorRejectedException, VendorBadResponseException {

    protected VendorException(String message) {
        super(message);
    }

    protected VendorException(String message, Throwable cause) {
        super(message, cause);
    }

    /** Whether trying again could succeed. Drives both our retries and what we tell the user. */
    public abstract boolean isRetryable();
}
