package com.example.commissionquote.quote.vendor;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.slf4j.MDC;
import org.springframework.web.client.RestClient;

import com.example.commissionquote.quote.domain.CommissionQuote;
import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.domain.RiskBand;
import com.example.commissionquote.quote.observability.CorrelationIdFilter;
import com.example.commissionquote.quote.vendor.exception.VendorAuthException;
import com.example.commissionquote.quote.vendor.exception.VendorBadResponseException;
import com.example.commissionquote.quote.vendor.exception.VendorRejectedException;
import com.example.commissionquote.quote.vendor.exception.VendorTimeoutException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

/**
 * The vendor client against a fake vendor (WireMock) over real HTTP, using the same
 * factory as production so timeouts, retries and the circuit breaker are the real ones.
 */
class HttpCommissionQuoteClientTest {

    private static final String PATH = "/v1/commission-quotes";
    private static final String API_KEY = "test-api-key";
    private static final LoanDetails LOAN = new LoanDetails(new BigDecimal("250000.00"), 360, RiskBand.MEDIUM);
    private static final String QUOTE_JSON = """
            {"quoteId": "q-123", "commissionRate": 0.0085, "totalCommission": 2125.00}""";
    // Generous enough for the first call on a cold JVM (class loading during the body read),
    // which a 300 ms timeout did not survive. The timeout test uses a delay well above it.
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(1);

    @RegisterExtension
    static WireMockExtension vendor = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private final HttpCommissionQuoteClient client = clientFor(vendor.baseUrl(), 3, lenientCircuitBreaker());

    @Test
    void returnsTheQuoteAndSendsTheContractRequest() {
        vendor.stubFor(post(PATH).willReturn(okJson(QUOTE_JSON)));

        CommissionQuote quote = client.requestQuote(LOAN);

        assertThat(quote.quoteId()).isEqualTo("q-123");
        assertThat(quote.commissionRate()).isEqualByComparingTo("0.0085");
        assertThat(quote.totalCommission()).isEqualByComparingTo("2125.00");
        vendor.verify(1, postRequestedFor(urlEqualTo(PATH))
                .withHeader("api-key", equalTo(API_KEY))
                .withHeader("Content-Type", equalTo("application/json"))
                .withHeader("Idempotency-Key", matching("[0-9a-f-]{36}"))
                .withRequestBody(equalToJson("""
                        {"loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}""")));
    }

    @Test
    void forwardsTheCorrelationId() {
        vendor.stubFor(post(PATH).willReturn(okJson(QUOTE_JSON)));
        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-42");
        try {
            client.requestQuote(LOAN);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }

        vendor.verify(postRequestedFor(urlEqualTo(PATH)).withHeader("X-Correlation-Id", equalTo("corr-42")));
    }

    @Test
    void ignoresUnknownFieldsInTheVendorResponse() {
        vendor.stubFor(post(PATH).willReturn(okJson("""
                {"quoteId": "q-1", "commissionRate": 0.005, "totalCommission": 5.00, "newVendorField": "x"}""")));

        assertThat(client.requestQuote(LOAN).quoteId()).isEqualTo("q-1");
    }

    @Test
    void retriesA503AndSucceedsWithTheSameIdempotencyKey() {
        vendor.stubFor(post(PATH).inScenario("flaky").whenScenarioStateIs(STARTED)
                .willReturn(aResponse().withStatus(503)).willSetStateTo("recovered"));
        vendor.stubFor(post(PATH).inScenario("flaky").whenScenarioStateIs("recovered")
                .willReturn(okJson(QUOTE_JSON)));

        CommissionQuote quote = client.requestQuote(LOAN);

        assertThat(quote.quoteId()).isEqualTo("q-123");
        List<String> keys = vendor.findAll(postRequestedFor(urlEqualTo(PATH))).stream()
                .map(request -> request.getHeader("Idempotency-Key")).toList();
        assertThat(keys).hasSize(2);
        assertThat(keys.get(1)).as("a retry must reuse the key, or it could create a duplicate quote")
                .isEqualTo(keys.get(0));
    }

