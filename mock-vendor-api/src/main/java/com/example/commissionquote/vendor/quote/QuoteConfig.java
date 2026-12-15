package com.example.commissionquote.vendor.quote;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.example.commissionquote.vendor.api.CommissionQuoteResponse;
import com.example.commissionquote.vendor.idempotency.IdempotencyStore;

@Configuration(proxyBeanMethods = false)
class QuoteConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    IdempotencyStore<QuoteFingerprint, CommissionQuoteResponse> idempotencyStore(
            @Value("${vendor.idempotency.ttl:10m}") Duration ttl, Clock clock) {
        return new IdempotencyStore<>(ttl, clock);
    }
}
