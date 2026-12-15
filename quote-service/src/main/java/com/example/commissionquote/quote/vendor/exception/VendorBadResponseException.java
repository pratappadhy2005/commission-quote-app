package com.example.commissionquote.quote.vendor.exception;

/** The vendor answered, but not with something that matches the contract. */
public final class VendorBadResponseException extends VendorException {

    public VendorBadResponseException(String message) {
        super(message);
    }

    public VendorBadResponseException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public boolean isRetryable() {
        return false;
    }
}
