/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.subject.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.subject.SubjectInput;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.MultiValueMap;

/**
 * HTTP input for subject, for example {@code new SubjectInputHttp(parameters)}.
 *
 * @since 0.0.1
 */
public final class SubjectInputHttp implements SubjectInput {

    /** Composed input. */
    private final SubjectInput origin;

    /**
     * New form input.
     *
     * @param parameters Form fields
     */
    public SubjectInputHttp(final MultiValueMap<String, String> parameters) {
        this(new SubjectInputName(
            new com.eshabakhov.surok.federal.subject.input.SubjectInput(),
            parameters.getFirst("name")
        ));
    }

    /**
     * New JSON input.
     *
     * @param json Request document
     */
    public SubjectInputHttp(final JsonNode json) {
        this(new SubjectInputName(
            new com.eshabakhov.surok.federal.subject.input.SubjectInput(),
            json.path("name").asText(null)
        ));
    }

    /**
     * New composed HTTP input.
     *
     * @param origin Validated input
     */
    private SubjectInputHttp(final SubjectInput origin) {
        this.origin = origin;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }
}
