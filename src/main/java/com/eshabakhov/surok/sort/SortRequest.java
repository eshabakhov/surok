/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.sort;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Sort;
import lombok.EqualsAndHashCode;

/**
 * Request sorting parameter.
 *
 * @since 0.0.1
 */
@EqualsAndHashCode
public final class SortRequest implements Sort {

    /**
     * Sorting field name.
     */
    private final String field;

    /**
     * Sorting direction.
     */
    private final Direction way;

    /**
     * Ctor.
     *
     * @param field Sorting field name
     * @param way Sorting direction
     * @since 0.0.1
     */
    public SortRequest(final String field, final Direction way) {
        this.field = field;
        this.way = way;
    }

    @Override
    public String name() {
        return this.field;
    }

    @Override
    public Direction direction() {
        return this.way;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.with("name", this.name()).with("direction", this.direction().name());
    }
}
