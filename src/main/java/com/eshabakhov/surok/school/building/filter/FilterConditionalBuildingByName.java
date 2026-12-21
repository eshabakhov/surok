/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.building.filter;

import com.eshabakhov.surok.filter.FilterConditional;
import com.eshabakhov.surok.sql.ClasspathSql;
import org.jooq.Condition;
import org.jooq.impl.DSL;

/**
 * School building name filter.
 *
 * @since 0.0.1
 */
public final class FilterConditionalBuildingByName implements FilterConditional {

    /**
     * Origin filter.
     */
    private final FilterConditional origin;

    /**
     * Name to search.
     */
    private final String name;

    /**
     * New name filter.
     *
     * @param origin Origin filter
     * @param name Name to search
     */
    public FilterConditionalBuildingByName(final FilterConditional origin, final String name) {
        this.origin = origin;
        this.name = name;
    }

    @Override
    public Condition condition() {
        Condition condition = this.origin.condition();
        if (this.name != null && !this.name.isBlank()) {
            condition = condition.and(
                DSL.condition(
                    new ClasspathSql("building/conditions/by-name.sql").text(),
                    String.format("%%%s%%", this.name.trim())
                )
            );
        }
        return condition;
    }
}
