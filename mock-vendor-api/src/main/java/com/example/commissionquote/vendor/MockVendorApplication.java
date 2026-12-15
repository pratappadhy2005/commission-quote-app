package com.example.commissionquote.vendor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// Authentication is API-key only, so Spring Boot's default in-memory user (and its
// generated password in the logs) is not wanted.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class MockVendorApplication {

    public static void main(String[] args) {
        SpringApplication.run(MockVendorApplication.class, args);
    }
}
