/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UserAccountAuthenticated;
import com.eshabakhov.surok.user.UserAccountPostgres;
import com.eshabakhov.surok.user.UsersPostgres;
import java.io.IOException;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Database user details service for Spring Security.
 *
 * <p>Loads user details from PostgreSQL database.</p>
 *
 * @since 0.0.1
 */
@Service
@SuppressWarnings("PMD.AvoidCatchingGenericException")
public final class DatabaseUserDetailsService implements UserDetailsService {

    /** Database context. */
    private final DSLContext ctx;

    /** Shared application operations. */
    private final Operations operations;

    /**
     * New authentication service using the packaged operation catalog.
     *
     * @param ctx Database context
     * @throws IOException If the operation catalog cannot be read
     */
    @Autowired
    DatabaseUserDetailsService(final DSLContext ctx) throws IOException {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New authentication service with explicit operations.
     *
     * @param ctx Database context
     * @param operations Application operations
     */
    DatabaseUserDetailsService(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    @Override
    public UserDetails loadUserByUsername(final String username) throws UsernameNotFoundException {
        try {
            return new UserAccountAuthenticated(
                new UsersPostgres(this.ctx).authentication(username), this.operations
            );
            //@checkstyle IllegalCatch (1 line)
        } catch (final Exception ex) {
            throw new UsernameNotFoundException(String.format("User '%s' not found", username), ex);
        }
    }

    /**
     * Reattach the account from a stored browser login to this application's database.
     *
     * @param id Stable account id
     * @return Actor with current account state
     */
    UserAccountAuthenticated account(final long id) {
        return new UserAccountAuthenticated(new UserAccountPostgres(this.ctx, id), this.operations);
    }
}
