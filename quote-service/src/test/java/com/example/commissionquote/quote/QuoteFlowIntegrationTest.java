package com.example.commissionquote.quote;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;

/** The whole service wired by Spring, with WireMock standing in for the vendor. */
@SpringBootTest(properties = {
        "vendor.api-key=integration-test-key",
        "vendor.retry.initial-backoff=1ms",
        "vendor.retry.max-backoff=5ms",
})
@AutoConfigureMockMvc
class QuoteFlowIntegrationTest {

    private static final String BODY = """
            {"loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}""";

    @RegisterExtension
    static WireMockExtension vendor = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @DynamicPropertySource
    static void vendorUrl(DynamicPropertyRegistry registry) {
        registry.add("vendor.base-url", vendor::baseUrl);
    }

    @Autowired
    private MockMvcTester mvc;

    @Test
    void generatesAQuoteEndToEnd() {
        vendor.stubFor(post("/v1/commission-quotes").willReturn(okJson("""
                {"quoteId": "q-e2e", "commissionRate": 0.0085, "totalCommission": 2125.00}""")));

        MvcTestResult result = mvc.post().uri("/v1/quotes").header("X-Correlation-Id", "from-gateway")
                .contentType(MediaType.APPLICATION_JSON).content(BODY).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.quoteId").isEqualTo("q-e2e");
        vendor.verify(postRequestedFor(urlEqualTo("/v1/commission-quotes"))
                .withHeader("api-key", equalTo("integration-test-key"))
                .withHeader("X-Correlation-Id", equalTo("from-gateway")));
    }

    @Test
    void reportsARetryableErrorWhenTheVendorStaysDown() {
        vendor.stubFor(post("/v1/commission-quotes").willReturn(aResponse().withStatus(503)));

        MvcTestResult result = mvc.post().uri("/v1/quotes")
                .contentType(MediaType.APPLICATION_JSON).content(BODY).exchange();

        assertThat(result).hasStatus(503);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VENDOR_UNAVAILABLE");
        assertThat(result).bodyJson().extractingPath("$.retryable").isEqualTo(true);
        vendor.verify(3, postRequestedFor(urlEqualTo("/v1/commission-quotes")));
    }

    @Test
    void neverExposesTheApiKeyWhenTheVendorRejectsIt() {
        vendor.stubFor(post("/v1/commission-quotes").willReturn(aResponse().withStatus(401)));

        MvcTestResult result = mvc.post().uri("/v1/quotes")
                .contentType(MediaType.APPLICATION_JSON).content(BODY).exchange();

        assertThat(result).hasStatus(502);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VENDOR_AUTH_FAILED");
        assertThat(result).bodyText().doesNotContain("integration-test-key");
    }
}
