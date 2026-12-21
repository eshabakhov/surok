/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.cabinet.input;

import com.eshabakhov.surok.Media;

/**
 * Empty building cabinet input.
 *
 * @since 0.0.1
 */
public final class CabinetInput
    implements com.eshabakhov.surok.school.building.cabinet.CabinetInput {

    /**
     * New empty input.
     */
    public CabinetInput() {
        // Intentionally empty.
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media;
    }
}
