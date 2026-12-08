/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.cabinet;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.filter.FilterRequest;
import com.eshabakhov.surok.filter.FiltersRequest;
import com.eshabakhov.surok.media.AcHttp;
import com.eshabakhov.surok.media.MdJson;
import com.eshabakhov.surok.media.MdXml;
import com.eshabakhov.surok.media.MdXslt;
import com.eshabakhov.surok.media.SrWeb;
import com.eshabakhov.surok.media.XsClasspath;
import com.eshabakhov.surok.school.SlPostgres;
import com.eshabakhov.surok.school.building.Building;
import com.eshabakhov.surok.school.building.cabinet.input.CabinetInputException;
import com.eshabakhov.surok.school.building.cabinet.input.CbInput;
import com.eshabakhov.surok.school.building.cabinet.input.CbInputHttp;
import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.security.OaYaml;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.user.UrAcBrief;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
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
 * Unified cabinet HTTP resource; Accept selects HTML or versioned JSON/XML.
 * For example, request application/vnd.surok.cabinets.v1+json for the collection.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (1000 lines)
 * @checkstyle ParameterNumberCheck (1000 lines)
 */
@RestController
@RequestMapping("/schools/{school}/buildings/{building}/cabinets")
public class CbsHttp {

    /** JSON representation of the cabinet collection. */
    private static final String JSON = "application/vnd.surok.cabinets.v1+json";

    /** XML representation of the cabinet collection. */
    private static final String XML = "application/vnd.surok.cabinets.v1+xml";

