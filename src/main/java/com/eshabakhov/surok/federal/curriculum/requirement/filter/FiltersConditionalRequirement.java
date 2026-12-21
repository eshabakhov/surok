/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.filter;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.filter.FilterConditional;
import com.eshabakhov.surok.filter.FilterConditionalTrue;
import com.eshabakhov.surok.filter.FiltersConditional;
import java.util.Set;
import org.jooq.Condition;

/**
 * Federal curriculum requirement conditional filters.
 *
 * @since 0.0.1
 */
public final class FiltersConditionalRequirement implements FiltersConditional {

    /**
     * Origin filters.
     */
    private final Filters origin;

    /**
     * Ctor.
     *
     * @param origin Origin filters
     * @since 0.0.1
     */
    public FiltersConditionalRequirement(final Filters origin) {
        this.origin = origin;
    }

    @Override
    public Set<Filter> filters() {
        return this.origin.filters();
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media);
    }

    @Override
    public Condition condition() {
        FilterConditional filter = new FilterConditionalTrue();
        for (final Filter item : this.origin.filters()) {
            if ("grade".equals(item.name())) {
                filter = new FilterConditionalRequirementByGrade(filter, item.value());
            } else if ("subject".equals(item.name()) || "subjectName".equals(item.name())) {
                filter = new FilterConditionalRequirementBySubject(filter, item.value());
            } else if ("part".equals(item.name()) || "partType".equals(item.name())) {
                filter = new FilterConditionalRequirementByPart(filter, item.value());
            }
        }
        return filter.condition();
    }
}
