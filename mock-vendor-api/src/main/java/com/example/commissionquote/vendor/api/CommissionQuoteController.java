package com.example.commissionquote.vendor.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.commissionquote.vendor.quote.CommissionQuoteService;

import jakarta.validation.Valid;

/** HTTP adapter only: all behaviour lives in {@link CommissionQuoteService}. */
@RestController
@RequestMapping("/v1/commission-quotes")
class CommissionQuoteController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    static final String MOCK_SCENARIO_HEADER = "X-Mock-Scenario";

    private final CommissionQuoteService quoteService;

    CommissionQuoteController(CommissionQuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping
    CommissionQuoteResponse createQuote(
            @Valid @RequestBody CommissionQuoteRequest request,
            @RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,
            @RequestHeader(name = MOCK_SCENARIO_HEADER, required = false) String mockScenario) {
        return quoteService.createQuote(request, idempotencyKey, mockScenario);
    }
}
