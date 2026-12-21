/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Administration of platform accounts and global roles.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (6 lines)
 * @checkstyle ParameterNumberCheck (308 lines)
 */
@RestController
public final class AccountAdminHttp {

    /** HTML fragment for the administrator account list. */
    private static final String FRAGMENT = "text/vnd.surok.users-fragment+html";

    /** Shared operation declarations. */
    private final Operations operations;

    /** Database context. */
    private final DSLContext ctx;

    /**
     * New resource with explicitly constructed YAML operations.
     *
     * @param ctx Database context
     */
    @Autowired
    public AccountAdminHttp(final DSLContext ctx) {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public AccountAdminHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * List registered users for the administrator.
     *
     * @param filters Login search
     * @param page Requested page
     * @param request HTTP request
     * @param actor Acting administrator
     * @return Account list or its search results
     * @throws Exception If access or rendering fails
     */
    @GetMapping(
        value = "/admin/users", produces = {MediaType.TEXT_HTML_VALUE, AccountAdminHttp.FRAGMENT}
    )
    public ResponseEntity<String> adminUsers(
        final Filters filters, final Page page, final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(
            request, List.of(MediaType.TEXT_HTML, MediaType.valueOf(AccountAdminHttp.FRAGMENT))
        ).type();
        final Users users = this.operations.operation("Users.selection").permission(actor)
            .permit(new UsersPostgres(this.ctx));
        if (page.limit() < 1 || page.offset() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page");
        }
        final String search = filters.filters().stream()
            .filter(filter -> "name".equals(filter.name()))
            .map(Filter::value).findFirst().orElse("");
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                new SurokWeb(
                    actor,
                    new CsrfToken(request)
                ).print(
                    new MediaXslt(
                        new MediaXml("surok").attribute("path", request.getRequestURI()),
                        new XsltClasspath("xslt/admin-users.xsl", "list")
                    )
                ).with("users", users.selection(Set.of(), search, page)).with("search", search)
                    .with("fragment", type.equals(MediaType.valueOf(AccountAdminHttp.FRAGMENT)))
                    .with("created", request.getParameter("created") != null).print()
            );
    }

    /**
     * Show the selected account and its school memberships to an administrator.
     *
     * @param user Selected account identifier
     * @param request HTTP request
     * @param actor Acting administrator
     * @return Account profile
     * @throws Exception If access or rendering fails
     */
    @GetMapping(value = "/admin/users/{user}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> adminProfile(
        @PathVariable final long user, final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        new AcceptedHttp(request).type();
        final Users users = this.operations.operation("Users.profile").permission(actor)
            .permit(new UsersPostgres(this.ctx));
        final UserAccount account;
        try {
            account = users.identification(user);
        } catch (final UserNotFoundException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found", missing);
        }
        return ResponseEntity.ok().contentType(
            new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
        ).body(
            new SurokWeb(
                actor,
                new CsrfToken(request)
            ).print(
                new MediaXslt(
                    new MediaXml("surok").attribute("path", request.getRequestURI()),
                    new XsltClasspath("xslt/admin-users.xsl", "profile")
                )
            ).with("member", account).with("memberships", new MembershipsUser(account)).print()
        );
    }

