/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.school.building.BuildingInput;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.MultiValueMap;

/**
 * HTTP input for building, for example {@code new BuildingInputHttp(parameters)}.
 *
 * @since 0.0.1
 */
public final class BuildingInputHttp implements BuildingInput {

    /** Composed input. */
    private final BuildingInput origin;

    /**
     * New form input.
     *
     * @param parameters Form fields
     */
    public BuildingInputHttp(final MultiValueMap<String, String> parameters) {
        this(new BuildingInputName(
            new com.eshabakhov.surok.school.building.input.BuildingInput(),
            parameters.getFirst("name")
        ));
    }

    /**
     * New JSON input.
     *
     * @param json Request document
     */
    public BuildingInputHttp(final JsonNode json) {
        this(new BuildingInputName(
            new com.eshabakhov.surok.school.building.input.BuildingInput(),
            json.path("name").asText(null)
        ));
    }

    /**
     * New composed HTTP input.
     *
     * @param origin Validated input
     */
    private BuildingInputHttp(final BuildingInput origin) {
        this.origin = origin;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }
}
