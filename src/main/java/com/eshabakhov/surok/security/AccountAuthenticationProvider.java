/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UrAcAuth;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Verify password credentials with Spring, then issue a token for the local identity.
 *
 * @since 0.0.1
 */
final class AccountAuthenticationProvider extends DaoAuthenticationProvider {

    AccountAuthenticationProvider(final DatabaseUserDetailsService accounts) {
        super(accounts);
    }

    @Override
    public Authentication createSuccessAuthentication(
        final Object principal, final Authentication request, final UserDetails details
    ) {
        return super.createSuccessAuthentication(
            SessionUser.from((UrAcAuth) details), request, details
        );
    }
}
