/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.input;

import com.eshabakhov.surok.Media;

/**
 * Empty school input.
 *
 * @since 0.0.1
 */
public final class SchoolInput implements com.eshabakhov.surok.school.SchoolInput {

    /** New empty input. */
    public SchoolInput() {
        // Intentionally empty.
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media;
    }
}
