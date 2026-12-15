package com.example.commissionquote.vendor.quote;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.commissionquote.vendor.api.CommissionQuoteRequest;
import com.example.commissionquote.vendor.api.CommissionQuoteResponse;
import com.example.commissionquote.vendor.chaos.FailureInjector;
import com.example.commissionquote.vendor.chaos.Outcome;
import com.example.commissionquote.vendor.idempotency.IdempotencyStore;
import com.example.commissionquote.vendor.pricing.Commission;
import com.example.commissionquote.vendor.pricing.CommissionCalculator;

/**
 * Creates a quote. The order of steps is deliberate:
 * <ol>
 *   <li>Replay: a known Idempotency-Key returns the stored quote with no new failure roll.</li>
 *   <li>Fail: simulated 500/503 happen before anything is stored, so a retry starts clean.</li>
 *   <li>Create and store the quote.</li>
 *   <li>Delay: a SLOW outcome has already stored the quote, so it models "the vendor did the
 *       work but the response was lost to a timeout" - the case idempotency exists for.</li>
 * </ol>
 */
@Service
public class CommissionQuoteService {

    private static final Logger log = LoggerFactory.getLogger(CommissionQuoteService.class);

    private final CommissionCalculator calculator;
    private final FailureInjector failureInjector;
    private final IdempotencyStore<QuoteFingerprint, CommissionQuoteResponse> idempotencyStore;

    public CommissionQuoteService(
            CommissionCalculator calculator,
            FailureInjector failureInjector,
            IdempotencyStore<QuoteFingerprint, CommissionQuoteResponse> idempotencyStore) {
        this.calculator = calculator;
        this.failureInjector = failureInjector;
        this.idempotencyStore = idempotencyStore;
    }

    public CommissionQuoteResponse createQuote(
            CommissionQuoteRequest request, String idempotencyKey, String mockScenario) {
        QuoteFingerprint fingerprint = QuoteFingerprint.of(request);

        if (idempotencyKey != null) {
            IdempotencyStore.validateKey(idempotencyKey);
            Optional<CommissionQuoteResponse> previous = idempotencyStore.find(idempotencyKey, fingerprint);
            if (previous.isPresent()) {
                log.info("Replaying stored quote for idempotency key");
                return previous.get();
            }
        }

        Outcome outcome = failureInjector.decide(mockScenario);
        failureInjector.failIfRequired(outcome);

        CommissionQuoteResponse response = newQuote(request);
        if (idempotencyKey != null) {
            response = idempotencyStore.saveIfAbsent(idempotencyKey, fingerprint, response);
        }

        failureInjector.delay(outcome);
        log.info("Quote created: quoteId={}, riskBand={}", response.quoteId(), request.riskBand());
        return response;
    }

    private CommissionQuoteResponse newQuote(CommissionQuoteRequest request) {
        Commission commission = calculator.calculate(
                request.loanAmount(), request.loanTermInMonths(), request.riskBand());
        return new CommissionQuoteResponse(UUID.randomUUID(), commission.rate(), commission.total());
    }
}
