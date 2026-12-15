package com.example.commissionquote.vendor.chaos;

import java.time.Duration;
import java.util.Locale;
import java.util.random.RandomGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

/**
 * Simulates real-world network conditions: random latency, random 500/503 errors and
 * occasional responses slow enough to trip the client's timeout.
 *
 * <p>Randomness and sleeping are injected, so tests are deterministic and instant.
 */
public class FailureInjector {

    private static final Logger log = LoggerFactory.getLogger(FailureInjector.class);
    static final int RETRY_AFTER_SECONDS = 1;

    private final ChaosProperties properties;
    private final RandomGenerator random;
    private final Sleeper sleeper;

    public FailureInjector(ChaosProperties properties, RandomGenerator random, Sleeper sleeper) {
        this.properties = properties;
        this.random = random;
        this.sleeper = sleeper;
    }

    /**
     * Decides the outcome for one request.
     *
     * @param scenarioHeader optional {@code X-Mock-Scenario} value; honoured only when enabled in config
     */
    public Outcome decide(String scenarioHeader) {
        if (properties.scenarioHeaderEnabled() && scenarioHeader != null && !scenarioHeader.isBlank()) {
            return parseScenario(scenarioHeader);
        }
        if (!properties.enabled()) {
            return Outcome.OK;
        }
        double roll = random.nextDouble();
        if (roll < properties.failureRate()) {
            return random.nextBoolean() ? Outcome.ERROR : Outcome.UNAVAILABLE;
        }
        if (roll < properties.failureRate() + properties.slowRate()) {
            return Outcome.SLOW;
        }
        return Outcome.OK;
    }

    /** Throws for failure outcomes; does nothing otherwise. */
    public void failIfRequired(Outcome outcome) {
        switch (outcome) {
            case ERROR -> {
                log.info("Simulating vendor failure: 500");
                throw new SimulatedVendorFailureException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Simulated internal vendor error", null);
            }
            case UNAVAILABLE -> {
                log.info("Simulating vendor failure: 503");
                throw new SimulatedVendorFailureException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Simulated vendor outage", RETRY_AFTER_SECONDS);
            }
            case OK, SLOW -> {
                // no failure
            }
        }
    }

    /** Applies the delay that matches the outcome: a long one for SLOW, normal jitter otherwise. */
    public void delay(Outcome outcome) {
        if (outcome == Outcome.SLOW) {
            log.info("Simulating slow vendor response: {} ms", properties.slowDelay().toMillis());
            sleeper.sleep(properties.slowDelay());
        } else if (properties.enabled()) {
            sleeper.sleep(randomLatency());
        }
    }

    private Duration randomLatency() {
        long min = properties.minLatency().toMillis();
        long max = properties.maxLatency().toMillis();
        return Duration.ofMillis(min == max ? min : random.nextLong(min, max + 1));
    }

    private static Outcome parseScenario(String value) {
        try {
            return Outcome.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            // Unknown scenario values are ignored rather than failing the request.
            return Outcome.OK;
        }
    }
}
