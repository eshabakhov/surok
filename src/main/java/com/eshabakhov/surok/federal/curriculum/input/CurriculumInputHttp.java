/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.curriculum.CurriculumInput;
import java.util.Map;
import org.springframework.util.MultiValueMap;

/**
 * Federal curriculum input read from HTTP request parameters.
 *
 * @since 0.0.1
 */
public final class CurriculumInputHttp implements CurriculumInput {

    /** HTTP request parameters. */
    private final Map<String, String> parameters;

    /**
     * New HTTP curriculum input.
     *
     * @param parameters HTTP request parameters
     */
    public CurriculumInputHttp(final MultiValueMap<String, String> parameters) {
        this(parameters.toSingleValueMap());
    }

    /**
     * New input from a versioned JSON document.
     *
     * @param parameters Curriculum fields
     */
    public CurriculumInputHttp(final Map<String, String> parameters) {
        this.parameters = parameters;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return new CurriculumInputDescription(
            new CurriculumInputYear(
                new CurriculumInputVersion(
                    new CurriculumInputWeek(
                        new CurriculumInputLevel(
                            new CurriculumInputTitle(
                                new com.eshabakhov.surok.federal.curriculum.input.CurriculumInput(),
                                this.parameters.get("title")
                            ),
                            this.parameters.get("level")
                        ),
                        this.parameters.get("week")
                    ),
                    this.parameters.get("version")
                ),
                this.parameters.get("year")
            ),
            this.parameters.get("description")
        ).print(media);
    }
}
