/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.input;

import com.eshabakhov.surok.Media;

/**
 * Empty federal curriculum requirement input.
 *
 * @since 0.0.1
 */
public final class RequirementInput
    implements com.eshabakhov.surok.federal.curriculum.requirement.RequirementInput {

    /**
     * New empty input.
     */
    public RequirementInput() {
        // Intentionally empty.
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media;
    }
}
