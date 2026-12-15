package com.example.commissionquote.vendor.idempotency;

/** The same Idempotency-Key was reused with a different request body. */
public class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException() {
        super("Idempotency-Key has already been used with a different request");
    }
}
