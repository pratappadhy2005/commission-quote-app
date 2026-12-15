package com.example.commissionquote.quote.api;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.example.commissionquote.quote.observability.CorrelationIdFilter;
import com.example.commissionquote.quote.vendor.exception.VendorAuthException;
import com.example.commissionquote.quote.vendor.exception.VendorBadResponseException;
import com.example.commissionquote.quote.vendor.exception.VendorException;
import com.example.commissionquote.quote.vendor.exception.VendorRejectedException;
import com.example.commissionquote.quote.vendor.exception.VendorTimeoutException;
import com.example.commissionquote.quote.vendor.exception.VendorUnavailableException;

/**
 * Turns every failure into RFC 9457 Problem Details with three extra fields the frontend
 * relies on: {@code code} (stable error code), {@code retryable} (show "Try again"?) and
 * {@code correlationId} (shown to the user as a support reference).
 *
 * <p>Messages are written for end users. Vendor details, stack traces and raw input are
 * logged where useful but never returned.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(ErrorCode.VALIDATION_FAILED, "Invalid loan details",
                "One or more fields are invalid.");
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of("field", error.getField(), "message", String.valueOf(error.getDefaultMessage())))
                .toList();
        problem.setProperty("errors", errors);
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Jackson's message can quote the client's input, so it is not passed on.
        ProblemDetail problem = problem(ErrorCode.MALFORMED_REQUEST, "Malformed request",
                "The request body is missing, is not valid JSON, or has fields of the wrong type.");
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    /** Adds code/retryable/correlationId to the problems Spring MVC creates itself (404, 405, 415...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, status, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            enrich(problem, ErrorCode.forStatus(status.value()));
        }
        return response;
    }

    @ExceptionHandler(VendorException.class)
    ResponseEntity<ProblemDetail> handleVendorFailure(VendorException ex) {
        ProblemDetail problem = switch (ex) {
            case VendorUnavailableException e -> {
                log.warn("Vendor unavailable: {}", e.getMessage());
                yield problem(ErrorCode.VENDOR_UNAVAILABLE, "Quote service temporarily unavailable",
                        "We couldn't reach the commission quote provider. Please try again shortly.");
            }
            case VendorTimeoutException e -> {
                log.warn("Vendor timed out: {}", e.getMessage());
                yield problem(ErrorCode.VENDOR_TIMEOUT, "Quote request timed out",
                        "The commission quote provider took too long to respond. Please try again.");
            }
            case VendorAuthException e -> {
                log.error("Vendor rejected our credentials - check VENDOR_API_KEY: {}", e.getMessage());
                yield problem(ErrorCode.VENDOR_AUTH_FAILED, "Quote service misconfigured",
                        "We couldn't generate a quote because of a configuration problem. Please contact support.");
            }
            case VendorRejectedException e -> {
                log.error("Vendor rejected a request we considered valid - possible contract drift: {}", e.getMessage());
                yield problem(ErrorCode.VENDOR_REJECTED, "Quote could not be generated",
                        "The commission quote provider couldn't process this request. Please contact support.");
            }
            case VendorBadResponseException e -> {
                log.error("Vendor response did not match the contract: {}", e.getMessage());
                yield problem(ErrorCode.VENDOR_BAD_RESPONSE, "Quote could not be generated",
                        "We received an unexpected response from the commission quote provider. Please try again later.");
            }
        };
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        ProblemDetail problem = problem(ErrorCode.INTERNAL_ERROR, "Something went wrong",
                "An unexpected error occurred. Please try again later.");
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    private static ProblemDetail problem(ErrorCode code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setTitle(title);
        enrich(problem, code);
        return problem;
    }

    private static void enrich(ProblemDetail problem, ErrorCode code) {
        problem.setProperty("code", code.name());
        problem.setProperty("retryable", code.retryable());
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            problem.setProperty("correlationId", correlationId);
        }
    }
}