    /**
     * Open the administrator's account creation form.
     *
     * @param request HTTP request
     * @param actor Acting administrator
     * @return Account form
     * @throws Exception If access or rendering fails
     */
    @GetMapping(value = "/admin/users/create", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> adminForm(
        final HttpServletRequest request, @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        new AcceptedHttp(request).type();
        return ResponseEntity.ok().contentType(
            new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
        ).body(
            AccountAdminHttp.adminPage(
                request, this.operations.operation("Users.form").permission(actor).permit(actor),
                new UserSignup(), ""
            )
        );
    }

    /**
     * Create an independent account from the administrator's form.
     *
     * @param parameters Submitted account fields
     * @param request HTTP request
     * @param actor Acting administrator
     * @return Redirect after creation or the submitted form with a validation error
     * @throws Exception If access or storage fails
     */
    @PostMapping(
        value = "/admin/users", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.TEXT_HTML_VALUE
    )
    public ResponseEntity<String> adminCreate(
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request, @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        new AcceptedHttp(request).type();
        final UserSignup form = new UserSignup(parameters);
        ResponseEntity<String> response;
        try {
            this.operations.operation("Users.create").permission(actor)
                .permit(form).register(new UsersPostgres(this.ctx));
            response = ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create("/admin/users?created")).build();
        } catch (final UserCreationException exception) {
            response = ResponseEntity.badRequest().contentType(
                new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
            ).body(AccountAdminHttp.adminPage(request, actor, form, exception.getMessage()));
        }
        return response;
    }

    /**
     * Remove user.
     *
     * @param user User's Id
     * @param actor Acting user
     * @return Nothing
     * @throws Exception If remove fails
     */
    @DeleteMapping("/users/{user}")
    public ResponseEntity<Void> remove(
        @PathVariable final long user, @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        this.operations.operation("Users.remove").permission(actor)
            .permit(new UsersPostgres(this.ctx)).deactivate(user);
        return ResponseEntity.noContent().build();
    }

    /**
     * Assign role to user.
     *
     * @param user User's ID
     * @param request Role payload
     * @param actor Acting user
     * @return ResponseEntity with {@link Role}
     * @throws Exception if assign fails
     */
    @PostMapping("/users/{user}/roles")
    public ResponseEntity<JsonNode> assignRole(
        @PathVariable final long user,
        @RequestBody final JsonNode request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final UserAccount target = this.operations.operation("UserRoles.grant").permission(actor)
            .permit(new UsersPostgres(this.ctx)).identification(user);
        final JsonNode rolenode = request.get("role");
        if (rolenode == null || rolenode.asText().isBlank()) {
            throw new RoleAssignmentException("Role is required");
        }
        final Role assigned = target.grant(
            switch (rolenode.asText()) {
                case "ADMIN" -> Roles.RoleEnum.ADMIN;
                case null, default -> throw new RoleAssignmentException(
                    "Only ADMIN can be assigned globally"
                );
            }
        );
        return ResponseEntity.created(
            URI.create(
                String.format(
                    "/users/%d/roles/%d",
                    user,
                    assigned.uid()
                )
            )
        ).body(assigned.print(new MediaJson()).print());
    }

    /**
     * Retrieve list of user's role.
     *
     * @param user User's Id
     * @param actor Acting user
     * @return ResponseEntity with list of {@link Role}
     */
    @GetMapping("/users/{user}/roles")
    public ResponseEntity<JsonNode> listRoles(
        @PathVariable final long user, @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        return ResponseEntity.ok(
            this.operations.operation("UserRoles.list").permission(actor)
                .permit(new UsersPostgres(this.ctx)).identification(user)
                .roles().print(new MediaJson()).print()
        );
    }

    /**
     * Remove user's role.
     *
     * @param user User's Id
     * @param role Role
     * @param actor Acting user
     * @return Nothing
     * @throws Exception If delete fails
     */
    @DeleteMapping("/users/{user}/roles/{role}")
    public ResponseEntity<Void> removeRole(
        @PathVariable final long user,
        @PathVariable final long role,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        this.operations.operation("UserRoles.revoke").permission(actor)
            .permit(new UsersPostgres(this.ctx)).identification(user).revoke(role);
        return ResponseEntity.noContent().build();
    }

    private static String adminPage(
        final HttpServletRequest request, final UserAccount actor,
        final UserSignup form, final String message
    ) throws Exception {
        return new SurokWeb(
            actor, new CsrfToken(request)
        ).print(
            new MediaXslt(
                new MediaXml("surok").attribute("path", request.getRequestURI()),
                new XsltClasspath("xslt/admin-users.xsl", "create")
            )
        ).with("registration", form).with("message", message).print();
    }
}