    @Test
    void eachNewQuoteGetsANewIdempotencyKey() {
        vendor.stubFor(post(PATH).willReturn(okJson(QUOTE_JSON)));

        client.requestQuote(LOAN);
        client.requestQuote(LOAN);

        List<LoggedRequest> requests = vendor.findAll(postRequestedFor(urlEqualTo(PATH)));
        assertThat(requests.get(0).getHeader("Idempotency-Key"))
                .isNotEqualTo(requests.get(1).getHeader("Idempotency-Key"));
    }

    @Test
    void givesUpAfterThreeAttemptsWhenTheVendorKeepsFailing() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);
        vendor.verify(3, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void treats429AsRetryable() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(429).withHeader("Retry-After", "0")));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);
        vendor.verify(3, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void timesOutWhenTheVendorIsTooSlow() {
        vendor.stubFor(post(PATH).willReturn(okJson(QUOTE_JSON).withFixedDelay(2_000)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorTimeoutException.class);
        vendor.verify(3, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void doesNotRetryWhenOurApiKeyIsRejected() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(401)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorAuthException.class);
        vendor.verify(1, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void doesNotRetryWhenTheVendorRejectsTheRequest() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(400)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorRejectedException.class);
        vendor.verify(1, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void rejectsAMalformedBodyWithoutRetrying() {
        vendor.stubFor(post(PATH).willReturn(okJson("{not json")));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorBadResponseException.class);
        vendor.verify(1, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void treatsABodyCutOffMidResponseAsRetryableNotAsAContractBreak() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withFault(Fault.MALFORMED_RESPONSE_CHUNK)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);
        vendor.verify(3, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void rejectsABodyThatBreaksTheContract() {
        vendor.stubFor(post(PATH).willReturn(okJson("""
                {"commissionRate": 0.005, "totalCommission": 5.00}""")));

        assertThatThrownBy(() -> client.requestQuote(LOAN))
                .isInstanceOf(VendorBadResponseException.class)
                .hasMessageContaining("quoteId");
    }

    @Test
    void rejectsANegativeCommission() {
        vendor.stubFor(post(PATH).willReturn(okJson("""
                {"quoteId": "q-1", "commissionRate": 0.005, "totalCommission": -5.00}""")));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).isInstanceOf(VendorBadResponseException.class);
    }

    @Test
    void reportsUnavailableWhenTheVendorCannotBeReached() throws IOException {
        HttpCommissionQuoteClient unreachable =
                clientFor("http://localhost:" + freePort(), 1, lenientCircuitBreaker());

        assertThatThrownBy(() -> unreachable.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);
    }

    @Test
    void opensTheCircuitAndFailsFastWhenTheVendorIsDown() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(503)));
        HttpCommissionQuoteClient guarded = clientFor(vendor.baseUrl(), 1,
                new VendorProperties.CircuitBreaker(50, 2, 2, Duration.ofMinutes(1), 1));

        assertThatThrownBy(() -> guarded.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);
        assertThatThrownBy(() -> guarded.requestQuote(LOAN)).isInstanceOf(VendorUnavailableException.class);

        assertThatThrownBy(() -> guarded.requestQuote(LOAN))
                .isInstanceOf(VendorUnavailableException.class)
                .hasCauseInstanceOf(CallNotPermittedException.class);
        vendor.verify(2, postRequestedFor(urlEqualTo(PATH)));
    }

    @Test
    void neverPutsTheApiKeyInAnErrorMessage() {
        vendor.stubFor(post(PATH).willReturn(aResponse().withStatus(401)));

        assertThatThrownBy(() -> client.requestQuote(LOAN)).message().doesNotContain(API_KEY);
    }

    private static HttpCommissionQuoteClient clientFor(String baseUrl, int maxAttempts,
            VendorProperties.CircuitBreaker circuitBreaker) {
        VendorProperties properties = new VendorProperties(
                java.net.URI.create(baseUrl), API_KEY, Duration.ofMillis(500), READ_TIMEOUT,
                new VendorProperties.Retry(maxAttempts, Duration.ofMillis(1), 2.0, Duration.ofMillis(5)),
                circuitBreaker);
        return VendorClientFactory.create(properties, RestClient.builder());
    }

    /** Large enough that it never opens unless a test means it to. */
    private static VendorProperties.CircuitBreaker lenientCircuitBreaker() {
        return new VendorProperties.CircuitBreaker(100, 100, 100, Duration.ofSeconds(1), 1);
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
