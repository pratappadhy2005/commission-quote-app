package com.example.commissionquote.vendor.chaos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;

class FailureInjectorTest {

    private static final Duration SLOW_DELAY = Duration.ofSeconds(5);
    private final List<Duration> sleeps = new ArrayList<>();

    @ParameterizedTest(name = "roll {0}, coin {1} -> {2}")
    @CsvSource({
            "0.00, true,  ERROR",       // inside the 20% failure band
            "0.19, false, UNAVAILABLE",
            "0.20, true,  SLOW",        // inside the 5% slow band [0.20, 0.25)
            "0.24, true,  SLOW",
            "0.26, true,  OK",          // everything else succeeds
            "0.99, true,  OK",
    })
    void randomOutcomeFollowsConfiguredRates(double roll, boolean coin, Outcome expected) {
        FailureInjector injector = injector(chaos(true, false), new FixedRandom(roll, coin, 0));

        assertThat(injector.decide(null)).isEqualTo(expected);
    }

    @Test
    void neverFailsWhenChaosIsDisabled() {
        FailureInjector injector = injector(chaos(false, false), new FixedRandom(0.0, true, 0));

        assertThat(injector.decide(null)).isEqualTo(Outcome.OK);
    }

    @ParameterizedTest
    @CsvSource({"UNAVAILABLE, UNAVAILABLE", "error, ERROR", " slow , SLOW", "ok, OK", "nonsense, OK"})
    void scenarioHeaderForcesOutcomeWhenEnabled(String header, Outcome expected) {
        FailureInjector injector = injector(chaos(false, true), new FixedRandom(0.99, true, 0));

        assertThat(injector.decide(header)).isEqualTo(expected);
    }

    @Test
    void scenarioHeaderIsIgnoredWhenDisabled() {
        FailureInjector injector = injector(chaos(true, false), new FixedRandom(0.99, true, 0));

        assertThat(injector.decide("UNAVAILABLE")).isEqualTo(Outcome.OK);
    }

    @Test
    void errorOutcomeThrows500WithoutRetryAfter() {
        FailureInjector injector = injector(chaos(true, false), new FixedRandom(0.5, true, 0));

        var ex = catchThrowableOfType(SimulatedVendorFailureException.class,
                () -> injector.failIfRequired(Outcome.ERROR));

        assertThat(ex.status()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(ex.retryAfterSeconds()).isNull();
    }

    @Test
    void unavailableOutcomeThrows503WithRetryAfter() {
        FailureInjector injector = injector(chaos(true, false), new FixedRandom(0.5, true, 0));

        var ex = catchThrowableOfType(SimulatedVendorFailureException.class,
                () -> injector.failIfRequired(Outcome.UNAVAILABLE));

        assertThat(ex.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(ex.retryAfterSeconds()).isEqualTo(FailureInjector.RETRY_AFTER_SECONDS);
    }

    @Test
    void successOutcomesDoNotThrow() {
        FailureInjector injector = injector(chaos(true, false), new FixedRandom(0.5, true, 0));

        assertThatNoException().isThrownBy(() -> injector.failIfRequired(Outcome.OK));
        assertThatNoException().isThrownBy(() -> injector.failIfRequired(Outcome.SLOW));
    }

    @Test
    void slowOutcomeSleepsForTheSlowDelay() {
        injector(chaos(true, false), new FixedRandom(0.5, true, 0)).delay(Outcome.SLOW);

        assertThat(sleeps).containsExactly(SLOW_DELAY);
    }

    @Test
    void okOutcomeSleepsForRandomLatencyWithinRange() {
        injector(chaos(true, false), new FixedRandom(0.5, true, 350)).delay(Outcome.OK);

        assertThat(sleeps).containsExactly(Duration.ofMillis(350));
    }

    @Test
    void noLatencyWhenChaosIsDisabled() {
        injector(chaos(false, false), new FixedRandom(0.5, true, 350)).delay(Outcome.OK);

        assertThat(sleeps).isEmpty();
    }

    private FailureInjector injector(ChaosProperties properties, RandomGenerator random) {
        return new FailureInjector(properties, random, sleeps::add);
    }

    private static ChaosProperties chaos(boolean enabled, boolean scenarioHeaderEnabled) {
        return new ChaosProperties(enabled, 0.20, 0.05, SLOW_DELAY,
                Duration.ofMillis(100), Duration.ofMillis(600), scenarioHeaderEnabled);
    }

    /** Returns fixed values so the "random" outcome is predictable. */
    private record FixedRandom(double roll, boolean coin, long latencyMillis) implements RandomGenerator {
        @Override
        public long nextLong() {
            return latencyMillis;
        }

        @Override
        public long nextLong(long origin, long bound) {
            return latencyMillis;
        }

        @Override
        public double nextDouble() {
            return roll;
        }

        @Override
        public boolean nextBoolean() {
            return coin;
        }
    }
}
