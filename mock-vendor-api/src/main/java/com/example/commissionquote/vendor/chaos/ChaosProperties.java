package com.example.commissionquote.vendor.chaos;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * Failure simulation settings, bound from {@code vendor.chaos.*}.
 *
 * @param enabled                 master switch; when false every request succeeds immediately
 * @param failureRate             share of requests that fail with 500/503 (0.0 - 1.0)
 * @param slowRate                share of requests that respond after {@code slowDelay}
 * @param slowDelay               how long a "slow" response takes; should exceed the client's read timeout
 * @param minLatency              lower bound of the normal random latency
 * @param maxLatency              upper bound of the normal random latency
 * @param scenarioHeaderEnabled   allow {@code X-Mock-Scenario} to force an outcome (dev/test only)
 */
@Validated
@ConfigurationProperties("vendor.chaos")
public record ChaosProperties(
        boolean enabled,
        @DecimalMin("0.0") @DecimalMax("1.0") double failureRate,
        @DecimalMin("0.0") @DecimalMax("1.0") double slowRate,
        @NotNull Duration slowDelay,
        @NotNull Duration minLatency,
        @NotNull Duration maxLatency,
        boolean scenarioHeaderEnabled) {

    @AssertTrue(message = "failureRate + slowRate must not exceed 1.0")
    boolean isRatesWithinBounds() {
        return failureRate + slowRate <= 1.0;
    }

    @AssertTrue(message = "minLatency must not be greater than maxLatency")
    boolean isLatencyRangeValid() {
        return minLatency == null || maxLatency == null || minLatency.compareTo(maxLatency) <= 0;
    }
}
