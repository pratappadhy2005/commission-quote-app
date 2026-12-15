package com.example.commissionquote.vendor.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Writes the 401 as Problem Details. The message is the same for a missing key and a wrong
 * key, so callers can't use the difference to probe for valid keys.
 */
class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final byte[] BODY = """
            {"type":"about:blank","title":"Unauthorized","status":401,"detail":"Missing or invalid API key"}"""
            .getBytes(StandardCharsets.UTF_8);

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        // JSON is always UTF-8, so write bytes rather than adding a charset parameter.
        response.getOutputStream().write(BODY);
    }
}
