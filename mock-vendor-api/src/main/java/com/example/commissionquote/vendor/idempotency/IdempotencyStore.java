package com.example.commissionquote.vendor.idempotency;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Pattern;

/**
 * Remembers the response for each Idempotency-Key for a limited time, so a client that
 * retries after losing a response gets the original quote back instead of a new one.
 *
 * <p>In-memory and single-instance, which is enough for a mock. A real multi-instance
 * service would keep this in a shared store such as Redis or a database table.
 *
 * @param <K> fingerprint of the request, used to detect a key reused with a different body
 * @param <V> the stored response
 */
public class IdempotencyStore<K, V> {

    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final ConcurrentMap<String, Entry<K, V>> entries = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;

    public IdempotencyStore(Duration ttl, Clock clock) {
        this.ttl = Objects.requireNonNull(ttl);
        this.clock = Objects.requireNonNull(clock);
    }

    public static void validateKey(String key) {
        if (key == null || !VALID_KEY.matcher(key).matches()) {
            throw new InvalidIdempotencyKeyException(
                    "Idempotency-Key must be 1-64 characters: letters, digits, '-' or '_'");
        }
    }

    /**
     * Returns the stored response for this key, if one exists and has not expired.
     *
     * @throws IdempotencyKeyConflictException if the key was used with a different request
     */
    public Optional<V> find(String key, K fingerprint) {
        Entry<K, V> entry = entries.get(key);
        if (entry == null || entry.isExpired(clock.instant())) {
            return Optional.empty();
        }
        if (!entry.fingerprint().equals(fingerprint)) {
            throw new IdempotencyKeyConflictException();
        }
        return Optional.of(entry.value());
    }

    /**
     * Stores the response unless a concurrent request with the same key stored one first.
     *
     * @return the response that is now stored for this key - always return this to the client
     */
    public V saveIfAbsent(String key, K fingerprint, V value) {
        Instant now = clock.instant();
        evictExpired(now);
        Entry<K, V> stored = entries.merge(key, new Entry<>(fingerprint, value, now.plus(ttl)),
                (existing, candidate) -> existing.isExpired(now) ? candidate : existing);
        if (!stored.fingerprint().equals(fingerprint)) {
            throw new IdempotencyKeyConflictException();
        }
        return stored.value();
    }

    int size() {
        return entries.size();
    }

    private void evictExpired(Instant now) {
        entries.values().removeIf(entry -> entry.isExpired(now));
    }

    private record Entry<K, V>(K fingerprint, V value, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }
}
