/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building;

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
import com.eshabakhov.surok.school.building.input.BuildingInput;
import com.eshabakhov.surok.school.building.input.BuildingInputException;
import com.eshabakhov.surok.school.building.input.BuildingInputHttp;
import com.eshabakhov.surok.security.CsrfToken;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.jooq.DSLContext;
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
 * Unified building HTTP resource; Accept selects HTML or versioned JSON/XML.
 * For example, request application/vnd.surok.buildings.v1+json for the collection.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (1000 lines)
 * @checkstyle ParameterNumberCheck (1000 lines)
 */
@RestController
@RequestMapping("/schools/{school}/buildings")
public class BuildingsHttp {

    /** JSON representation of the building collection. */
    private static final String JSON = "application/vnd.surok.buildings.v1+json";

    /** XML representation of the building collection. */
    private static final String XML = "application/vnd.surok.buildings.v1+xml";

    /** HTML representation containing only the building results. */
    private static final String FRAGMENT = "text/vnd.surok.buildings-fragment+html";

    /** Database context. */
    private final DSLContext ctx;

    /**
     * New resource using the acting user's operation catalog.
     *
     * @param ctx Database context
     */
    public BuildingsHttp(final DSLContext ctx) {
        this.ctx = ctx;
    }

    /**
     * Shows a collection or its results fragment.
     *
     * @param school School identifier
     * @param filters Filtering
     * @param page Pagination
     * @param sorts Sorting
     * @param request HTTP request
     * @param user Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        produces = {
            MediaType.TEXT_HTML_VALUE, BuildingsHttp.JSON, BuildingsHttp.XML, BuildingsHttp.FRAGMENT
        }
    )
    public ResponseEntity<?> selection(
        @PathVariable final long school,
        final Filters filters,
        final Page page,
        final Sorts sorts,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(
            request,
            List.of(
                MediaType.TEXT_HTML,
                MediaType.valueOf(BuildingsHttp.JSON),
                MediaType.valueOf(BuildingsHttp.XML),
                MediaType.valueOf(BuildingsHttp.FRAGMENT)
            )
        ).type();
        final School sch = user.permit("Buildings.selection", new SchoolPostgres(this.ctx, school))
            .schools().school(school);
        final Set<Filter> requested = new LinkedHashSet<>(filters.filters());
        requested.addAll(
            Stream.of("name", "name_ct")
                .filter(name -> request.getParameter(name) != null)
                .map(name -> new FilterRequest(name, request.getParameter(name))).toList()
        );
        final Filters applied = new FiltersRequest(requested);
        final Buildings selected = sch.buildings().selection(applied, page, sorts);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE, BuildingsHttp.FRAGMENT -> {
                        final String view;
                        if (MediaType.TEXT_HTML.equals(type)) {
                            view = "list";
                        } else {
                            view = "list-fragment";
                        }
                        yield new SurokWeb(
                            user,
                            new CsrfToken(request)
                        ).print(
                            new MediaXslt(
                                new MediaXml("surok").attribute("path", request.getRequestURI()),
                                new XsltClasspath("xslt/buildings.xsl", view)
                            )
                        ).with("school", sch).with("navigation", sch.schedules())
                            .with("error", request.getParameter("error") != null).with(
                                "filters", applied
                            ).with("sorts", sorts).with("buildings", selected).print();
                    }
                    case BuildingsHttp.JSON -> selected.print(new MediaJson()).print();
                    case BuildingsHttp.XML -> selected.print(new MediaXml("buildings")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Shows the browser form for creating a building.
     *
     * @param school School identifier
     * @param request HTTP request
     * @param user Acting user
     * @return HTML creation form
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(value = "/create", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> form(
        @PathVariable final long school, final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, List.of(MediaType.TEXT_HTML)).type();
        final UserAccount actor = user.permit(
            "Buildings.form", new SchoolPostgres(this.ctx, school)
        );
        final School selected = actor.schools().school(school);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            new SurokWeb(
                actor,
                new CsrfToken(request)
            ).print(
                new MediaXslt(
                    new MediaXml("surok").attribute("path", request.getRequestURI()),
                    new XsltClasspath("xslt/buildings.xsl", "create")
                )
            ).with("school", selected).with("navigation", selected.schedules())
                .with("building", new BuildingDraft(new BuildingInput()))
                .with("error", request.getParameter("error") != null).print()
        );
    }

    /**
     * Shows one building or its editing form.
     *
     * @param school School identifier
     * @param building Entity identifier
     * @param request HTTP request
     * @param user Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        value = {"/{building}", "/{building}/edit"},
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.building-v1+json",
            "application/vnd.surok.building-v1+xml"
        }
    )
    public ResponseEntity<?> building(
        @PathVariable final long school,
        @PathVariable final long building,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "building-v1").type();
        final String operation;
        final String view;
        if (request.getRequestURI().endsWith("/edit")) {
            operation = "Buildings.edit";
            view = "edit";
        } else {
            operation = "Buildings.building";
            view = "details";
        }
        final School sch = user.permit(operation, new SchoolPostgres(this.ctx, school))
            .schools().school(school);
        final Building selected = sch.buildings().building(building);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> new SurokWeb(
                    user,
                    new CsrfToken(request)
                ).print(
                    new MediaXslt(
                        new MediaXml("surok").attribute("path", request.getRequestURI()),
                        new XsltClasspath("xslt/buildings.xsl", view)
                    )
                ).with("school", sch).with("navigation", sch.schedules())
                    .with("error", request.getParameter("error") != null)
                    .with("building", selected).print();
                case "application/vnd.surok.building-v1+json" ->
                    new BuildingV1(selected).print(new MediaJson()).print();
                case "application/vnd.surok.building-v1+xml" ->
                    new BuildingV1(selected).print(new MediaXml("building")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Creates a building from form fields.
     *
     * @param school School identifier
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
            "application/vnd.surok.building-v1+json",
            "application/vnd.surok.building-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @RequestParam final MultiValueMap<String, String> parameters,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "building-v1").type();
        final School target = user.permit("Buildings.create", new SchoolPostgres(this.ctx, school))
            .schools().school(school);
        final String base = String.format("/schools/%d/buildings", school);
        ResponseEntity<?> response;
        try {
            final Building selected = target.buildings().create(new BuildingInputHttp(parameters));
            response = switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(base)).build();
                case "application/vnd.surok.building-v1+json" ->
                    ResponseEntity.status(HttpStatus.CREATED)
                        .location(URI.create(String.format("%s/%d", base, selected.uid())))
                        .contentType(new MediaType(type, StandardCharsets.UTF_8))
                        .body(new BuildingV1(selected).print(new MediaJson()).print());
                case "application/vnd.surok.building-v1+xml" ->
                    ResponseEntity.status(HttpStatus.CREATED)
                        .location(URI.create(String.format("%s/%d", base, selected.uid())))
                        .contentType(new MediaType(type, StandardCharsets.UTF_8))
                        .body(new BuildingV1(selected).print(new MediaXml("building")).print());
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            };
        } catch (final BuildingInputException exception) {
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
     * Creates a building from a JSON document.
     *
     * @param school School identifier
     * @param json Input document
     * @param request HTTP request
     * @param user Acting user
     * @return Created representation
     * @throws Exception If creation fails
     */
    @PostMapping(
        consumes = "application/vnd.surok.building-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.building-v1+json",
            "application/vnd.surok.building-v1+xml"
        }
    )
    public ResponseEntity<?> create(
        @PathVariable final long school,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "building-v1").type();
        final String base = String.format("/schools/%d/buildings", school);
        final Building selected = user.permit(
            "Buildings.create", new SchoolPostgres(this.ctx, school)
        ).schools().school(school).buildings().create(new BuildingInputHttp(json));
        return switch (type.toString()) {
            case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(base)).build();
            case "application/vnd.surok.building-v1+json" ->
                ResponseEntity.status(HttpStatus.CREATED)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new BuildingV1(selected).print(new MediaJson()).print());
            case "application/vnd.surok.building-v1+xml" ->
                ResponseEntity.status(HttpStatus.CREATED)
                    .location(URI.create(String.format("%s/%d", base, selected.uid())))
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new BuildingV1(selected).print(new MediaXml("building")).print());
            case null, default -> throw new ResponseStatusException(
                HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
            );
        };
    }

    /**
     * Revises a building from a JSON document.
     *
     * @param school School identifier
     * @param building Entity identifier
     * @param json Input document
     * @param request HTTP request
     * @param user Acting user
     * @return Revised representation or redirect
     * @throws Exception If revision fails
     */
    @PutMapping(
        value = "/{building}",
        consumes = "application/vnd.surok.building-v1+json",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.building-v1+json",
            "application/vnd.surok.building-v1+xml"
        }
    )
    public ResponseEntity<?> revise(
        @PathVariable final long school,
        @PathVariable final long building,
        @RequestBody final JsonNode json,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "building-v1").type();
        final Building revised = user.permit(
            "Building.revise", new SchoolPostgres(this.ctx, school)
        ).schools().school(school).buildings().revise(building, new BuildingInputHttp(json));
        final URI location = URI.create(
            String.format("/schools/%d/buildings/%d", school, revised.uid())
        );
        return switch (type.toString()) {
            case MediaType.TEXT_HTML_VALUE -> ResponseEntity.status(HttpStatus.FOUND)
                .location(location).build();
            case "application/vnd.surok.building-v1+json" ->
                ResponseEntity.ok().location(location)
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new BuildingV1(revised).print(new MediaJson()).print());
            case "application/vnd.surok.building-v1+xml" ->
                ResponseEntity.ok().location(location)
                    .contentType(new MediaType(type, StandardCharsets.UTF_8))
                    .body(new BuildingV1(revised).print(new MediaXml("building")).print());
            case null, default -> throw new ResponseStatusException(
                HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
            );
        };
    }

    /**
     * Removes a building.
     *
     * @param school School identifier
     * @param building Entity identifier
     * @param user Acting user
     * @return Empty response
     * @throws Exception If removal fails
     */
    @DeleteMapping("/{building}")
    public ResponseEntity<Void> remove(
        @PathVariable final long school,
        @PathVariable final long building,
        @AuthenticationPrincipal final UserAccount user
    ) throws Exception {
        user.permit("Buildings.remove", new SchoolPostgres(this.ctx, school))
            .schools().school(school).buildings().remove(building);
        return ResponseEntity.noContent().build();
    }
}
