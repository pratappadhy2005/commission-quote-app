package com.example.commissionquote.quote.vendor;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.commissionquote.quote.vendor.exception.VendorException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalBiFunction;
import io.github.resilience4j.core.functions.Either;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

/**
 * Builds the retry and circuit-breaker policies for vendor calls.
 *
 * <p>Retry rules:
 * <ul>
 *   <li>Only retryable failures (5xx, 429, timeouts, connection errors). Never 4xx: a bad
 *       request or a bad API key won't fix itself.</li>
 *   <li>Exponential backoff with jitter, so many clients failing at once don't all retry
 *       in lock-step.</li>
 *   <li>If the vendor sends Retry-After we respect it, capped at {@code maxBackoff} so the
 *       overall timeout budget still holds.</li>
 * </ul>
 */
public final class VendorResilience {

    private static final Logger log = LoggerFactory.getLogger(VendorResilience.class);
    private static final Predicate<Throwable> IS_RETRYABLE =
            e -> e instanceof VendorException vendorException && vendorException.isRetryable();

    /** Each wait is randomised to between 50% and 150% of the exponential value. */
    static final double JITTER = 0.5;

    private VendorResilience() {
    }

    public static Retry retry(VendorProperties.Retry config) {
        return retry(config, () -> ThreadLocalRandom.current().nextDouble());
    }

    static Retry retry(VendorProperties.Retry config, DoubleSupplier random) {
        Retry retry = Retry.of("vendor", RetryConfig.custom()
                .maxAttempts(config.maxAttempts())
                .retryOnException(IS_RETRYABLE)
                .intervalBiFunction(backoff(config, random))
                .build());
        retry.getEventPublisher().onRetry(event -> log.warn(
                "Vendor call failed, retrying: attempt={}, waitMs={}, cause={}",
                event.getNumberOfRetryAttempts(), event.getWaitInterval().toMillis(),
                event.getLastThrowable().getClass().getSimpleName()));
        return retry;
    }

    public static CircuitBreaker circuitBreaker(VendorProperties.CircuitBreaker config) {
        CircuitBreaker circuitBreaker = CircuitBreaker.of("vendor", CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(config.slidingWindowSize())
                .minimumNumberOfCalls(config.minimumNumberOfCalls())
                .failureRateThreshold(config.failureRateThreshold())
                .waitDurationInOpenState(config.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(config.permittedCallsInHalfOpenState())
                // Only outages count against the vendor. A 401 or 400 is our problem, not theirs.
                .recordException(IS_RETRYABLE)
                .build());
        circuitBreaker.getEventPublisher().onStateTransition(event -> log.warn(
                "Vendor circuit breaker {}", event.getStateTransition()));
        return circuitBreaker;
    }

    /** Wait before retry number {@code attempt} (1 = first retry), in milliseconds. */
    static IntervalBiFunction<Object> backoff(VendorProperties.Retry config, DoubleSupplier random) {
        long maxMillis = config.maxBackoff().toMillis();
        return (attempt, outcome) -> {
            Duration retryAfter = retryAfter(outcome);
            if (retryAfter != null) {
                return Math.min(retryAfter.toMillis(), maxMillis);
            }
            double exponential = config.initialBackoff().toMillis() * Math.pow(config.multiplier(), attempt - 1);
            double jitterFactor = 1 - JITTER + (2 * JITTER * random.getAsDouble());
            return Math.min(Math.round(exponential * jitterFactor), maxMillis);
        };
    }

    private static Duration retryAfter(Either<Throwable, Object> outcome) {
        if (outcome != null && outcome.isLeft()
                && outcome.getLeft() instanceof VendorUnavailableException unavailable) {
            return unavailable.retryAfter().orElse(null);
        }
        return null;
    }
}
