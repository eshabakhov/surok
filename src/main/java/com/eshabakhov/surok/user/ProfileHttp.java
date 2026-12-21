/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.media.AcHttp;
import com.eshabakhov.surok.media.MdXml;
import com.eshabakhov.surok.media.MdXslt;
import com.eshabakhov.surok.media.SrWeb;
import com.eshabakhov.surok.media.XsClasspath;
import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.security.OaYaml;
import com.eshabakhov.surok.security.Operations;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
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
        this(new OaYaml().operations());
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
        @AuthenticationPrincipal final UrAccount user,
        final HttpServletRequest request
    ) throws Exception {
        final MediaType type = new AcHttp(request).type();
        final UrAccount actor = this.operations.operation("Profile.read")
            .permission(user).permit(user);
        final String name = actor.account().username();
        String initial = "U";
        if (!name.isEmpty()) {
            initial = name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        }
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            new SrWeb(
                actor,
                new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
            ).print(
                new MdXslt(
                    new MdXml("surok").attribute("path", request.getRequestURI()),
                    new XsClasspath("xslt/profile.xsl", "profile")
                )
            ).with("initial", initial).with("roles", actor.roles()).with(
                "memberships", new MbsUser(actor)
            ).print()
        );
    }
}
