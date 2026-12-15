package com.example.commissionquote.quote.vendor.exception;

/**
 * The vendor said our request was invalid (4xx). We validate before calling, so this
 * means our rules and the vendor's have drifted apart - a bug on our side.
 */
public final class VendorRejectedException extends VendorException {

    public VendorRejectedException(String message) {
        super(message);
    }

    @Override
    public boolean isRetryable() {
        return false;
    }
}