    /** HTML representation containing only the cabinet results. */
    private static final String FRAGMENT = "text/vnd.surok.cabinets-fragment+html";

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
    public CbsHttp(final DSLContext ctx) throws IOException {
        this(ctx, new OaYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public CbsHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Shows a collection or its results fragment.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param filters Filtering
     * @param page Pagination
     * @param sorts Sorting
     * @param request HTTP request
     * @param user Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(produces = {MediaType.TEXT_HTML_VALUE, CbsHttp.JSON, CbsHttp.XML, CbsHttp.FRAGMENT})
    public ResponseEntity<?> selection(
        @PathVariable final long school,
        @PathVariable final long building,
        final Filters filters,
        final Page page,
        final Sorts sorts,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(
            request,
            List.of(
                MediaType.TEXT_HTML,
                MediaType.valueOf(CbsHttp.JSON),
                MediaType.valueOf(CbsHttp.XML),
                MediaType.valueOf(CbsHttp.FRAGMENT)
            )
        ).type();
        final School sch = this.operations.operation("Cabinets.selection")
            .permission(user, new SlPostgres(this.ctx, school)).permit(user)
            .schools().school(school);
        final Building build = sch.buildings().building(building);
        final Filters applied = new FiltersRequest(
            Stream.concat(
                filters.filters().stream(), Stream.of("name", "name_ct")
                    .filter(name -> request.getParameter(name) != null)
                    .map(name -> new FilterRequest(name, request.getParameter(name)))
            ).collect(Collectors.toCollection(LinkedHashSet::new))
        );
        final Cabinets selected = build.cabinets().selection(
            applied, page, sorts
        );
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE, CbsHttp.FRAGMENT -> {
                        final String view;
                        if (MediaType.TEXT_HTML.equals(type)) {
                            view = "list";
                        } else {
                            view = "list-fragment";
                        }
                        yield new SrWeb(
                            new UrAcBrief(user),
                            new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
                        ).print(
                            new MdXslt(
                                new MdXml("surok").attribute("path", request.getRequestURI()),
                                new XsClasspath("xslt/cabinets.xsl", view)
                            )
                        ).with("school", sch).with("navigation", sch.schedules()).with(
                            "error", request.getParameter("error") != null
                        ).with("building", build).with(
                            "cabinets", new CbsWeb(selected, applied, sorts)
                        ).print();
                    }
                    case CbsHttp.JSON -> selected.print(new MdJson()).print();
                    case CbsHttp.XML -> selected.print(new MdXml("cabinets")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Shows the browser form for creating a cabinet.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param request HTTP request
     * @param user Acting user
     * @return HTML creation form
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(value = "/create", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> form(
        @PathVariable final long school, @PathVariable final long building,
        final HttpServletRequest request, @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(request, List.of(MediaType.TEXT_HTML)).type();
        final School sch = this.operations.operation("Cabinets.form")
            .permission(user, new SlPostgres(this.ctx, school)).permit(user)
            .schools().school(school);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            new SrWeb(
                new UrAcBrief(user),
                new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
            ).print(
                new MdXslt(
                    new MdXml("surok").attribute("path", request.getRequestURI()),
                    new XsClasspath("xslt/cabinets.xsl", "create")
                )
            ).with("school", sch).with("navigation", sch.schedules()).with(
                "error", request.getParameter("error") != null
            ).with("building", sch.buildings().building(building)).with(
                "cabinet", new CbDraft(new CbInput())
            ).print()
        );
    }

    /**
     * Shows one cabinet or its editing form.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param cabinet Entity identifier
     * @param request HTTP request
     * @param user Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        value = {"/{cabinet}", "/{cabinet}/edit"},
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.cabinet-v1+json",
            "application/vnd.surok.cabinet-v1+xml"
        }
    )
    public ResponseEntity<?> cabinet(
        @PathVariable final long school,
        @PathVariable final long building,
        @PathVariable final long cabinet,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(request, "cabinet-v1").type();
        final String operation;
        if (request.getRequestURI().endsWith("/edit")) {
            operation = "Cabinets.edit";
        } else {
            operation = "Cabinets.cabinet";
        }
        final School sch = this.operations.operation(operation)
            .permission(user, new SlPostgres(this.ctx, school)).permit(user)
            .schools().school(school);
        final Building build = sch.buildings().building(building);
        final Cabinet selected = build.cabinets().cabinet(cabinet);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> {
                    final String view;
                    if (request.getRequestURI().endsWith("/edit")) {
                        view = "edit";
                    } else {
                        view = "details";
                    }
                    yield new SrWeb(
                        new UrAcBrief(user),
                        new CsToken((CsrfToken) request.getAttribute(CsrfToken.class.getName()))
                    ).print(
                        new MdXslt(
                            new MdXml("surok").attribute("path", request.getRequestURI()),
                            new XsClasspath("xslt/cabinets.xsl", view)
                        )
                    ).with("school", sch).with("navigation", sch.schedules()).with(
                        "error", request.getParameter("error") != null
                    ).with("building", build).with(
                        "cabinet", selected
                    ).print();
                }
                case "application/vnd.surok.cabinet-v1+json" ->
                    new CbV1(selected).print(new MdJson()).print();
                case "application/vnd.surok.cabinet-v1+xml" ->
                    new CbV1(selected).print(new MdXml("cabinet")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Creates a cabinet from form fields.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param parameters Form fields
     * @param request HTTP request
     * @param user Acting user
     * @return Created representation or redirect
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.cabinet-v1+json",
            "application/vnd.surok.cabinet-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @PathVariable final long building,
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(request, "cabinet-v1").type();
        final School target = this.operations.operation("Cabinets.create")
            .permission(user, new SlPostgres(this.ctx, school)).permit(user)
            .schools().school(school);
        final String base = String.format("/schools/%d/buildings/%d/cabinets", school, building);
        ResponseEntity<?> response;
        try {
            response = CbsHttp.result(
                type, target.buildings().building(building).cabinets()
                    .create(new CbInputHttp(parameters)), HttpStatus.CREATED, base, base
            );
        } catch (final CabinetInputException exception) {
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
     * Creates a cabinet from a JSON document.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param json Input document
     * @param request HTTP request
     * @param user Acting user
     * @return Created representation
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = "application/vnd.surok.cabinet-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.cabinet-v1+json",
            "application/vnd.surok.cabinet-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @PathVariable final long building,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(request, "cabinet-v1").type();
        final String base = String.format("/schools/%d/buildings/%d/cabinets", school, building);
        return CbsHttp.result(
            type, this.operations.operation("Cabinets.create")
                .permission(user, new SlPostgres(this.ctx, school)).permit(user)
                .schools().school(school).buildings().building(building).cabinets()
                .create(new CbInputHttp(json)), HttpStatus.CREATED, base, base
        );
    }

    /**
     * Revises a cabinet from a JSON document.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param cabinet Entity identifier
     * @param json Input document
     * @param request HTTP request
     * @param user Acting user
     * @return Revised representation or redirect
     * @throws Exception If revision fails
     */
    @PutMapping(
        value = "/{cabinet}",
        consumes = "application/vnd.surok.cabinet-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.cabinet-v1+json",
            "application/vnd.surok.cabinet-v1+xml"
        }
    )
    public ResponseEntity<?> revise(
        @PathVariable final long school,
        @PathVariable final long building,
        @PathVariable final long cabinet,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        final MediaType type = new AcHttp(request, "cabinet-v1").type();
        final Cabinet revised = this.operations.operation("Cabinets.revise")
            .permission(user, new SlPostgres(this.ctx, school)).permit(user)
            .schools().school(school).buildings().building(building).cabinets()
            .revise(cabinet, new CbInputHttp(json));
        return CbsHttp.result(
            type, revised, HttpStatus.OK,
            String.format("/schools/%d/buildings/%d/cabinets", school, building),
            String.format("/schools/%d/buildings/%d/cabinets/%d", school, building, revised.uid())
        );
    }

    /**
     * Removes a cabinet.
     *
     * @param school School identifier
     * @param building Building identifier
     * @param cabinet Entity identifier
     * @param user Acting user
     * @return Empty response
     * @throws Exception If removal fails
     */
    @DeleteMapping("/{cabinet}")
    public ResponseEntity<Void> remove(
        @PathVariable final long school,
        @PathVariable final long building,
        @PathVariable final long cabinet,
        @AuthenticationPrincipal final UrAccount user
    ) throws Exception {
        this.operations.operation("Cabinets.remove")
            .permission(user, new SlPostgres(this.ctx, school)).permit(user).schools()
            .school(school).buildings().building(building).cabinets().remove(cabinet);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<?> result(
        final MediaType type,
        final Cabinet selected,
        final HttpStatus status,
        final String base,
        final String redirect
    ) throws Exception {
        return switch (type.toString()) {
            case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(redirect)).build();
            case "application/vnd.surok.cabinet-v1+json" ->
                ResponseEntity.status(status)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new CbV1(selected).print(new MdJson()).print());
            case "application/vnd.surok.cabinet-v1+xml" ->
                ResponseEntity.status(status)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new CbV1(selected).print(new MdXml("cabinet")).print());
            case null, default -> throw new ResponseStatusException(
                HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
            );
        };
    }
}
