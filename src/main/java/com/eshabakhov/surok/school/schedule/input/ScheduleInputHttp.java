/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.school.schedule.ScheduleInput;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.MultiValueMap;

/**
 * HTTP input for schedule, for example {@code new ScheduleInputHttp(parameters)}.
 *
 * @since 0.0.1
 */
public final class ScheduleInputHttp implements ScheduleInput {

    /** Composed input. */
    private final ScheduleInput origin;

    /**
     * New form input.
     *
     * @param parameters Form fields
     */
    public ScheduleInputHttp(final MultiValueMap<String, String> parameters) {
        this(new ScheduleInputName(
            new com.eshabakhov.surok.school.schedule.input.ScheduleInput(),
            parameters.getFirst("name")
        ));
    }

    /**
     * New JSON input.
     *
     * @param json Request document
     */
    public ScheduleInputHttp(final JsonNode json) {
        this(new ScheduleInputName(
            new com.eshabakhov.surok.school.schedule.input.ScheduleInput(),
            json.path("name").asText(null)
        ));
    }

    /**
     * New composed HTTP input.
     *
     * @param origin Validated input
     */
    private ScheduleInputHttp(final ScheduleInput origin) {
        this.origin = origin;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }
}
