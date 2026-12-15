package com.example.commissionquote.vendor.chaos;

/** What the mock vendor does with a request. */
public enum Outcome {
    /** Normal response after a small random latency. */
    OK,
    /** 500 Internal Server Error. */
    ERROR,
    /** 503 Service Unavailable with a Retry-After header. */
    UNAVAILABLE,
    /** The quote is created, but the response is delayed past the client's timeout. */
    SLOW
}
