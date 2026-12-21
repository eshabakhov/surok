/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.filter;

import org.jooq.Condition;

/**
 * Filter that can be transformed to a JOOQ condition.
 *
 * @since 0.0.1
 */
@FunctionalInterface
public interface FilterConditional {

    /**
     * Builds condition for filtering.
     *
     * @return JOOQ condition
     */
    Condition condition();
}
