/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schoolclass;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.filter.FilterRequest;
import com.eshabakhov.surok.filter.FiltersRequest;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.school.SchoolPostgres;
import com.eshabakhov.surok.school.schoolclass.input.SchoolClassInput;
import com.eshabakhov.surok.school.schoolclass.input.SchoolClassInputException;
import com.eshabakhov.surok.school.schoolclass.input.SchoolClassInputHttp;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Unified school class HTTP resource; Accept selects HTML or versioned JSON/XML.
 * For example, request application/vnd.surok.school-classes.v1+json for the collection.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (1000 lines)
 * @checkstyle ParameterNumberCheck (1000 lines)
 */
@RestController
@RequestMapping("/schools/{school}/classes")
public class SchoolClassesHttp {

    /** JSON representation of the school class collection. */
    private static final String JSON = "application/vnd.surok.school-classes.v1+json";

    /** XML representation of the school class collection. */
    private static final String XML = "application/vnd.surok.school-classes.v1+xml";

    /** HTML representation containing only the class results. */
    private static final String FRAGMENT = "text/vnd.surok.school-classes-fragment+html";

    /** Shared operation declarations. */
    private final Operations operations;

    /** Database context. */
    private final DSLContext ctx;

    /**
     * New resource with explicitly constructed YAML operations.
     *
     * @param ctx Database context
     * @throws IOException If the API description cannot be read
     */
    @Autowired
    public SchoolClassesHttp(final DSLContext ctx) throws IOException {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public SchoolClassesHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Shows a collection or its results fragment.
     *
     * @param school School identifier
     * @param filters Filtering
     * @param page Pagination
     * @param sorts Sorting
     * @param request HTTP request
     * @param actor Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        produces = {
            MediaType.TEXT_HTML_VALUE, SchoolClassesHttp.JSON, SchoolClassesHttp.XML,
            SchoolClassesHttp.FRAGMENT
        }
    )
    public ResponseEntity<?> selection(
        @PathVariable final long school,
        final Filters filters,
        final Page page,
        final Sorts sorts,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(
            request,
            List.of(
                MediaType.TEXT_HTML,
                MediaType.valueOf(SchoolClassesHttp.JSON),
                MediaType.valueOf(SchoolClassesHttp.XML),
                MediaType.valueOf(SchoolClassesHttp.FRAGMENT)
            )
        ).type();
        final School sch = this.operations.operation("SchoolClasses.selection")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final Set<Filter> requested = new LinkedHashSet<>(filters.filters());
        requested.addAll(
            Stream.of("name", "name_ct")
                .filter(name -> request.getParameter(name) != null)
                .map(name -> new FilterRequest(name, request.getParameter(name))).toList()
        );
        final Filters applied = new FiltersRequest(requested);
        final SchoolClasses selected = sch.schoolClasses().selection(
            applied, page, sorts
        );
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE, SchoolClassesHttp.FRAGMENT -> {
                        final String view;
                        if (MediaType.TEXT_HTML.equals(type)) {
                            view = "list";
                        } else {
                            view = "list-fragment";
                        }
                        yield new SurokWeb(
                            actor,
                            new CsrfToken(request)
                        ).print(
                            new MediaXslt(
                                new MediaXml("surok").attribute("path", request.getRequestURI()),
                                new XsltClasspath("xslt/school-classes.xsl", view)
                            )
                        ).with("school", sch).with("navigation", sch.schedules()).with(
                            "error", request.getParameter("error") != null
                        ).with("filters", applied).with("sorts", sorts).with(
                            "classes", selected
                        ).print();
                    }
                    case SchoolClassesHttp.JSON -> selected.print(new MediaJson()).print();
                    case SchoolClassesHttp.XML -> selected.print(new MediaXml("classes")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Shows the browser form for creating a class.
     *
     * @param school School identifier
     * @param request HTTP request
     * @param actor Acting user
     * @return HTML creation form
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(value = "/create", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> form(
        @PathVariable final long school, final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, List.of(MediaType.TEXT_HTML)).type();
        final School selected = this.operations.operation("SchoolClasses.form")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            new SurokWeb(
                actor,
                new CsrfToken(request)
            ).print(
                new MediaXslt(
                    new MediaXml("surok").attribute("path", request.getRequestURI()),
                    new XsltClasspath("xslt/school-classes.xsl", "create")
                )
            ).with("school", selected).with("navigation", selected.schedules()).with(
                "error", request.getParameter("error") != null
            ).with(
                "schoolClass", new SchoolClassDraft(new SchoolClassInput())
            ).print()
        );
    }

    /**
     * Shows one class or its editing form.
     *
     * @param school School identifier
     * @param clazz Entity identifier
     * @param request HTTP request
     * @param actor Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        value = {"/{clazz}", "/{clazz}/edit"},
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.school-class-v1+json",
            "application/vnd.surok.school-class-v1+xml"
        }
    )
    public ResponseEntity<?> clazz(
        @PathVariable final long school,
        @PathVariable final long clazz,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "school-class-v1").type();
        final String operation;
        if (request.getRequestURI().endsWith("/edit")) {
            operation = "SchoolClasses.edit";
        } else {
            operation = "SchoolClasses.clazz";
        }
        final School sch = this.operations.operation(operation)
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final SchoolClass selected = sch.schoolClasses().clazz(clazz);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> {
                    final String view;
                    if (request.getRequestURI().endsWith("/edit")) {
                        view = "edit";
                    } else {
                        view = "details";
                    }
                    yield new SurokWeb(
                        actor,
                        new CsrfToken(request)
                    ).print(
                        new MediaXslt(
                            new MediaXml("surok").attribute("path", request.getRequestURI()),
                            new XsltClasspath("xslt/school-classes.xsl", view)
                        )
                    ).with("school", sch).with("navigation", sch.schedules()).with(
                        "error", request.getParameter("error") != null
                    ).with(
                        "schoolClass", selected
                    ).print();
                }
                case "application/vnd.surok.school-class-v1+json" ->
                    new SchoolClassV1(selected).print(new MediaJson()).print();
                case "application/vnd.surok.school-class-v1+xml" ->
                    new SchoolClassV1(selected).print(new MediaXml("schoolClass")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Creates a class from form fields.
     *
     * @param school School identifier
     * @param parameters Form fields
     * @param request HTTP request
     * @param actor Acting user
     * @return Created representation or redirect
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.school-class-v1+json",
            "application/vnd.surok.school-class-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "school-class-v1").type();
        final School target = this.operations.operation("SchoolClasses.create")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final String base = String.format("/schools/%d/classes", school);
        ResponseEntity<?> response;
        try {
            response = SchoolClassesHttp.result(
                type, target.schoolClasses().create(new SchoolClassInputHttp(parameters)),
                HttpStatus.CREATED, base, base
            );
        } catch (final SchoolClassInputException exception) {
            if (!MediaType.TEXT_HTML.equals(type)) {
                throw exception;
            }
            response = ResponseEntity.status(HttpStatus.FOUND).location(
                URI.create(String.format("%s/create?error=empty", request.getRequestURI()))
            ).build();
        }
        return response;
    }

    /**
     * Creates a class from a JSON document.
     *
     * @param school School identifier
     * @param json Input document
     * @param request HTTP request
     * @param actor Acting user
     * @return Created representation
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = "application/vnd.surok.school-class-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.school-class-v1+json",
            "application/vnd.surok.school-class-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "school-class-v1").type();
        final String base = String.format("/schools/%d/classes", school);
        return SchoolClassesHttp.result(
            type, this.operations.operation("SchoolClasses.create")
                .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
                .schools().school(school)
                .schoolClasses().create(new SchoolClassInputHttp(json)), HttpStatus.CREATED, base,
                base
        );
    }

    /**
     * Revises a class from a JSON document.
     *
     * @param school School identifier
     * @param clazz Entity identifier
     * @param json Input document
     * @param request HTTP request
     * @param actor Acting user
     * @return Revised representation or redirect
     * @throws Exception If revision fails
     */
    @PutMapping(
        value = "/{clazz}",
        consumes = "application/vnd.surok.school-class-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.school-class-v1+json",
            "application/vnd.surok.school-class-v1+xml"
        }
    )
    public ResponseEntity<?> revise(
        @PathVariable final long school,
        @PathVariable final long clazz,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "school-class-v1").type();
        final SchoolClass revised = this.operations.operation("SchoolClasses.revise")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school)
            .schoolClasses().revise(clazz, new SchoolClassInputHttp(json));
        return SchoolClassesHttp.result(
            type, revised, HttpStatus.OK, String.format("/schools/%d/classes", school),
            String.format("/schools/%d/classes/%d", school, revised.uid())
        );
    }

    /**
     * Removes a class.
     *
     * @param school School identifier
     * @param clazz Entity identifier
     * @param actor Acting user
     * @return Empty response
     * @throws Exception If removal fails
     */
    @DeleteMapping("/{clazz}")
    public ResponseEntity<Void> remove(
        @PathVariable final long school,
        @PathVariable final long clazz,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        this.operations.operation("SchoolClasses.remove")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school)
            .schoolClasses().remove(clazz);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<?> result(
        final MediaType type,
        final SchoolClass selected,
        final HttpStatus status,
        final String base,
        final String redirect
    ) throws Exception {
        return switch (type.toString()) {
            case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(redirect)).build();
            case "application/vnd.surok.school-class-v1+json" ->
                ResponseEntity.status(status)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new SchoolClassV1(selected).print(new MediaJson()).print());
            case "application/vnd.surok.school-class-v1+xml" ->
                ResponseEntity.status(status)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new SchoolClassV1(selected).print(new MediaXml("schoolClass")).print());
            case null, default -> throw new ResponseStatusException(
                HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
            );
        };
    }
}
