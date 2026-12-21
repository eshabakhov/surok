/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.user.UserAccountAuthenticated;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Administrator-only permission matrix with negotiated HTML, JSON and XML representations.
 * For example, GET /permissions with the versioned JSON Accept header prints controller rules.
 *
 * @since 0.0.1
 */
@RestController
public class PermissionsHttp {

    /** Application operation permissions. */
    private final Operations catalog;

    /**
     * New resource with explicitly constructed YAML operations.
     *
     * @throws IOException If the API description cannot be read
     */
    @Autowired
    public PermissionsHttp() throws IOException {
        this(new OpenApiYaml().operations());
    }

    /**
     * New permission resource.
     *
     * @param catalog Application operation permissions
     */
    public PermissionsHttp(final Operations catalog) {
        this.catalog = catalog;
    }

    /**
     * Show controller permissions for all roles.
     *
     * @param user Current administrator
     * @param request Current request
     * @return Negotiated permission matrix
     * @throws Exception If rendering fails
     */
    @GetMapping(
        value = "/permissions",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.permissions.v1+json",
            "application/vnd.surok.permissions.v1+xml"
        }
    )
    public ResponseEntity<?> page(
        @AuthenticationPrincipal final UserAccountAuthenticated user,
        final HttpServletRequest request
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "permissions.v1").type();
        final Permissions permissions = this.catalog.operation("Permissions.read").permission(user)
            .permit(new PermissionsSpring(this.catalog, request.getLocale()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE -> new SurokWeb(
                        user,
                        new CsrfToken(request)
                    ).print(
                        new MediaXslt(
                            new MediaXml("surok").attribute("path", request.getRequestURI()),
                            new XsltClasspath("xslt/permissions.xsl", "permissions")
                        )
                    ).with("permissions", permissions).print();
                    case "application/vnd.surok.permissions.v1+json" ->
                        permissions.print(new MediaJson()).print();
                    case "application/vnd.surok.permissions.v1+xml" ->
                        permissions.print(new MediaXml("permissions")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported permissions representation"
                    );
                }
            );
    }
}
