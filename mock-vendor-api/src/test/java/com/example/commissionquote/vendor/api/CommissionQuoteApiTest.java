package com.example.commissionquote.vendor.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/**
 * Exercises the HTTP contract end to end inside the app: security filter chain, JSON
 * binding, validation, idempotency and the failure simulator. Random chaos is switched
 * off so results are deterministic; failures are forced with X-Mock-Scenario instead.
 */
@SpringBootTest(properties = {
        "vendor.security.accepted-api-keys=test-key-current,test-key-next",
        "vendor.chaos.enabled=false",
        "vendor.chaos.scenario-header-enabled=true",
        "vendor.chaos.slow-delay=0ms",
})
@AutoConfigureMockMvc
class CommissionQuoteApiTest {

    private static final String URL = "/v1/commission-quotes";
    private static final String VALID_KEY = "test-key-current";
    private static final String VALID_BODY = """
            {"loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}""";

    @Autowired
    private MockMvcTester mvc;

    @Nested
    class Authentication {

        @Test
        void rejectsRequestWithoutApiKey() {
            MvcTestResult result = mvc.post().uri(URL)
                    .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY).exchange();

            assertThat(result).hasStatus(401).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Missing or invalid API key");
        }

        @Test
        void rejectsRequestWithWrongApiKey() {
            MvcTestResult result = quote("not-a-real-key", VALID_BODY);

            assertThat(result).hasStatus(401);
            assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Missing or invalid API key");
        }

        @Test
        void acceptsValidApiKeyAndReturnsTheContractShape() {
            MvcTestResult result = quote(VALID_KEY, VALID_BODY);

            assertThat(result).hasStatusOk();
            assertThat(result).bodyJson().extractingPath("$.quoteId").asString().isNotBlank();
            assertThat(result).bodyJson().extractingPath("$.commissionRate").isEqualTo(0.0085);
            assertThat(result).bodyJson().extractingPath("$.totalCommission").isEqualTo(2125.00);
        }

        @Test
        void acceptsTheSecondKeySoKeysCanBeRotated() {
            assertThat(quote("test-key-next", VALID_BODY)).hasStatusOk();
        }

