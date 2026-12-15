package com.example.commissionquote.quote.vendor;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Everything needed to talk to the vendor, bound from {@code vendor.*} and validated at
 * startup: the service refuses to start without a base URL and an API key.
 *
 * <p>Timeout budget (see docs/assumptions.md): every inner timeout must be shorter than
 * the one wrapping it, so worst case here (3 x read timeout + backoffs) has to stay under
 * the gateway's timeout.
 */
@Validated
@ConfigurationProperties("vendor")
public record VendorProperties(
        @NotNull URI baseUrl,
        @NotBlank String apiKey,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @Valid @NotNull Retry retry,
        @Valid @NotNull CircuitBreaker circuitBreaker) {

    /**
     * @param maxAttempts    total attempts including the first one
     * @param initialBackoff wait before the first retry; doubles (by {@code multiplier}) each time
     * @param maxBackoff     upper bound for any single wait, including a vendor's Retry-After
     */
    public record Retry(
            @Min(1) @Max(5) int maxAttempts,
            @NotNull Duration initialBackoff,
            @DecimalMin("1.0") double multiplier,
            @NotNull Duration maxBackoff) {
    }

    /**
     * Count-based circuit breaker: once {@code failureRateThreshold}% of the last
     * {@code slidingWindowSize} calls failed (after at least {@code minimumNumberOfCalls}),
     * calls fail fast for {@code waitDurationInOpenState} instead of queueing up behind a
     * vendor that is down.
     */
    public record CircuitBreaker(
            @DecimalMin("1") @DecimalMax("100") float failureRateThreshold,
            @Min(1) int slidingWindowSize,
            @Min(1) int minimumNumberOfCalls,
            @NotNull Duration waitDurationInOpenState,
            @Min(1) int permittedCallsInHalfOpenState) {
    }

    /** Records print every field by default; the API key must never end up in a log. */
    @Override
    public String toString() {
        return "VendorProperties[baseUrl=" + baseUrl + ", apiKey=****, connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout + ", retry=" + retry + ", circuitBreaker=" + circuitBreaker + "]";
    }
}
