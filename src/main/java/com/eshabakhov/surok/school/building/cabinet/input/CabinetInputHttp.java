/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.cabinet.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.school.building.cabinet.CabinetInput;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.MultiValueMap;

/**
 * HTTP input for cabinet, for example {@code new CabinetInputHttp(parameters)}.
 *
 * @since 0.0.1
 */
public final class CabinetInputHttp implements CabinetInput {

    /** Composed input. */
    private final CabinetInput origin;

    /**
     * New form input.
     *
     * @param parameters Form fields
     */
    public CabinetInputHttp(final MultiValueMap<String, String> parameters) {
        this(new CabinetInputName(
            new com.eshabakhov.surok.school.building.cabinet.input.CabinetInput(),
            parameters.getFirst("name")
        ));
    }

    /**
     * New JSON input.
     *
     * @param json Request document
     */
    public CabinetInputHttp(final JsonNode json) {
        this(new CabinetInputName(
            new com.eshabakhov.surok.school.building.cabinet.input.CabinetInput(),
            json.path("name").asText(null)
        ));
    }

    /**
     * New composed HTTP input.
     *
     * @param origin Validated input
     */
    private CabinetInputHttp(final CabinetInput origin) {
        this.origin = origin;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }
}
