package com.example.commissionquote.quote.vendor;

import java.net.http.HttpClient;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Assembles a fully configured vendor client. Used by the Spring config and directly by
 * tests, so the tests exercise the same timeouts and resilience policy as production.
 */
public final class VendorClientFactory {

    private VendorClientFactory() {
    }

    public static HttpCommissionQuoteClient create(VendorProperties properties, RestClient.Builder restClientBuilder) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                // Plain HTTP/1.1: avoids the JDK client attempting an h2c upgrade on every request.
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        RestClient restClient = restClientBuilder
                .baseUrl(properties.baseUrl().toString())
                .requestFactory(requestFactory)
                .build();

        return new HttpCommissionQuoteClient(
                restClient,
                properties.apiKey(),
                VendorResilience.retry(properties.retry()),
                VendorResilience.circuitBreaker(properties.circuitBreaker()));
    }
}
