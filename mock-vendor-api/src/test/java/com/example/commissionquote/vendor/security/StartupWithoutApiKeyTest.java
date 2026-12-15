package com.example.commissionquote.vendor.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

import com.example.commissionquote.vendor.MockVendorApplication;

/**
 * A vendor with no API key configured must not start. Otherwise a missing environment
 * variable could leave the API either unusable or, worse, guarded by a guessable value.
 */
class StartupWithoutApiKeyTest {

    @Test
    void refusesToStartWhenNoApiKeyIsConfigured() {
        SpringApplicationBuilder app = new SpringApplicationBuilder(MockVendorApplication.class)
                .properties("server.port=0", "vendor.security.accepted-api-keys=");

        assertThatThrownBy(() -> app.run().close())
                .hasStackTraceContaining("acceptedApiKeys");
    }
}
