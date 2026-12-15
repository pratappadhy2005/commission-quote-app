package com.example.commissionquote.vendor.chaos;

import org.springframework.http.HttpStatus;

/** Thrown when the failure simulator decides this request should fail. */
public class SimulatedVendorFailureException extends RuntimeException {

    private final HttpStatus status;
    private final Integer retryAfterSeconds;

    SimulatedVendorFailureException(HttpStatus status, String message, Integer retryAfterSeconds) {
        super(message);
        this.status = status;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public HttpStatus status() {
        return status;
    }

    /** Seconds the client should wait before retrying, or {@code null} if not specified. */
    public Integer retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
