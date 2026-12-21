/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.federal.curriculum.Curriculum;
import com.eshabakhov.surok.federal.curriculum.CurriculumWithRequirements;
import com.eshabakhov.surok.federal.curriculum.CurriculumsPostgres;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInput;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInputForm;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInputHttp;
import com.eshabakhov.surok.federal.subject.SubjectsFederal;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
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
 * HTTP controller for federal curriculum requirements.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (1000 lines)
 * @checkstyle ParameterNumberCheck (1000 lines)
 */
@RestController
@RequestMapping("/federal/curriculums/{curriculum}/requirements")
public class RequirementsHttp {

    /** HTML fragment representation of the requirement collection. */
    private static final String FRAGMENT =
        "text/vnd.surok.federal-curriculum-requirements-fragment+html";

    /** Shared operation declarations. */
    private final Operations operations;

    /** JOOQ context. */
    private final DSLContext ctx;

    /**
     * New resource with explicitly constructed YAML operations.
     *
     * @param ctx Database context
     * @throws IOException If the API description cannot be read
     */
    @Autowired
    public RequirementsHttp(final DSLContext ctx) throws IOException {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public RequirementsHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Shows curriculum requirements.
     *
     * @param current Curriculum ID
     * @param filters Filtering
     * @param page Pagination
     * @param sorts Sorting
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Response with the negotiated representation or redirect
     * @throws Exception If selection fails
     */
    @GetMapping(
        value = "",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.federal-curriculum-requirements.v1+json",
            "application/vnd.surok.federal-curriculum-requirements.v1+xml",
            RequirementsHttp.FRAGMENT
        }
    )
    public ResponseEntity<?> selection(
        @PathVariable("curriculum") final long current,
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
                MediaType.valueOf(
                    "application/vnd.surok.federal-curriculum-requirements.v1+json"
                ),
                MediaType.valueOf(
                    "application/vnd.surok.federal-curriculum-requirements.v1+xml"
                ),
                MediaType.valueOf(RequirementsHttp.FRAGMENT)
            )
        ).type();
        final Curriculum curriculum = this.operations.operation("Requirements.selection")
            .permission(actor).permit(new CurriculumsPostgres(this.ctx)).curriculum(current);
        final Requirements selected = curriculum.requirements().selection(filters, page, sorts);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE, RequirementsHttp.FRAGMENT -> {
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
                                new XsltClasspath("xslt/federal-curriculum-requirements.xsl", view)
                            )
                        ).with(
                            "subjects", new SubjectsFederal(this.ctx)
                        ).with("firstGrade", curriculum.grades().getFirst()).with(
                            "lastGrade", curriculum.grades().getLast()
                        ).with(
                            "curriculum",
                            new CurriculumWithRequirements(curriculum, selected)
                        ).with("filters", filters).with("sorts", sorts).with(
                            "requirement", new RequirementDraft(new RequirementInput(), new SubjectsFederal(this.ctx))
                        ).print();
                    }
                    case "application/vnd.surok.federal-curriculum-requirements.v1+json" ->
                        selected.print(new MediaJson()).print();
                    case "application/vnd.surok.federal-curriculum-requirements.v1+xml" ->
                        selected.print(new MediaXml("requirements")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Shows one curriculum requirement.
     *
     * @param current Curriculum ID
     * @param requirement Requirement ID
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Response with the negotiated representation or redirect
     * @throws Exception If lookup fails
     */
    @GetMapping(
        value = "/{requirement}",
        produces = {
            "application/vnd.surok.federal-curriculum-requirement-v1+json",
            "application/vnd.surok.federal-curriculum-requirement-v1+xml"
        }
    )
    public ResponseEntity<?> requirement(
        @PathVariable("curriculum") final long current,
        @PathVariable final long requirement,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(
            request,
            List.of(
                MediaType.parseMediaType(
                    "application/vnd.surok.federal-curriculum-requirement-v1+json"
                ),
                MediaType.parseMediaType(
                    "application/vnd.surok.federal-curriculum-requirement-v1+xml"
                )
            )
        ).type();
        final Requirement selected = this.operations.operation("Requirements.requirement")
            .permission(actor).permit(new RequirementsPostgres(this.ctx, current))
            .requirement(requirement);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case "application/vnd.surok.federal-curriculum-requirement-v1+json" ->
                    new RequirementV1(selected).print(new MediaJson()).print();
                case "application/vnd.surok.federal-curriculum-requirement-v1+xml" ->
                    new RequirementV1(selected).print(new MediaXml("requirement")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Creates a curriculum requirement.
     *
     * @param current Curriculum ID
     * @param parameters Requirement input parameters
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Response with the negotiated representation or redirect
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.federal-curriculum-requirement-v1+json",
            "application/vnd.surok.federal-curriculum-requirement-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable("curriculum") final long current,
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        return RequirementsHttp.result(
            new AcceptedHttp(request, "federal-curriculum-requirement-v1").type(),
            this.operations.operation("Requirements.create").permission(actor)
                .permit(new RequirementsPostgres(this.ctx, current)).create(
                    new RequirementInputForm(parameters.toSingleValueMap())
                ),
            HttpStatus.CREATED, current
        );
    }

    /**
     * Creates either requirement kind from versioned API fields.
     *
     * @param current Curriculum identity
     * @param fields Requirement fields
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Created requirement
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = "application/vnd.surok.federal-curriculum-requirement-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.federal-curriculum-requirement-v1+json",
            "application/vnd.surok.federal-curriculum-requirement-v1+xml"
        }
    )
    public ResponseEntity<?> add(
        @PathVariable("curriculum") final long current,
        @RequestBody final Map<String, String> fields,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        return RequirementsHttp.result(
            new AcceptedHttp(request, "federal-curriculum-requirement-v1").type(),
            this.operations.operation("Requirements.create").permission(actor)
                .permit(new RequirementsPostgres(this.ctx, current))
                .create(new RequirementInputHttp(fields)),
            HttpStatus.CREATED, current
        );
    }

    /**
     * Replaces the fields of an existing requirement without changing its kind.
     *
     * @param current Curriculum identity
     * @param requirement Requirement identity
     * @param fields Requirement fields
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Updated requirement
     * @throws Exception If revision fails
     */
    @PutMapping(
        value = "/{requirement}",
        consumes = "application/vnd.surok.federal-curriculum-requirement-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.federal-curriculum-requirement-v1+json",
            "application/vnd.surok.federal-curriculum-requirement-v1+xml"
        }
    )
    public ResponseEntity<?> update(
        @PathVariable("curriculum") final long current,
        @PathVariable final long requirement,
        @RequestBody final Map<String, String> fields,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        return RequirementsHttp.result(
            new AcceptedHttp(request, "federal-curriculum-requirement-v1").type(),
            this.operations.operation("Requirements.revise").permission(actor)
                .permit(new RequirementsPostgres(this.ctx, current)).revise(
                    requirement, new RequirementInputHttp(fields)
                ),
            HttpStatus.OK, current
        );
    }

    /**
     * Removes a curriculum requirement.
     *
     * @param current Curriculum ID
     * @param requirement Requirement ID
     * @param request HTTP request
     * @param actor Authenticated user
     * @return Empty response
     * @throws Exception If removal fails
     */
    @DeleteMapping("/{requirement}")
    public ResponseEntity<Void> remove(
        @PathVariable("curriculum") final long current,
        @PathVariable final long requirement,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        new AcceptedHttp(request, "federal-curriculum-requirement-v1").type();
        this.operations.operation("Requirements.remove").permission(actor)
            .permit(new RequirementsPostgres(this.ctx, current)).remove(requirement);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<?> result(
        final MediaType type,
        final Requirement selected,
        final HttpStatus status,
        final long current
    ) throws Exception {
        final String base = String.format("/federal/curriculums/%d/requirements", current);
        final ResponseEntity.BodyBuilder response = ResponseEntity.status(status)
            .contentType(new MediaType(type, StandardCharsets.UTF_8));
        if (HttpStatus.CREATED.equals(status)) {
            response.location(URI.create(String.format("%s/%d", base, selected.uid())));
        }
        return switch (type.toString()) {
            case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(base)).build();
            case "application/vnd.surok.federal-curriculum-requirement-v1+json" ->
                response.body(new RequirementV1(selected).print(new MediaJson()).print());
            case "application/vnd.surok.federal-curriculum-requirement-v1+xml" ->
                response.body(
                    new RequirementV1(selected).print(new MediaXml("requirement")).print()
                );
            case null, default -> throw new ResponseStatusException(
                HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
            );
        };
    }
}
