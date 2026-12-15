package com.example.commissionquote.vendor.chaos;

import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ChaosConfig {

    @Bean
    FailureInjector failureInjector(ChaosProperties properties) {
        return new FailureInjector(properties, RandomGenerator.getDefault(), Sleeper.threadSleeper());
    }
}
