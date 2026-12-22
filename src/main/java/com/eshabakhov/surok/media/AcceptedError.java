/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Accepted representation for an error or an authentication challenge.
 * For example, a browser navigation prefers HTML over its XML fallback.
 *
 * @since 0.0.1
 */
public final class AcceptedError implements Accepted {

    /** Incoming request. */
    private final HttpServletRequest request;

    /**
     * New error representation selector.
     *
     * @param request Incoming request
     */
    public AcceptedError(final HttpServletRequest request) {
        this.request = request;
    }

    @Override
    public MediaType type() {
        final List<MediaType> defaults = List.of(
            MediaType.TEXT_HTML, MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML
        );
        final List<MediaType> supported = new ArrayList<>(defaults.size());
        MediaType.parseMediaTypes(this.request.getHeader(HttpHeaders.ACCEPT)).stream()
            .map(type -> new MediaType(type.getType(), type.getSubtype()))
            .filter(type -> !type.isWildcardSubtype()).filter(
                type -> defaults.contains(type) || "application".equals(type.getType())
                    && (type.getSubtype().endsWith("+json") || type.getSubtype().endsWith("+xml"))
            ).forEach(supported::add);
        supported.addAll(defaults);
        return new AcceptedHttp(this.request, supported).type();
    }
}
