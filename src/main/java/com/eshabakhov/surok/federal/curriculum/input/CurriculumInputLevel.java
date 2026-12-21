/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.curriculum.Curriculum;
import com.eshabakhov.surok.federal.curriculum.CurriculumInput;

/**
 * Federal curriculum input with an education level.
 *
 * @since 0.0.1
 */
public final class CurriculumInputLevel implements CurriculumInput {

    /** Origin input. */
    private final CurriculumInput origin;

    /** Education level. */
    private final String level;

    /**
     * New education-level input.
     *
     * @param origin Origin input
     * @param level Education level
     */
    public CurriculumInputLevel(final CurriculumInput origin, final String level) {
        this.origin = origin;
        this.level = level;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        if (this.level == null || this.level.isBlank()) {
            throw new CurriculumInputException(
                "Curriculum education level is required"
            );
        }
        try {
            return this.origin.print(media).with(
                "level",
                Curriculum.Level.valueOf(this.level.trim()).name()
            );
        } catch (final IllegalArgumentException exception) {
            throw new CurriculumInputException(
                String.format(
                    "Unsupported curriculum education level `%s`",
                    this.level
                ),
                exception
            );
        }
    }
}
