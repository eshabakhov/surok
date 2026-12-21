/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.filter;

import org.jooq.Condition;
import org.jooq.impl.DSL;

/**
 * Filter that accepts all items.
 *
 * @since 0.0.1
 */
public final class FilterConditionalTrue implements FilterConditional {

    /**
     * New filter.
     *
     * @since 0.0.1
     */
    public FilterConditionalTrue() {
        // Intentionally empty.
    }

    @Override
    public Condition condition() {
        return DSL.trueCondition();
    }
}
