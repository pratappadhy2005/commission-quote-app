package com.example.commissionquote.quote.vendor.exception;

/** The vendor didn't answer within the read timeout. */
public final class VendorTimeoutException extends VendorException {

    public VendorTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public boolean isRetryable() {
        return true;
    }
}
