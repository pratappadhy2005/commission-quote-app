package com.example.commissionquote.quote.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.commissionquote.quote.domain.CommissionQuote;
import com.example.commissionquote.quote.domain.CommissionQuoteClient;
import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.domain.QuoteService;
import com.example.commissionquote.quote.domain.RiskBand;
import com.example.commissionquote.quote.vendor.exception.VendorAuthException;
import com.example.commissionquote.quote.vendor.exception.VendorBadResponseException;
import com.example.commissionquote.quote.vendor.exception.VendorException;
import com.example.commissionquote.quote.vendor.exception.VendorRejectedException;
import com.example.commissionquote.quote.vendor.exception.VendorTimeoutException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;

/**
 * The HTTP contract of quote-service with the vendor port mocked: request validation and
 * the mapping from every failure to status, error code and "retryable".
 */
@WebMvcTest(QuoteController.class)
@Import(QuoteService.class)
class QuoteControllerTest {

    private static final String URL = "/v1/quotes";
    private static final String VALID_BODY = """
            {"loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}""";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private CommissionQuoteClient vendor;

    @Test
    void returnsTheQuoteTogetherWithTheLoanItWasFor() {
        when(vendor.requestQuote(any())).thenReturn(
                new CommissionQuote("q-123", new BigDecimal("0.0085"), new BigDecimal("2125.00")));

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                {"quoteId": "q-123", "commissionRate": 0.0085, "totalCommission": 2125.00,
                 "loanAmount": 250000.00, "loanTermInMonths": 360, "riskBand": "MEDIUM"}""");
        verify(vendor).requestQuote(new LoanDetails(new BigDecimal("250000.00"), 360, RiskBand.MEDIUM));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"loanAmount\": -1, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 999.99, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 10000000.01, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 1000.001, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 0, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 481, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 360}",
            "{\"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
    })
    void rejectsInvalidValuesWithFieldErrors(String body) {
        MvcTestResult result = post(body);

        assertThat(result).hasStatus(400).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(result).bodyJson().extractingPath("$.errors").asArray().isNotEmpty();
        verify(vendor, never()).requestQuote(any());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 12.5, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": \"5000\", \"loanTermInMonths\": 360, \"riskBand\": \"LOW\"}",
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": \"low\"}",
            "{\"loanAmount\": 5000, \"loanTermInMonths\": 360, \"riskBand\": \"LOW\", \"extra\": 1}",
            "{\"loanAmount\": 5000,",
            "",
    })
    void rejectsMalformedBodies(String body) {
        MvcTestResult result = post(body);

        assertThat(result).hasStatus(400);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("MALFORMED_REQUEST");
        verify(vendor, never()).requestQuote(any());
    }

    @Test
    void namesTheInvalidFieldWithAReadableMessage() {
        MvcTestResult result = post("{\"loanAmount\": 10, \"loanTermInMonths\": 12, \"riskBand\": \"LOW\"}");

        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("loanAmount");
        assertThat(result).bodyJson().extractingPath("$.errors[0].message")
                .isEqualTo("Loan amount must be at least 1,000");
    }

    static Stream<Arguments> vendorFailures() {
        return Stream.of(
                Arguments.of(new VendorUnavailableException("503", (Duration) null), 503, "VENDOR_UNAVAILABLE", true),
                Arguments.of(new VendorTimeoutException("slow", null), 504, "VENDOR_TIMEOUT", true),
                Arguments.of(new VendorAuthException("401"), 502, "VENDOR_AUTH_FAILED", false),
                Arguments.of(new VendorRejectedException("400"), 502, "VENDOR_REJECTED", false),
                Arguments.of(new VendorBadResponseException("bad"), 502, "VENDOR_BAD_RESPONSE", false));
    }

    @ParameterizedTest(name = "{2} -> {1}")
    @MethodSource("vendorFailures")
    void mapsEveryVendorFailureToAStableErrorCode(
            VendorException failure, int status, String code, boolean retryable) {
        when(vendor.requestQuote(any())).thenThrow(failure);

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(code);
        assertThat(result).bodyJson().extractingPath("$.retryable").isEqualTo(retryable);
        assertThat(result).bodyJson().extractingPath("$.correlationId").asString().isNotBlank();
    }

    @Test
    void doesNotLeakVendorDetailsToTheUser() {
        when(vendor.requestQuote(any())).thenThrow(new VendorAuthException("Vendor rejected our credentials: HTTP 401"));

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).bodyText().doesNotContain("HTTP 401", "credentials");
    }

    @Test
    void hidesUnexpectedErrorsBehindAGenericMessage() {
        when(vendor.requestQuote(any())).thenThrow(new IllegalStateException("db password is hunter2"));

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).hasStatus(500);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INTERNAL_ERROR");
        assertThat(result).bodyText().doesNotContain("hunter2");
    }

    @Test
    void echoesTheCorrelationIdInTheHeaderAndTheProblem() {
        when(vendor.requestQuote(any())).thenThrow(new VendorTimeoutException("slow", null));

        MvcTestResult result = mvc.post().uri(URL).header("X-Correlation-Id", "trace-1")
                .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY).exchange();

        assertThat(result).hasHeader("X-Correlation-Id", "trace-1");
        assertThat(result).bodyJson().extractingPath("$.correlationId").isEqualTo("trace-1");
    }

    @Test
    void givesSpringsOwnErrorsTheSameShape() {
        MvcTestResult result = mvc.post().uri(URL).contentType(MediaType.TEXT_PLAIN).content(VALID_BODY).exchange();

        assertThat(result).hasStatus(415);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNSUPPORTED_MEDIA_TYPE");
        assertThat(result).bodyJson().extractingPath("$.correlationId").asString().isNotBlank();
    }

    private MvcTestResult post(String body) {
        return mvc.post().uri(URL).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
