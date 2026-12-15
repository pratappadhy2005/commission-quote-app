package com.example.commissionquote.vendor.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeyVerifierTest {

    private final ApiKeyVerifier verifier = new ApiKeyVerifier(List.of("current-key", "next-key"));

    @ParameterizedTest
    @ValueSource(strings = {"current-key", "next-key"})
    void acceptsEveryConfiguredKey(String key) {
        assertThat(verifier.isValid(key)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"wrong-key", "current", "current-key ", "CURRENT-KEY", "current-keyX"})
    void rejectsMissingOrWrongKeys(String key) {
        assertThat(verifier.isValid(key)).isFalse();
    }

    @Test
    void refusesToBeCreatedWithoutKeys() {
        assertThatThrownBy(() -> new ApiKeyVerifier(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
