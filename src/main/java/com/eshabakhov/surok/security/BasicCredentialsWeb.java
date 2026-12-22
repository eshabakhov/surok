/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.media.AcceptedError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.www.BasicAuthenticationConverter;
import org.springframework.web.server.ResponseStatusException;

/**
 * Basic credentials for API requests without an established website session.
 *
 * @since 0.0.1
 */
public final class BasicCredentialsWeb implements AuthenticationConverter {

    /** Basic credentials converter. */
    private final AuthenticationConverter origin;

    /**
     * Basic authentication for non-browser requests.
     */
    public BasicCredentialsWeb() {
        this(new BasicAuthenticationConverter());
    }

    /**
     * New website-aware converter.
     *
     * @param origin Basic credentials converter
     */
    public BasicCredentialsWeb(final AuthenticationConverter origin) {
        this.origin = origin;
    }

    @Override
    public Authentication convert(final HttpServletRequest request) {
        Authentication result = null;
        if (!BasicCredentialsWeb.browser(request)
            && SecurityContextHolder.getContext().getAuthentication() == null) {
            result = this.origin.convert(request);
        }
        return result;
    }

    /**
     * Select website login for a browser navigation.
     *
     * @param request Incoming request
     * @return Whether HTML login is appropriate
     */
    static boolean browser(final HttpServletRequest request) {
        boolean browser = false;
        try {
            if (MediaType.TEXT_HTML.equals(new AcceptedError(request).type())) {
                browser = request.getHeader(HttpHeaders.AUTHORIZATION) == null
                    || MediaType.parseMediaTypes(
                        request.getHeader(HttpHeaders.ACCEPT)
                    ).stream().anyMatch(
                        type -> type.includes(MediaType.TEXT_HTML)
                            && !type.isWildcardType() && type.getQualityValue() > 0.0
                    );
            }
        } catch (final InvalidMediaTypeException | ResponseStatusException ignored) {
            browser = false;
        }
        return browser;
    }
}
