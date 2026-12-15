package com.example.commissionquote.vendor.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class IdempotencyStoreTest {

    private static final Duration TTL = Duration.ofMinutes(10);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final IdempotencyStore<String, String> store = new IdempotencyStore<>(TTL, clock);

    @Test
    void returnsNothingForAnUnknownKey() {
        assertThat(store.find("key-1", "request-a")).isEmpty();
    }

    @Test
    void returnsTheStoredResponseForTheSameKeyAndRequest() {
        store.saveIfAbsent("key-1", "request-a", "quote-1");

        assertThat(store.find("key-1", "request-a")).contains("quote-1");
    }

    @Test
    void rejectsAKeyReusedWithADifferentRequest() {
        store.saveIfAbsent("key-1", "request-a", "quote-1");

        assertThatThrownBy(() -> store.find("key-1", "request-b"))
                .isInstanceOf(IdempotencyKeyConflictException.class);
    }

    @Test
    void keepsTheFirstResponseWhenTwoRequestsRace() {
        String first = store.saveIfAbsent("key-1", "request-a", "quote-1");
        String second = store.saveIfAbsent("key-1", "request-a", "quote-2");

        assertThat(first).isEqualTo("quote-1");
        assertThat(second).as("the later writer gets the original quote").isEqualTo("quote-1");
    }

    @Test
    void forgetsEntriesAfterTheTtl() {
        store.saveIfAbsent("key-1", "request-a", "quote-1");

        clock.advance(TTL);

        assertThat(store.find("key-1", "request-a")).isEmpty();
        assertThat(store.saveIfAbsent("key-1", "request-b", "quote-2"))
                .as("an expired key can be reused for a new request")
                .isEqualTo("quote-2");
    }

    @Test
    void evictsExpiredEntriesSoMemoryDoesNotGrowForever() {
        store.saveIfAbsent("key-1", "request-a", "quote-1");
        store.saveIfAbsent("key-2", "request-a", "quote-2");
        clock.advance(TTL);

        store.saveIfAbsent("key-3", "request-a", "quote-3");

        assertThat(store.size()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "9f1c2a9e-6b1d-4c3e-9a4f-2d8e7b6c5a10", "key_with_underscores"})
    void acceptsWellFormedKeys(String key) {
        assertThatNoException().isThrownBy(() -> IdempotencyStore.validateKey(key));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"has space", "semi;colon", "new\nline",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}) // 65 chars
    void rejectsMalformedKeys(String key) {
        assertThatThrownBy(() -> IdempotencyStore.validateKey(key))
                .isInstanceOf(InvalidIdempotencyKeyException.class);
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
