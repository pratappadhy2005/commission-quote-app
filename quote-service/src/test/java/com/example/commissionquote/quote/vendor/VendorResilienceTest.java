package com.example.commissionquote.quote.vendor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.example.commissionquote.quote.vendor.exception.VendorAuthException;
import com.example.commissionquote.quote.vendor.exception.VendorTimeoutException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;

import io.github.resilience4j.core.IntervalBiFunction;
import io.github.resilience4j.core.functions.Either;
import io.github.resilience4j.retry.Retry;

class VendorResilienceTest {

    private static final VendorProperties.Retry RETRY = new VendorProperties.Retry(
            3, Duration.ofMillis(200), 2.0, Duration.ofSeconds(1));

    @ParameterizedTest(name = "retry {0} with jitter roll {1} waits {2} ms")
    @CsvSource({
            "1, 0.5, 200",   // no jitter (midpoint): 200
            "2, 0.5, 400",   // doubles: 400
            "3, 0.5, 800",
            "4, 0.5, 1000",  // 1600 capped at maxBackoff
            "1, 0.0, 100",   // lowest jitter: 50% of 200
            "1, 1.0, 300",   // highest jitter: 150% of 200
    })
    void backsOffExponentiallyWithJitter(int attempt, double roll, long expectedMillis) {
        IntervalBiFunction<Object> backoff = VendorResilience.backoff(RETRY, () -> roll);

        assertThat(backoff.apply(attempt, Either.left(new VendorTimeoutException("slow", null))))
                .isEqualTo(expectedMillis);
    }

    @Test
    void honoursRetryAfterFromTheVendor() {
        IntervalBiFunction<Object> backoff = VendorResilience.backoff(RETRY, () -> 0.5);

        long wait = backoff.apply(1, Either.left(new VendorUnavailableException("503", Duration.ofMillis(700))));

        assertThat(wait).isEqualTo(700);
    }

    @Test
    void capsRetryAfterSoTheTimeoutBudgetHolds() {
        IntervalBiFunction<Object> backoff = VendorResilience.backoff(RETRY, () -> 0.5);

        long wait = backoff.apply(1, Either.left(new VendorUnavailableException("503", Duration.ofSeconds(30))));

        assertThat(wait).isEqualTo(1000);
    }

    @Test
    void retriesOnlyRetryableFailures() {
        Retry retry = VendorResilience.retry(new VendorProperties.Retry(
                3, Duration.ofMillis(1), 1.0, Duration.ofMillis(1)));
        int[] calls = {0};

        try {
            Retry.decorateRunnable(retry, () -> {
                calls[0]++;
                throw new VendorAuthException("401");
            }).run();
        } catch (VendorAuthException expected) {
            // expected
        }

        assertThat(calls[0]).as("a 401 is never retried").isEqualTo(1);
    }
}
