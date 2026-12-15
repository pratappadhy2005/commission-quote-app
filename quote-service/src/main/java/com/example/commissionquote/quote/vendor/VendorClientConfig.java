package com.example.commissionquote.quote.vendor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.example.commissionquote.quote.domain.CommissionQuoteClient;

// Properties are registered here rather than scanned from the main class, so web-layer
// test slices don't need vendor settings.
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VendorProperties.class)
class VendorClientConfig {

    @Bean
    CommissionQuoteClient commissionQuoteClient(VendorProperties properties, RestClient.Builder restClientBuilder) {
        return VendorClientFactory.create(properties, restClientBuilder);
    }
}
