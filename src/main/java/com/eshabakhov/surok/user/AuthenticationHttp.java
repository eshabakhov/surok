/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.User;
import com.eshabakhov.surok.media.AcHttp;
import com.eshabakhov.surok.media.MdJson;
import com.eshabakhov.surok.media.MdXml;
import com.eshabakhov.surok.media.MdXslt;
import com.eshabakhov.surok.media.XsClasspath;
import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.security.OaYaml;
import com.eshabakhov.surok.security.Operations;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public login and registration forms and account registration.
 *
 * @since 0.0.1
 */
@RestController
public final class AuthenticationHttp {

    /** Shared operation declarations. */
    private final Operations operations;

    /** Database context. */
    private final DSLContext ctx;

    /**
     * Public authentication resources.
     *
     * @param ctx Database context
     */
    @Autowired
    public AuthenticationHttp(final DSLContext ctx) {
        this(ctx, new OaYaml().operations());
    }

    /**
     * Authentication resources with an explicit operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    private AuthenticationHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Render a login or registration form.
     *
     * @param request HTTP request
     * @param actor Acting visitor
     * @return Public form
     * @throws Exception If printing fails
     */
    @GetMapping(value = {"/users/login", "/users/register"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> authenticationPage(
        final HttpServletRequest request, @AuthenticationPrincipal final User actor
    ) throws Exception {
        new AcHttp(request).type();
        final String view;
        final String operation;
        if (request.getRequestURI().endsWith("/register")) {
            view = "register";
            operation = "Registration.form";
        } else {
            view = "login";
            operation = "Login.form";
        }
        return ResponseEntity.ok().contentType(
            new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
        ).body(
            AuthenticationHttp.authentication(
                request, view, this.operations.operation(operation).permission(actor)
                    .permit(new UrSignup()), ""
            )
        );
    }

    /**
     * Register a personal account from a CSRF-protected browser form.
     *
     * @param parameters Submitted fields
     * @param request HTTP request
     * @param actor Acting visitor
     * @return Login redirect or the form containing a validation error
     * @throws Exception If storage or printing fails
     */
    @PostMapping(
        value = "/users",
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.TEXT_HTML_VALUE
    )
    public ResponseEntity<String> registerForm(
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request, @AuthenticationPrincipal final User actor
    ) throws Exception {
        final UrSignup form = new UrSignup(parameters);
        new AcHttp(request).type();
        ResponseEntity<String> response;
        try {
            this.operations.operation("Registration.create").permission(actor)
                .permit(form).register(new UrsPostgres(this.ctx));
            response = ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/users/login?registered")).build();
        } catch (final UserCreationException exception) {
            response = ResponseEntity.badRequest().contentType(
                new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
            ).body(
                AuthenticationHttp.authentication(request, "register", form, exception.getMessage())
            );
        }
        return response;
    }

    /**
     * Register a user.
     *
     * @param request Registration request
     * @param actor Acting visitor
     * @return Created user
     * @throws Exception If registration fails
     */
    @PostMapping(
        value = "/users",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<JsonNode> register(
        @RequestBody final JsonNode request, @AuthenticationPrincipal final User actor
    ) throws Exception {
        final JsonNode username = request.get("username");
        if (username == null || username.asText().isBlank()) {
            throw new UserCreationException("Username is required");
        }
        final JsonNode password = request.get("password");
        if (password == null || password.asText().isBlank()) {
            throw new UserCreationException("Password is required");
        }
        final JsonNode email = request.get("email");
        if (email == null || email.asText().isBlank()) {
            throw new UserCreationException("Email is required");
        }
        if (request.has("school")) {
            throw new UserCreationException("School membership is managed separately");
        }
        final UrAccount created = this.operations.operation("Registration.create").permission(actor)
            .permit(new UrsPostgres(this.ctx)).register(
            username.asText(), password.asText(), email.asText()
        );
        return ResponseEntity.created(
            URI.create(String.format("/users/%s", created.uid()))
        ).body(created.account().print(new MdJson()).print());
    }

    private static String authentication(
        final HttpServletRequest request, final String view, final UrSignup form, final String error
    ) throws Exception {
        return new MdXslt(
            new MdXml("surok").attribute("path", request.getRequestURI()),
            new XsClasspath("xslt/authentication.xsl", view)
        ).with(
            "csrf", new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
        ).with("error", request.getParameter("error"))
            .with("logout", request.getParameterMap().containsKey("logout"))
            .with("registered", request.getParameterMap().containsKey("registered"))
            .with("registration", form).with("message", error).print();
    }
}
