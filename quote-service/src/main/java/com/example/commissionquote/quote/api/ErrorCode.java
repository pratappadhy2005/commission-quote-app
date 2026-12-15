package com.example.commissionquote.quote.api;

import org.springframework.http.HttpStatus;

/**
 * Stable, machine-readable error codes. The frontend switches on these, never on messages,
 * so wording can change without breaking clients.
 *
 * <p>Vendor problems are never passed through as-is. For example a vendor 401 becomes 502
 * VENDOR_AUTH_FAILED: the user is authenticated fine, it's our credentials that are wrong.
 */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, false),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, false),
    NOT_FOUND(HttpStatus.NOT_FOUND, false),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, false),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, false),
    VENDOR_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, true),
    VENDOR_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, true),
    VENDOR_AUTH_FAILED(HttpStatus.BAD_GATEWAY, false),
    VENDOR_REJECTED(HttpStatus.BAD_GATEWAY, false),
    VENDOR_BAD_RESPONSE(HttpStatus.BAD_GATEWAY, false),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, false);

    private final HttpStatus status;
    private final boolean retryable;

    ErrorCode(HttpStatus status, boolean retryable) {
        this.status = status;
        this.retryable = retryable;
    }

    public HttpStatus status() {
        return status;
    }

    /** Whether the user should be offered "Try again". */
    public boolean retryable() {
        return retryable;
    }

    static ErrorCode forStatus(int status) {
        return switch (status) {
            case 404 -> NOT_FOUND;
            case 405 -> METHOD_NOT_ALLOWED;
            case 415 -> UNSUPPORTED_MEDIA_TYPE;
            case 400 -> MALFORMED_REQUEST;
            default -> status >= 500 ? INTERNAL_ERROR : MALFORMED_REQUEST;
        };
    }
}
