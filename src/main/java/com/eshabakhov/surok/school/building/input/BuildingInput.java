/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.input;

import com.eshabakhov.surok.Media;

/**
 * Empty school building input.
 *
 * @since 0.0.1
 */
public final class BuildingInput implements com.eshabakhov.surok.school.building.BuildingInput {

    /**
     * New empty input.
     */
    public BuildingInput() {
        // Intentionally empty.
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media;
    }
}
