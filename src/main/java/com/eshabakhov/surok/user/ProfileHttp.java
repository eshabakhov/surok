/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Personal profile of the currently authenticated account.
 *
 * @since 0.0.1
 */
@RestController
public final class ProfileHttp {

    /** Shared operation declarations. */
    private final Operations operations;

    /** Create the personal profile resource. */
    public ProfileHttp() {
        this(new OpenApiYaml().operations());
    }

    /**
     * Create the profile resource with an explicit operation catalog.
     *
     * @param operations Shared operation declarations
     */
    private ProfileHttp(final Operations operations) {
        this.operations = operations;
    }

    /**
     * Render the current user's profile and school context.
     *
     * @param user Current user
     * @param request HTTP request
     * @return Profile page
     * @throws Exception If printing fails
     */
    @GetMapping(value = "/users/profile", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> profile(
        @AuthenticationPrincipal final UserAccount user,
        final HttpServletRequest request
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request).type();
        final UserAccount actor = this.operations.operation("Profile.read")
            .permission(user).permit(user);
        final String name = actor.account().username();
        String initial = "U";
        if (!name.isEmpty()) {
            initial = name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        }
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            new SurokWeb(
                actor,
                new CsrfToken(request)
            ).print(
                new MediaXslt(
                    new MediaXml("surok").attribute("path", request.getRequestURI()),
                    new XsltClasspath("xslt/profile.xsl", "profile")
                )
            ).with("initial", initial).with("roles", actor.roles()).with(
                "memberships", new MembershipsUser(actor)
            ).print()
        );
    }
}
