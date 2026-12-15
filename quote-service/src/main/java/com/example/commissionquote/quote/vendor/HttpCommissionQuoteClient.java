package com.example.commissionquote.quote.vendor;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.example.commissionquote.quote.domain.CommissionQuote;
import com.example.commissionquote.quote.domain.CommissionQuoteClient;
import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.observability.CorrelationIdFilter;
import com.example.commissionquote.quote.vendor.dto.VendorQuoteRequest;
import com.example.commissionquote.quote.vendor.dto.VendorQuoteResponse;
import com.example.commissionquote.quote.vendor.exception.VendorAuthException;
import com.example.commissionquote.quote.vendor.exception.VendorBadResponseException;
import com.example.commissionquote.quote.vendor.exception.VendorRejectedException;
import com.example.commissionquote.quote.vendor.exception.VendorTimeoutException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;

/**
 * Calls the vendor's Commission Quote API over HTTP.
 *
 * <ul>
 *   <li>Sends the API key in the {@code api-key} header. The key never leaves this class
 *       and is never logged.</li>
 *   <li>Generates one Idempotency-Key per quote and reuses it on every retry, so a retry
 *       after a lost response can't create a second quote at the vendor.</li>
 *   <li>Passes our correlation id through, so one request can be followed across services.</li>
 *   <li>Turns every failure into a typed {@code VendorException}; no HTTP client exception
 *       escapes this package.</li>
 * </ul>
 *
 * Each attempt goes through the circuit breaker, and the retry wraps both:
 * {@code retry(circuitBreaker(httpCall))}. When the circuit is open, the call fails at once
 * and isn't retried.
 */
public class HttpCommissionQuoteClient implements CommissionQuoteClient {

    static final String QUOTE_PATH = "/v1/commission-quotes";
    static final String API_KEY_HEADER = "api-key";
    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private static final Logger log = LoggerFactory.getLogger(HttpCommissionQuoteClient.class);

    private final RestClient restClient;
    private final String apiKey;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public HttpCommissionQuoteClient(RestClient restClient, String apiKey, Retry retry, CircuitBreaker circuitBreaker) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.retry = retry;
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    public CommissionQuote requestQuote(LoanDetails loan) {
        VendorQuoteRequest body = VendorQuoteRequest.from(loan);
        String idempotencyKey = UUID.randomUUID().toString();

        Supplier<VendorQuoteResponse> attempt = () -> send(body, idempotencyKey);
        Supplier<VendorQuoteResponse> guarded =
                Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker, attempt));

        try {
            return toDomain(guarded.get());
        } catch (CallNotPermittedException e) {
            log.warn("Vendor circuit breaker is open; failing fast");
            throw new VendorUnavailableException("Vendor circuit breaker is open", e);
        }
    }

    private VendorQuoteResponse send(VendorQuoteRequest body, String idempotencyKey) {
        try {
            return restClient.post()
                    .uri(QUOTE_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header(API_KEY_HEADER, apiKey)
                    .header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
                    .headers(this::addCorrelationId)
                    .body(body)
                    .exchange((request, response) -> handleResponse(response.getStatusCode(), response));
        } catch (ResourceAccessException e) {
            throw translateIoFailure(e);
        }
    }

    private VendorQuoteResponse handleResponse(
            HttpStatusCode status, RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
        if (status.is2xxSuccessful()) {
            return readBody(response);
        }
        if (status.value() == HttpStatus.UNAUTHORIZED.value() || status.value() == HttpStatus.FORBIDDEN.value()) {
            throw new VendorAuthException("Vendor rejected our credentials: HTTP " + status.value());
        }
        if (status.value() == HttpStatus.TOO_MANY_REQUESTS.value() || status.is5xxServerError()) {
            throw new VendorUnavailableException("Vendor returned HTTP " + status.value(),
                    parseRetryAfter(response.getHeaders()));
        }
        if (status.is4xxClientError()) {
            throw new VendorRejectedException("Vendor rejected the request: HTTP " + status.value());
        }
        throw new VendorBadResponseException("Unexpected vendor status: HTTP " + status.value());
    }

    private static VendorQuoteResponse readBody(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
        VendorQuoteResponse body;
        try {
            body = response.bodyTo(VendorQuoteResponse.class);
        } catch (RuntimeException e) {
            throw translateBodyReadFailure(e);
        }
        if (body == null) {
            throw new VendorBadResponseException("Vendor response body was empty");
        }
        return body;
    }

    /** The vendor said 200, but we still don't trust the body until it matches the contract. */
    private static CommissionQuote toDomain(VendorQuoteResponse body) {
        if (body.quoteId() == null || body.quoteId().isBlank()) {
            throw new VendorBadResponseException("Vendor response is missing quoteId");
        }
        if (body.commissionRate() == null || body.commissionRate().signum() < 0) {
            throw new VendorBadResponseException("Vendor response has a missing or negative commissionRate");
        }
        if (body.totalCommission() == null || body.totalCommission().signum() < 0) {
            throw new VendorBadResponseException("Vendor response has a missing or negative totalCommission");
        }
        return new CommissionQuote(body.quoteId(), body.commissionRate(), body.totalCommission());
    }

    /**
     * Reading the body can fail for two very different reasons:
     * <ul>
     *   <li>The connection broke or the read timeout fired part-way through (the JDK client's
     *       read timeout also covers the body and closes the stream). That's a network problem:
     *       retryable.</li>
     *   <li>The bytes arrived but aren't the JSON the contract promises. That's the vendor's
     *       bug: retrying won't help.</li>
     * </ul>
     * An I/O exception anywhere in the cause chain means the first case.
     */
    private static RuntimeException translateBodyReadFailure(RuntimeException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException || cause instanceof java.net.SocketTimeoutException) {
                return new VendorTimeoutException("Vendor response timed out while being read", e);
            }
            if (cause instanceof IOException) {
                return new VendorUnavailableException("Vendor response was interrupted while being read", e);
            }
        }
        return new VendorBadResponseException("Vendor response body could not be parsed", e);
    }

    private static RuntimeException translateIoFailure(ResourceAccessException e) {
        Throwable cause = e.getCause();
        if (cause instanceof HttpTimeoutException || cause instanceof java.net.SocketTimeoutException) {
            return new VendorTimeoutException("Vendor did not respond in time", e);
        }
        if (cause instanceof IOException) {
            return new VendorUnavailableException("Vendor could not be reached", e);
        }
        return new VendorUnavailableException("Vendor call failed", e);
    }

    /** Retry-After in seconds. The HTTP-date form is rare for APIs and is ignored (we fall back to backoff). */
    private static Duration parseRetryAfter(HttpHeaders headers) {
        String value = headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (value == null) {
            return null;
        }
        try {
            long seconds = Long.parseLong(value.trim());
            return seconds >= 0 ? Duration.ofSeconds(seconds) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void addCorrelationId(HttpHeaders headers) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            headers.set(CorrelationIdFilter.HEADER, correlationId);
        }
    }
}
