/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.media.AcHttp;
import com.eshabakhov.surok.media.MdJson;
import com.eshabakhov.surok.media.MdXml;
import com.eshabakhov.surok.media.MdXslt;
import com.eshabakhov.surok.media.SrWeb;
import com.eshabakhov.surok.media.XsClasspath;
import com.eshabakhov.surok.school.SlPostgres;
import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.security.OaYaml;
import com.eshabakhov.surok.security.Operations;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * School roster, enrollment, and school role assignments.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (6 lines)
 * @checkstyle ParameterNumberCheck (504 lines)
 */
@RestController
public final class SchoolMembersHttp {

    /** HTML fragment used by roster search and pagination. */
    private static final String FRAGMENT = "text/vnd.surok.school-users-fragment+html";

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
    public SchoolMembersHttp(final DSLContext ctx) {
        this(ctx, new OaYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public SchoolMembersHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Lists a school's members.
     *
     * @param school School identifier
     * @param filters Search filters
     * @param page Requested page
     * @param request HTTP request
     * @param actor Acting user
     * @return Members
     * @throws Exception If printing fails
     */
    @GetMapping(
        value = "/schools/{school}/users",
        produces = {
            "application/vnd.surok.school-users.v1+json",
            "application/vnd.surok.school-users.v1+xml",
            MediaType.TEXT_HTML_VALUE, SchoolMembersHttp.FRAGMENT
        }
    )
    public ResponseEntity<?> schoolUsers(
        @PathVariable final long school, final Filters filters, final Page page,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final MediaType type = new AcHttp(
            request, List.of(
                MediaType.parseMediaType("application/vnd.surok.school-users.v1+json"),
                MediaType.parseMediaType("application/vnd.surok.school-users.v1+xml"),
                MediaType.TEXT_HTML, MediaType.valueOf(SchoolMembersHttp.FRAGMENT)
            )
        ).type();
        final School selected = this.operations.operation("SchoolUsers.list")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case "application/vnd.surok.school-users.v1+json" ->
                        selected.members().print(new MdJson()).print();
                    case "application/vnd.surok.school-users.v1+xml" ->
                        selected.members().print(new MdXml("users")).print();
                    case MediaType.TEXT_HTML_VALUE, SchoolMembersHttp.FRAGMENT -> {
                        if (page.limit() < 1 || page.offset() < 1) {
                            throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "Invalid page"
                            );
                        }
                        final String search = filters.filters().stream()
                            .filter(filter -> "name".equals(filter.name()))
                            .map(Filter::value).findFirst().orElse("");
                        final String name = request.getParameter("role");
                        final Users members;
                        if (name == null) {
                            members = selected.members().selection(Set.of(), search, page);
                        } else {
                            final Roles.RoleEnum role = SchoolMembersHttp.role(name);
                            if (!new RlsPositions().contains(role)) {
                                throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST, "Expected a school role"
                                );
                            }
                            members = selected.members().selection(Set.of(role), search, page);
                        }
                        yield new SrWeb(
                            actor,
                            new CsToken(
                                (CsrfToken) request.getAttribute(CsrfToken.class.getName())
                            )
                        ).print(
                            new MdXslt(
                                new MdXml("surok").attribute("path", request.getRequestURI()),
                                new XsClasspath("xslt/roster.xsl", Objects.toString(name, ""))
                            )
                        ).with("school", selected).with("navigation", selected.schedules()).with(
                            "fragment", SchoolMembersHttp.FRAGMENT.equals(type.toString())
                        ).with(
                            "enroll", type.equals(MediaType.TEXT_HTML)
                            && this.operations.operation("SchoolUsers.form")
                                .permission(actor, selected).allows()
                        ).with("search", search).with("users", members).print();
                    }
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Find registered accounts for the school enrollment form.
     *
     * @param school School identifier
     * @param query Login fragment or email address
     * @param request HTTP request
     * @param actor Acting account
     * @return School enrollment page
     * @throws Exception If the form cannot be rendered
     */
    @GetMapping(value = "/schools/{school}/users/create", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> form(
        @PathVariable final long school,
        @RequestParam(name = "q", defaultValue = "") final String query,
        final HttpServletRequest request, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final School selected = this.operations.operation("SchoolUsers.form")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final String search = query.strip();
        return ResponseEntity.ok().contentType(
            new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)
        ).body(
            new SrWeb(
                actor, new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
            ).print(
                new MdXslt(
                    new MdXml("surok").attribute("path", request.getRequestURI()),
                    new XsClasspath("xslt/roster.xsl", "create")
                )
            ).with("school", selected).with("navigation", selected.schedules())
                .with("search", search).with("unknown", request.getParameter("unknown") != null)
                .with("results", request.getParameter("results") != null)
                .items("candidate", selected.members().search(search)).print()
        );
    }

    /**
     * Show an account and its positions in the requested school.
     *
     * @param school School identifier
     * @param user Member identifier
     * @param request HTTP request
     * @param actor Acting user
     * @return School profile
     * @throws Exception If the profile cannot be loaded
     */
    @GetMapping(
        value = "/schools/{school}/users/{user}",
        produces = {
            MediaType.TEXT_HTML_VALUE, "application/vnd.surok.school-user.v1+json",
            "application/vnd.surok.school-user.v1+xml"
        }
    )
    public ResponseEntity<?> member(
        @PathVariable final long school, @PathVariable final long user,
        final HttpServletRequest request, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final MediaType type = new AcHttp(
            request, List.of(
                MediaType.TEXT_HTML,
                MediaType.parseMediaType("application/vnd.surok.school-user.v1+json"),
                MediaType.parseMediaType("application/vnd.surok.school-user.v1+xml")
            )
        ).type();
        final School selected = this.operations.operation("SchoolUsers.profile")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final Users members = selected.members();
        final UrAccount account;
        try {
            account = members.identification(user);
        } catch (final UserNotFoundException missing) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "School member not found", missing
            );
        }
        final UrAccount profile = new UrAcListed(
            account, account.account().username(), account.roles().list()
        );
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE -> new SrWeb(
                        actor,
                        new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
                    ).print(
                        new MdXslt(
                            new MdXml("surok").attribute("path", request.getRequestURI()),
                            new XsClasspath("xslt/roster.xsl", "profile")
                        )
                    ).with("school", selected).with("navigation", selected.schedules())
                        .with("member", profile).with("positions", new RlsPositions()).with(
                            "grant", this.operations.operation("SchoolRoles.grant")
                                .permission(actor, selected).allows()
                        ).with(
                            "revoke", this.operations.operation("SchoolRoles.revoke")
                                .permission(actor, selected).allows()
                        ).print();
                    case "application/vnd.surok.school-user.v1+json" ->
                        profile.print(new MdJson()).print();
                    case "application/vnd.surok.school-user.v1+xml" ->
                        profile.print(new MdXml("user")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Adds an existing account to a school.
     *
     * @param school School identifier
     * @param user Account identifier
     * @param request HTTP request
     * @param actor Acting user
     * @return School member
     * @throws Exception If assignment fails
     */
    @PutMapping(
        value = "/schools/{school}/users/{user}",
        produces = {
            "application/vnd.surok.school-user.v1+json",
            "application/vnd.surok.school-user.v1+xml"
        }
    )
    public ResponseEntity<?> addSchoolUser(
        @PathVariable final long school, @PathVariable final long user,
        final HttpServletRequest request, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        return SchoolMembersHttp.add(
            new AcHttp(
                request, List.of(
                    MediaType.parseMediaType("application/vnd.surok.school-user.v1+json"),
                    MediaType.parseMediaType("application/vnd.surok.school-user.v1+xml")
                )
            ).type(), this.operations.operation("SchoolUsers.add")
                .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
                .schools().school(school),
            new UrsPostgres(this.ctx).identification(user)
        );
    }

    /**
     * Adds an existing account with a position through the school roster form.
     *
     * @param school School identifier
     * @param login Username or email
     * @param role Requested school position
     * @param actor Acting account
     * @return School profile or roster with a lookup error
     * @throws Exception If assignment fails
     */
    @PostMapping(
        value = "/schools/{school}/users", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = MediaType.TEXT_HTML_VALUE
    )
    public ResponseEntity<Void> enroll(
        @PathVariable final long school, @RequestParam final String login,
        @RequestParam final String role, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final School selected = this.operations.operation("SchoolUsers.attach")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final School authorized = this.operations.operation("SchoolRoles.grant")
            .permission(actor, selected).permit(selected);
        final String path = String.format("/schools/%d/users", school);
        String location;
        try {
            final UrAccount account = new UrsPostgres(this.ctx).identification(login.strip());
            authorized.members().add(account, SchoolMembersHttp.role(role));
            location = String.format("%s/%d", path, account.uid());
        } catch (final UserNotFoundException missing) {
            location = String.format("%s/create?unknown", path);
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(location)).build();
    }

    /**
     * Adds an existing account identified by username or email.
     *
     * @param school School identifier
     * @param document Login document
     * @param request HTTP request
     * @param actor Acting user
     * @return School member
     * @throws Exception If identification or assignment fails
     */
    @PostMapping(
        value = "/schools/{school}/users",
        consumes = "application/vnd.surok.school-user.v1+json",
        produces = {
            "application/vnd.surok.school-user.v1+json",
            "application/vnd.surok.school-user.v1+xml"
        }
    )
    public ResponseEntity<?> attachSchoolUser(
        @PathVariable final long school, @RequestBody final JsonNode document,
        final HttpServletRequest request, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final MediaType type = new AcHttp(
            request, List.of(
                MediaType.parseMediaType("application/vnd.surok.school-user.v1+json"),
                MediaType.parseMediaType("application/vnd.surok.school-user.v1+xml")
            )
        ).type();
        final School selected = this.operations.operation("SchoolUsers.attach")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final JsonNode login = document.get("login");
        if (login == null || login.asText().isBlank()) {
            throw new RoleAssignmentException("Login is required");
        }
        return SchoolMembersHttp.add(
            type, selected, new UrsPostgres(this.ctx).identification(login.asText())
        );
    }

    /**
     * Removes a member from a school without deleting the account.
     *
     * @param school School identifier
     * @param user Account identifier
     * @param actor Acting user
     * @return Empty response
     * @throws Exception If removal fails
     */
    @DeleteMapping("/schools/{school}/users/{user}")
    public ResponseEntity<Void> removeSchoolUser(
        @PathVariable final long school, @PathVariable final long user,
        @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        this.operations.operation("SchoolUsers.remove")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).members().remove(user);
        return ResponseEntity.noContent().build();
    }

