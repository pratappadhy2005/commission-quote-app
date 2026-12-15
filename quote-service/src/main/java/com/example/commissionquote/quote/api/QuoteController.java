package com.example.commissionquote.quote.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.commissionquote.quote.domain.CommissionQuote;
import com.example.commissionquote.quote.domain.LoanDetails;
import com.example.commissionquote.quote.domain.QuoteService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/quotes")
class QuoteController {

    private final QuoteService quoteService;

    QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping
    QuoteResponse generateQuote(@Valid @RequestBody QuoteRequest request) {
        LoanDetails loan = request.toLoanDetails();
        CommissionQuote quote = quoteService.generateQuote(loan);
        return QuoteResponse.from(loan, quote);
    }
}
