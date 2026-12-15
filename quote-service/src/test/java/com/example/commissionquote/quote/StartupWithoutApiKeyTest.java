package com.example.commissionquote.quote;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Without a vendor API key every quote would fail, so the service must not start at all. */
class StartupWithoutApiKeyTest {

    @Test
    void refusesToStartWhenTheVendorApiKeyIsMissing() {
        SpringApplicationBuilder app = new SpringApplicationBuilder(QuoteServiceApplication.class)
                .properties("server.port=0", "vendor.api-key=");

        assertThatThrownBy(() -> app.run().close()).hasStackTraceContaining("apiKey");
    }
}
