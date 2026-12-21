/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load;

import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.media.AcceptedHttp;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.media.MediaXslt;
import com.eshabakhov.surok.media.SurokWeb;
import com.eshabakhov.surok.media.XsltClasspath;
import com.eshabakhov.surok.school.SchoolPostgres;
import com.eshabakhov.surok.school.schedule.Schedule;
import com.eshabakhov.surok.security.CsrfToken;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read-only applied teaching loads; changes are submitted through the load draft.
 * For example, request application/vnd.surok.class-loads.v1+json for the collection.
 *
 * @since 0.0.1
 * @checkstyle ParameterNumberCheck (1000 lines)
 */
@RestController
@RequestMapping("/schools/{school}/schedules/{schedule}/loads")
public class ClassLoadsHttp {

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
    public ClassLoadsHttp(final DSLContext ctx) throws IOException {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public ClassLoadsHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.operations = operations;
    }

    /**
     * Shows a page of applied loads or its fragment.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param page Pagination
     * @param request HTTP request
     * @param actor Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        value = {"", "/", "/fragment"},
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.class-loads.v1+json",
            "application/vnd.surok.class-loads.v1+xml"
        }
    )
    public ResponseEntity<?> selection(
        @PathVariable final long school,
        @PathVariable final long schedule,
        final Page page,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "class-loads.v1").type();
        final School sch = this.operations.operation("ClassLoads.selection")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final Schedule sched = sch.schedules().schedule(schedule);
        final ClassLoads selected = sched.loads().selection(page);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> {
                    final String view;
                    if (request.getRequestURI().endsWith("/fragment")) {
                        view = "list-fragment";
                    } else {
                        view = "list";
                    }
                    yield new SurokWeb(
                        actor,
                        new CsrfToken(request)
                    ).print(
                        new MediaXslt(
                            new MediaXml("surok").attribute("path", request.getRequestURI()),
                            new XsltClasspath("xslt/class-loads.xsl", view)
                        )
                    ).with("school", sch).with("navigation", sch.schedules())
                        .with("schedule", sched).with("loads", selected).print();
                }
                case "application/vnd.surok.class-loads.v1+json" ->
                    selected.print(new MediaJson()).print();
                case "application/vnd.surok.class-loads.v1+xml" ->
                    selected.print(new MediaXml("loads")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Shows one applied teaching load.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param load Entity identifier
     * @param request HTTP request
     * @param actor Acting user
     * @return Negotiated representation
     * @throws Exception If lookup or printing fails
     */
    @GetMapping(
        value = "/{load:[0-9]+}",
        produces = {
            MediaType.TEXT_HTML_VALUE,
            "application/vnd.surok.class-load-v1+json",
            "application/vnd.surok.class-load-v1+xml"
        }
    )
    public ResponseEntity<?> load(
        @PathVariable final long school,
        @PathVariable final long schedule,
        @PathVariable final long load,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, "class-load-v1").type();
        final School sch = this.operations.operation("ClassLoads.load")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final Schedule sched = sch.schedules().schedule(schedule);
        final ClassLoads origin = sched.loads();
        final ClassLoad selected = origin.load(load);
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8)).body(
            switch (type.toString()) {
                case MediaType.TEXT_HTML_VALUE -> new SurokWeb(
                    actor,
                    new CsrfToken(request)
                ).print(
                    new MediaXslt(
                        new MediaXml("surok").attribute("path", request.getRequestURI()),
                        new XsltClasspath("xslt/class-loads.xsl", "details")
                    )
                ).with("school", sch).with("navigation", sch.schedules())
                    .with("schedule", sched)
                    .with("loads", new ClassLoadsSingle(origin, selected)).print();
                case "application/vnd.surok.class-load-v1+json" ->
                    new ClassLoadV1(selected).print(new MediaJson()).print();
                case "application/vnd.surok.class-load-v1+xml" ->
                    new ClassLoadV1(selected).print(new MediaXml("load")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }
}
