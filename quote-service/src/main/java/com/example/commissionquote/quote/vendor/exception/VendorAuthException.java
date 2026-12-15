package com.example.commissionquote.quote.vendor.exception;

/**
 * The vendor rejected our API key (401/403). That's our misconfiguration, not the user's
 * fault, and retrying can't fix it.
 */
public final class VendorAuthException extends VendorException {

    public VendorAuthException(String message) {
        super(message);
    }

    @Override
    public boolean isRetryable() {
        return false;
    }
}
