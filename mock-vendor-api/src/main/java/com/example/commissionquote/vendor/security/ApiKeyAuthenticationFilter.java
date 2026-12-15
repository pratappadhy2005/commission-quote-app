package com.example.commissionquote.vendor.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates the request when the {@code api-key} header holds an accepted key.
 * If the key is missing or wrong it does nothing; Spring Security then rejects the request
 * through the authentication entry point, so all 401s come from one place.
 *
 * <p>Not a Spring bean on purpose: it is added to the security filter chain only, so it is
 * not also registered as a plain servlet filter.
 */
class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    static final String API_KEY_HEADER = "api-key";
    private static final String CLIENT_PRINCIPAL = "vendor-api-client";

    private final ApiKeyVerifier verifier;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    ApiKeyAuthenticationFilter(ApiKeyVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (verifier.isValid(request.getHeader(API_KEY_HEADER))) {
            SecurityContext context = contextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    CLIENT_PRINCIPAL, null, List.of(new SimpleGrantedAuthority("ROLE_API_CLIENT"))));
            contextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }
}
