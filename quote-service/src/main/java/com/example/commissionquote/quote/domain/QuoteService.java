package com.example.commissionquote.quote.domain;

import org.springframework.stereotype.Service;

/**
 * The quote use case. Deliberately thin today; this is where business rules that sit on
 * top of the vendor's answer (saving quotes, limits, audit) would go.
 */
@Service
public class QuoteService {

    private final CommissionQuoteClient commissionQuoteClient;

    public QuoteService(CommissionQuoteClient commissionQuoteClient) {
        this.commissionQuoteClient = commissionQuoteClient;
    }

    public CommissionQuote generateQuote(LoanDetails loan) {
        return commissionQuoteClient.requestQuote(loan);
    }
}
