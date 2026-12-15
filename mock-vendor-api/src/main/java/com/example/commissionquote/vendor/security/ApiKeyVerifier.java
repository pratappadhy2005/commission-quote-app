package com.example.commissionquote.vendor.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * Checks a presented API key against the accepted keys without leaking timing information.
 *
 * <ul>
 *   <li>Keys are compared as SHA-256 digests, so every comparison is over the same length
 *       and the length of the real key is not revealed.</li>
 *   <li>{@link MessageDigest#isEqual} compares in constant time.</li>
 *   <li>Every accepted key is checked, with no early exit, so the response time does not
 *       reveal which key (if any) almost matched.</li>
 * </ul>
 */
public class ApiKeyVerifier {

    private final List<byte[]> acceptedKeyDigests;

    public ApiKeyVerifier(List<String> acceptedApiKeys) {
        if (acceptedApiKeys == null || acceptedApiKeys.isEmpty()) {
            throw new IllegalArgumentException("At least one accepted API key is required");
        }
        this.acceptedKeyDigests = acceptedApiKeys.stream().map(ApiKeyVerifier::sha256).toList();
    }

    public boolean isValid(String presentedKey) {
        if (presentedKey == null || presentedKey.isEmpty()) {
            return false;
        }
        byte[] presentedDigest = sha256(presentedKey);
        boolean matched = false;
        for (byte[] acceptedDigest : acceptedKeyDigests) {
            matched |= MessageDigest.isEqual(presentedDigest, acceptedDigest);
        }
        return matched;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every JVM", e);
        }
    }
}
