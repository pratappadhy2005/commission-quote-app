package com.example.commissionquote.vendor.chaos;

import java.time.Duration;

/** Abstraction over {@link Thread#sleep} so tests never have to wait for real. */
@FunctionalInterface
public interface Sleeper {

    void sleep(Duration duration);

    static Sleeper threadSleeper() {
        return duration -> {
            if (duration.isZero() || duration.isNegative()) {
                return;
            }
            try {
                Thread.sleep(duration);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
    }
}
