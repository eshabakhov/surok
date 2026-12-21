/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.User;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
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
        this(ctx, new OpenApiYaml().operations());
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
        new AcceptedHttp(request).type();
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
                    .permit(new UserSignup()), ""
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
        final UserSignup form = new UserSignup(parameters);
        new AcceptedHttp(request).type();
        ResponseEntity<String> response;
        try {
            this.operations.operation("Registration.create").permission(actor)
                .permit(form).register(new UsersPostgres(this.ctx));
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
        final UserAccount created = this.operations.operation(
            "Registration.create"
        ).permission(actor)
            .permit(new UsersPostgres(this.ctx)).register(
            username.asText(), password.asText(), email.asText()
        );
        return ResponseEntity.created(
            URI.create(String.format("/users/%s", created.uid()))
        ).body(created.account().print(new MediaJson()).print());
    }

    private static String authentication(
        final HttpServletRequest request, final String view, final UserSignup form,
        final String error
    ) throws Exception {
        return new MediaXslt(
            new MediaXml("surok").attribute("path", request.getRequestURI()),
            new XsltClasspath("xslt/authentication.xsl", view)
        ).with(
            "csrf", new CsrfToken(request)
        ).with("error", request.getParameter("error"))
            .with("logout", request.getParameterMap().containsKey("logout"))
            .with("registered", request.getParameterMap().containsKey("registered"))
            .with("registration", form).with("message", error).print();
    }
}
