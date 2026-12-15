package com.example.commissionquote.vendor.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * API keys the vendor accepts, bound from {@code vendor.security.accepted-api-keys}.
 * More than one key can be active, so a key can be rotated without downtime:
 * add the new key, move clients over, then remove the old one.
 * The app refuses to start if no key is configured.
 */
@Validated
@ConfigurationProperties("vendor.security")
public record ApiKeyProperties(@NotEmpty List<@NotBlank String> acceptedApiKeys) {
}