        @Test
        void healthEndpointIsPublic() {
            assertThat(mvc.get().uri("/actuator/health").exchange()).hasStatusOk();
        }
    }

    @Nested
    class Validation {

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "{\"loanAmount\": -1, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 0, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 999.99, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 10000000.01, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 1000.001, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 0, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 481, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 12.5, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": \"360\", \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": \"5000\", \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": \"low\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": \"EXTREME\"}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 360}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\", \"extra\": 1}",
                "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": null}",
                "{\"loanAmount\": 5000,",
                "",
        })
        void rejectsInvalidRequestsWith400(String body) {
            MvcTestResult result = quote(VALID_KEY, body);

            assertThat(result).hasStatus(400).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void reportsWhichFieldFailed() {
            MvcTestResult result = quote(VALID_KEY,
                    "{\"loanAmount\": -5, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}");

            assertThat(result).hasStatus(400);
            assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("loanAmount");
        }

        @Test
        void rejectsNonJsonContentType() {
            MvcTestResult result = mvc.post().uri(URL).header("api-key", VALID_KEY)
                    .contentType(MediaType.TEXT_PLAIN).content(VALID_BODY).exchange();

            assertThat(result).hasStatus(415);
        }
    }

    @Nested
    class Idempotency {

        @Test
        void sameKeyAndBodyReturnsTheSameQuote() {
            String first = quoteId(quoteWithKey("retry-1", VALID_BODY));
            String second = quoteId(quoteWithKey("retry-1", VALID_BODY));

            assertThat(second).isEqualTo(first);
        }

        @Test
        void differentKeysCreateDifferentQuotes() {
            String first = quoteId(quoteWithKey("key-a", VALID_BODY));
            String second = quoteId(quoteWithKey("key-b", VALID_BODY));

            assertThat(second).isNotEqualTo(first);
        }

        @Test
        void equivalentAmountsCountAsTheSameRequest() {
            String first = quoteId(quoteWithKey("scale-1",
                    "{\"loanAmount\": 5000, \"loanTermInMonths\": 12, \"riskBand\": \"LOW\"}"));
            String second = quoteId(quoteWithKey("scale-1",
                    "{\"loanAmount\": 5000.00, \"loanTermInMonths\": 12, \"riskBand\": \"LOW\"}"));

            assertThat(second).isEqualTo(first);
        }

        @Test
        void sameKeyWithDifferentBodyIsRejected() {
            quoteWithKey("reused-1", VALID_BODY);

            MvcTestResult result = quoteWithKey("reused-1",
                    "{\"loanAmount\": 1000, \"loanTermInMonths\": 12, \"riskBand\": \"HIGH\"}");

            assertThat(result).hasStatus(422);
        }

        @Test
        void malformedKeyIsRejected() {
            assertThat(quoteWithKey("not valid!", VALID_BODY)).hasStatus(400);
        }
    }

    @Nested
    class SimulatedFailures {

        @Test
        void errorScenarioReturns500() {
            MvcTestResult result = quoteWithScenario("ERROR", null);

            assertThat(result).hasStatus(500).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void unavailableScenarioReturns503WithRetryAfter() {
            MvcTestResult result = quoteWithScenario("UNAVAILABLE", null);

            assertThat(result).hasStatus(503).hasHeader(HttpHeaders.RETRY_AFTER, "1");
        }

        @Test
        void slowScenarioStillReturnsAQuote() {
            assertThat(quoteWithScenario("SLOW", null)).hasStatusOk();
        }

        @Test
        void aFailedAttemptIsNotStoredSoTheRetrySucceeds() {
            assertThat(quoteWithScenario("UNAVAILABLE", "fail-then-ok")).hasStatus(503);

            assertThat(quoteWithKey("fail-then-ok", VALID_BODY)).hasStatusOk();
        }

        @Test
        void aRetryAfterASlowResponseGetsTheOriginalQuote() {
            String slow = quoteId(quoteWithScenario("SLOW", "slow-then-retry"));
            String retry = quoteId(quoteWithKey("slow-then-retry", VALID_BODY));

            assertThat(retry).isEqualTo(slow);
        }
    }

    @Nested
    class CorrelationId {

        @Test
        void echoesAValidCorrelationId() {
            MvcTestResult result = mvc.post().uri(URL).header("api-key", VALID_KEY)
                    .header("X-Correlation-Id", "abc-123")
                    .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY).exchange();

            assertThat(result).hasHeader("X-Correlation-Id", "abc-123");
        }

        @Test
        void replacesAnUnsafeCorrelationId() {
            MvcTestResult result = mvc.post().uri(URL).header("api-key", VALID_KEY)
                    .header("X-Correlation-Id", "bad id; injected")
                    .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY).exchange();

            assertThat(result.getResponse().getHeader("X-Correlation-Id"))
                    .isNotEqualTo("bad id; injected")
                    .matches("[0-9a-f-]{36}");
        }

        @Test
        void isAddedEvenWhenTheRequestIsRejected() {
            MvcTestResult result = quote("wrong-key", VALID_BODY);

            assertThat(result).hasStatus(401).containsHeader("X-Correlation-Id");
        }
    }

    private MvcTestResult quote(String apiKey, String body) {
        return mvc.post().uri(URL).header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult quoteWithKey(String idempotencyKey, String body) {
        return mvc.post().uri(URL).header("api-key", VALID_KEY).header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult quoteWithScenario(String scenario, String idempotencyKey) {
        var request = mvc.post().uri(URL).header("api-key", VALID_KEY).header("X-Mock-Scenario", scenario)
                .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY);
        if (idempotencyKey != null) {
            request = request.header("Idempotency-Key", idempotencyKey);
        }
        return request.exchange();
    }

    private static String quoteId(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        try {
            return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.quoteId");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
