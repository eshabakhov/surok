/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.Media;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Spring Security CSRF token representation.
 *
 * @since 0.0.1
 */
public final class CsrfToken implements Csrf {

    /** Spring Security token. */
    private final org.springframework.security.web.csrf.CsrfToken token;

    /**
     * New token representation from a request.
     *
     * @param request Servlet request
     */
    public CsrfToken(final HttpServletRequest request) {
        this((org.springframework.security.web.csrf.CsrfToken) request.getAttribute(
            org.springframework.security.web.csrf.CsrfToken.class.getName()
        ));
    }

    /**
     * New token representation.
     *
     * @param token Spring Security token
     */
    public CsrfToken(final org.springframework.security.web.csrf.CsrfToken token) {
        this.token = token;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        Media<T> printed = media;
        if (this.token != null) {
            printed = printed
                .with("token", this.token.getToken())
                .with("header", this.token.getHeaderName())
                .with("parameter", this.token.getParameterName());
        }
        return printed;
    }
}
