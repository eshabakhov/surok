/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schoolclass.input;

import com.eshabakhov.surok.Media;

/**
 * Empty school class input.
 *
 * @since 0.0.1
 */
public final class SchoolClassInput
    implements com.eshabakhov.surok.school.schoolclass.SchoolClassInput {

    /**
     * New empty input.
     */
    public SchoolClassInput() {
        // Intentionally empty.
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media;
    }
}
