/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.federal.curriculum.CurriculumsOffered;
import com.eshabakhov.surok.federal.curriculum.CurriculumsPostgres;
import com.eshabakhov.surok.federal.curriculum.LevelsLocalized;
import com.eshabakhov.surok.federal.curriculum.WeeksLocalized;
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
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * One planning draft resource per school schedule, without API route aliases.
 * For example, PUT replaces the draft and POST /application applies its load.
 * JSON input and JSON/XML output use application/vnd.surok.load-draft.v1 media types.
 *
 * @since 0.0.1
 * @checkstyle ClassFanOutComplexityCheck (12 lines)
 */
@RestController
@RequestMapping("/schools/{school}/schedules/{schedule}/loads/draft")
public class LoadDraftHttp {

    /** Shared operation declarations. */
    private final Operations operations;

    /** Database context. */
    private final DSLContext ctx;

    /** Supported draft representations in preference order. */
    private final MediaType[] types;

    /**
     * New resource with explicitly constructed YAML operations.
     *
     * @param ctx Database context
     * @throws IOException If the API description cannot be read
     */
    @Autowired
    public LoadDraftHttp(final DSLContext ctx) throws IOException {
        this(ctx, new OpenApiYaml().operations());
    }

    /**
     * New controller using the application operation catalog.
     *
     * @param ctx Database context
     * @param operations Shared operation declarations
     */
    public LoadDraftHttp(final DSLContext ctx, final Operations operations) {
        this.ctx = ctx;
        this.types = new MediaType[] {
            new MediaType("application", "vnd.surok.load-draft.v1+json"),
            new MediaType("application", "vnd.surok.load-draft.v1+xml"),
        };
        this.operations = operations;
    }