    /**
     * Lists a member's school roles.
     *
     * @param school School identifier
     * @param user Account identifier
     * @param actor Acting user
     * @return Roles
     * @throws Exception If lookup fails
     */
    @GetMapping(
        value = "/schools/{school}/users/{user}/roles",
        produces = "application/vnd.surok.school-roles.v1+json"
    )
    public ResponseEntity<JsonNode> schoolRoles(
        @PathVariable final long school, @PathVariable final long user,
        @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        return ResponseEntity.ok(
            this.operations.operation("SchoolRoles.list")
                .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
                .schools().school(school).members().identification(user).roles()
                .print(new MdJson()).print()
        );
    }

    /**
     * Grants a school role to a member.
     *
     * @param school School identifier
     * @param user Account identifier
     * @param document Role document
     * @param actor Acting user
     * @return Granted role
     * @throws Exception If assignment fails
     */
    @PostMapping(
        value = "/schools/{school}/users/{user}/roles",
        consumes = "application/vnd.surok.school-role.v1+json",
        produces = "application/vnd.surok.school-role.v1+json"
    )
    public ResponseEntity<JsonNode> grantSchoolRole(
        @PathVariable final long school, @PathVariable final long user,
        @RequestBody final JsonNode document, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final Users members = this.operations.operation("SchoolRoles.grant")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).members();
        final JsonNode name = document.get("role");
        if (name == null || name.asText().isBlank()) {
            throw new RoleAssignmentException("Role is required");
        }
        final Role granted = members.identification(user).grant(
            SchoolMembersHttp.role(name.asText())
        );
        return ResponseEntity.created(
            URI.create(String.format("/schools/%d/users/%d/roles/%d", school, user, granted.uid()))
        ).body(granted.print(new MdJson()).print());
    }

    /**
     * Revokes a member's school role.
     *
     * @param school School identifier
     * @param user Account identifier
     * @param role Role assignment identifier
     * @param actor Acting user
     * @return Empty response
     * @throws Exception If revocation fails
     */
    @DeleteMapping("/schools/{school}/users/{user}/roles/{role}")
    public ResponseEntity<Void> revokeSchoolRole(
        @PathVariable final long school, @PathVariable final long user,
        @PathVariable final long role, @AuthenticationPrincipal final UrAccount actor
    ) throws Exception {
        final Users members = this.operations.operation("SchoolRoles.revoke")
            .permission(actor, new SlPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).members();
        members.identification(user).revoke(role);
        return ResponseEntity.noContent().build();
    }

    private static Roles.RoleEnum role(final String name) throws RoleAssignmentException {
        try {
            return Roles.RoleEnum.valueOf(name);
        } catch (final IllegalArgumentException unknown) {
            throw new RoleAssignmentException("Unknown school role", unknown);
        }
    }

    private static ResponseEntity<?> add(
        final MediaType type, final School school, final UrAccount user
    ) throws Exception {
        final HttpStatus status;
        if (school.members().contains(user)) {
            status = HttpStatus.OK;
        } else {
            status = HttpStatus.CREATED;
        }
        final UrAccount added = school.members().add(user);
        return ResponseEntity.status(status)
            .contentType(new MediaType(type, StandardCharsets.UTF_8)).location(
                URI.create(String.format("/schools/%d/users/%d", school.uid(), user.uid()))
            ).body(
                switch (type.toString()) {
                    case "application/vnd.surok.school-user.v1+json" ->
                        added.print(new MdJson()).print();
                    case "application/vnd.surok.school-user.v1+xml" ->
                        added.print(new MdXml("user")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }
}
