/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.WebSessions;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.jooq.DSLContext;

/**
 * An issued browser login for controller tests.
 *
 * @since 0.0.1
 */
public final class SessionCookie extends Cookie {

    /**
     * Sign in the test account.
     *
     * @param database Application database
     * @param id Account id
     */
    public SessionCookie(final DSLContext database, final long id) {
        super(
            "SUROK_SESSION", new WebSessions(database, Duration.ofMinutes(30)).open(id, "", false)
        );
    }
}
