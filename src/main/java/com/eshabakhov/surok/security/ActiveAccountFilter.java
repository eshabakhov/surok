/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * End the session of a disabled account before authorizing a request.
 *
 * @since 0.0.1
 */
final class ActiveAccountFilter extends OncePerRequestFilter {

    /** Database for account status. */
    private final DatabaseUserDetailsService accounts;

    ActiveAccountFilter(final DatabaseUserDetailsService accounts) {
        this.accounts = accounts;
    }

    @Override
    public void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response,
        final FilterChain chain
    ) throws ServletException, IOException {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof SessionUser user
            && !this.accounts.active(user.uid())) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
        }
        chain.doFilter(request, response);
    }
}
