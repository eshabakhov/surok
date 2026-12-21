/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.cabinet.input;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.school.building.cabinet.CabinetInput;

/**
 * Building cabinet input with a name.
 *
 * @since 0.0.1
 */
public final class CabinetInputName implements CabinetInput {

    /** Origin input. */
    private final CabinetInput origin;

    /** Cabinet name. */
    private final String name;

    /**
     * New name input.
     *
     * @param origin Origin input
     * @param name Cabinet name
     */
    public CabinetInputName(final CabinetInput origin, final String name) {
        this.origin = origin;
        this.name = name;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        if (this.name == null || this.name.isBlank()) {
            throw new CabinetInputException(
                "Cabinet name is required"
            );
        }
        return this.origin.print(media).with("name", this.name.trim());
    }
}
