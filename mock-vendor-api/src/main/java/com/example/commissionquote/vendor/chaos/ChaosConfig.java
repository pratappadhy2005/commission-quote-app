package com.example.commissionquote.vendor.chaos;

import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ChaosConfig {

    /**
     * Thread-safe randomness from java.base only.
     *
     * <p>Not {@code RandomGenerator.getDefault()}: its algorithm lives in the optional
     * jdk.random module, which the slim JRE runtime image doesn't ship, so the service failed
     * to start in Docker while every test passed on a full JDK. Each call goes to the calling
     * thread's own {@link ThreadLocalRandom}, so the bean is safe to share across requests.
     */
    @Bean
    RandomGenerator chaosRandom() {
        return () -> ThreadLocalRandom.current().nextLong();
    }

    @Bean
    FailureInjector failureInjector(ChaosProperties properties, RandomGenerator chaosRandom) {
        return new FailureInjector(properties, chaosRandom, Sleeper.threadSleeper());
    }
}