    /**
     * Read the plan, applicable classes, calculated hours, and additional allowance usage.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param request Incoming request
     * @param actor Acting user
     * @return Saved draft representation
     * @throws Exception If the resource cannot be read
     * @checkstyle ParameterNumberCheck (93 lines)
     */
    @GetMapping(
        value = {"", "/fragment"},
        produces = {
            "application/vnd.surok.load-draft.v1+json",
            "application/vnd.surok.load-draft.v1+xml",
            MediaType.TEXT_HTML_VALUE
        }
    )
    public ResponseEntity<String> read(
        @PathVariable("school") final long school,
        @PathVariable("schedule") final long schedule,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(
            request,
            List.of(this.types[0], this.types[1], MediaType.TEXT_HTML)
        ).type();
        final School source = this.operations.operation("LoadDraft.read")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school);
        final Schedule selected = source.schedules().schedule(schedule);
        final LoadDraft draft = selected.draft();
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case MediaType.TEXT_HTML_VALUE -> {
                        final String view;
                        if (request.getRequestURI().endsWith("/fragment")) {
                            view = "draft-fragment";
                        } else {
                            view = "page";
                        }
                        yield new LoadDraftWeb(draft).print(
                            new SurokWeb(
                                actor,
                                new CsrfToken(request)
                            ).print(
                                new MediaXslt(
                                    new MediaXml(
                                        "surok"
                                    ).attribute("path", request.getRequestURI()),
                                    new XsltClasspath("xslt/load-draft.xsl", view)
                                )
                            ).with(
                                "levels", new LevelsLocalized(request.getLocale())
                            ).with(
                                "weeks", new WeeksLocalized(request.getLocale())
                            ).with("school", source).with("navigation", source.schedules())
                                .with("schedule", selected)
                                .with("classes", source.schoolClasses())
                                .with("subjects", source.subjects()).with(
                                    "offers", new CurriculumsOffered(new CurriculumsPostgres(this.ctx))
                                ).attribute(
                                    "editable",
                                    this.operations.operation("LoadDraft.save")
                                        .permission(actor, source).allows()
                                )
                        ).print();
                    }
                    case "application/vnd.surok.load-draft.v1+json" ->
                        draft.print(new MediaJson()).print().toString();
                    case "application/vnd.surok.load-draft.v1+xml" ->
                        draft.print(new MediaXml("draft")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Replace the curriculum and grade additions without applying actual loads.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param request Incoming request
     * @param document Complete draft input
     * @param actor Acting user
     * @return Saved draft representation
     * @throws Exception If validation or persistence fails
     * @checkstyle ParameterNumberCheck (105 lines)
     */
    @PutMapping(
        consumes = "application/vnd.surok.load-draft.v1+json",
        produces = {
            "application/vnd.surok.load-draft.v1+json",
            "application/vnd.surok.load-draft.v1+xml"
        }
    )
    public ResponseEntity<String> save(
        @PathVariable("school") final long school,
        @PathVariable("schedule") final long schedule,
        final HttpServletRequest request,
        @RequestBody final JsonNode document,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, List.of(this.types)).type();
        final LoadDraft draft = this.operations.operation("LoadDraft.save")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).schedules().schedule(schedule).draft();
        HttpStatus status;
        try {
            draft.curriculum();
            status = HttpStatus.OK;
        } catch (final LoadDraftNotFoundException exception) {
            status = HttpStatus.CREATED;
        }
        draft.save(new LoadDraftInputJson(this.ctx, document));
        final ResponseEntity.BodyBuilder response = ResponseEntity.status(status)
            .contentType(new MediaType(type, StandardCharsets.UTF_8)).varyBy(HttpHeaders.ACCEPT);
        if (status == HttpStatus.CREATED) {
            response.header(
                HttpHeaders.LOCATION,
                String.format("/schools/%d/schedules/%d/loads/draft", school, schedule)
            );
        }
        return response.body(
            switch (type.toString()) {
                case "application/vnd.surok.load-draft.v1+json" ->
                    draft.print(new MediaJson()).print().toString();
                case "application/vnd.surok.load-draft.v1+xml" ->
                    draft.print(new MediaXml("draft")).print();
                case null, default -> throw new ResponseStatusException(
                    HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                );
            }
        );
    }

    /**
     * Switch the curriculum and clear grade additions when the plan changes.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param request Incoming request
     * @param document Replacement curriculum reference containing its id
     * @param actor Acting user
     * @return Recalculated draft representation
     * @throws Exception If switching fails
     * @checkstyle ParameterNumberCheck (214 lines)
     */
    @PutMapping(
        value = "/curriculum", consumes = "application/vnd.surok.load-draft.v1+json",
        produces = {
            "application/vnd.surok.load-draft.v1+json",
            "application/vnd.surok.load-draft.v1+xml"
        }
    )
    public ResponseEntity<String> revise(
        @PathVariable("school") final long school,
        @PathVariable("schedule") final long schedule,
        final HttpServletRequest request,
        @RequestBody final JsonNode document,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, List.of(this.types)).type();
        final LoadDraft draft = this.operations.operation("LoadDraft.revise")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).schedules().schedule(schedule).draft();
        draft.revise(new LoadDraftInputJson(this.ctx, document));
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case "application/vnd.surok.load-draft.v1+json" ->
                        draft.print(new MediaJson()).print().toString();
                    case "application/vnd.surok.load-draft.v1+xml" ->
                        draft.print(new MediaXml("draft")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }

    /**
     * Apply mandatory hours and saved grade additions after checking per-class allowances.
     *
     * @param school School identifier
     * @param schedule Schedule identifier
     * @param request Incoming request
     * @param actor Acting user
     * @return Draft with the updated actual loads
     * @throws Exception If applying the draft fails
     * @checkstyle ParameterNumberCheck (200 lines)
     */
    @PostMapping(
        value = "/application",
        produces = {
            "application/vnd.surok.load-draft.v1+json",
            "application/vnd.surok.load-draft.v1+xml"
        }
    )
    public ResponseEntity<String> apply(
        @PathVariable("school") final long school,
        @PathVariable("schedule") final long schedule,
        final HttpServletRequest request,
        @AuthenticationPrincipal final UserAccount actor
    ) throws Exception {
        final MediaType type = new AcceptedHttp(request, List.of(this.types)).type();
        final LoadDraft draft = this.operations.operation("LoadDraft.apply")
            .permission(actor, new SchoolPostgres(this.ctx, school)).permit(actor)
            .schools().school(school).schedules().schedule(schedule).draft();
        draft.apply();
        return ResponseEntity.ok().contentType(new MediaType(type, StandardCharsets.UTF_8))
            .varyBy(HttpHeaders.ACCEPT).body(
                switch (type.toString()) {
                    case "application/vnd.surok.load-draft.v1+json" ->
                        draft.print(new MediaJson()).print().toString();
                    case "application/vnd.surok.load-draft.v1+xml" ->
                        draft.print(new MediaXml("draft")).print();
                    case null, default -> throw new ResponseStatusException(
                        HttpStatus.NOT_ACCEPTABLE, "Unsupported Accept header"
                    );
                }
            );
    }
}
