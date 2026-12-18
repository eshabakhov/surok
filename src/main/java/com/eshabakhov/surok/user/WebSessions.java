/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.sql.ClasspathSql;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import org.jooq.DSLContext;

/**
 * Browser logins identified by an opaque token. PostgreSQL holds its digest,
 * the account id and the inactivity deadline.
 *
 * @since 0.0.1
 */
public final class WebSessions {

    /** Token entropy. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Application database. */
    private final DSLContext database;

    /** Inactivity timeout. */
    private final Duration timeout;

    /**
     * New session store.
     *
     * @param database Application database
     * @param timeout Maximum idle time
     */
    public WebSessions(final DSLContext database, final Duration timeout) {
        this.database = database;
        this.timeout = timeout;
    }

    /**
     * Issue a fresh token and retire the previous browser login atomically.
     *
     * @param user Account id
     * @param previous Previous cookie value, empty on first login
     * @param password Whether to record a successful local password check
     * @return New cookie value
     */
    public String open(final long user, final String previous, final boolean password) {
        final byte[] bytes = new byte[32];
        WebSessions.RANDOM.nextBytes(bytes);
        final String token = HexFormat.of().formatHex(bytes);
        this.database.query(
            new ClasspathSql("web-session/open.sql").text(), WebSessions.digest(previous),
            user, password, WebSessions.digest(token), user, this.timeout.toSeconds()
        ).execute();
        return token;
    }

    /**
     * Renew a live session on use.
     *
     * @param token Browser token
     * @return Current account id, or null if the login is invalid
     */
    public Long resume(final String token) {
        return this.database.resultQuery(
            new ClasspathSql("web-session/resume.sql").text(),
            this.timeout.toSeconds(), WebSessions.digest(token)
        ).fetchOneInto(Long.class);
    }

    /**
     * End this browser login.
     *
     * @param token Browser token
     */
    public void close(final String token) {
        this.database.query(
            new ClasspathSql("web-session/close.sql").text(), WebSessions.digest(token)
        ).execute();
    }

    private static byte[] digest(final String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (final NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
