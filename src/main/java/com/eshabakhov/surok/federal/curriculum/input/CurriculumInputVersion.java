/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.curriculum.CurriculumInput;

/**
 * Federal curriculum input with a version.
 *
 * @since 0.0.1
 */
public final class CurriculumInputVersion implements CurriculumInput {

    /** Origin input. */
    private final CurriculumInput origin;

    /** Curriculum version. */
    private final String version;

    /**
     * New version input.
     *
     * @param origin Origin input
     * @param version Curriculum version
     */
    public CurriculumInputVersion(
        final CurriculumInput origin,
        final String version
    ) {
        this.origin = origin;
        this.version = version;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        if (this.version == null || this.version.isBlank()) {
            throw new CurriculumInputException(
                "Curriculum version is required"
            );
        }
        return this.origin.print(media).with(
            "version", this.version.trim()
        );
    }
}
