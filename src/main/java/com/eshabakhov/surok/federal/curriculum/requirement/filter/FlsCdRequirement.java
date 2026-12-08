/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.filter;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.filter.FlCdTrue;
import com.eshabakhov.surok.filter.FlConditional;
import com.eshabakhov.surok.filter.FlsConditional;
import java.util.Set;
import org.jooq.Condition;

/**
 * Federal curriculum requirement conditional filters.
 *
 * @since 0.0.1
 */
public final class FlsCdRequirement implements FlsConditional {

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
    public FlsCdRequirement(final Filters origin) {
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
        FlConditional filter = new FlCdTrue();
        for (final Filter item : this.origin.filters()) {
            if ("grade".equals(item.name())) {
                filter = new FlCdRequirementByGrade(filter, item.value());
            } else if ("subject".equals(item.name()) || "subjectName".equals(item.name())) {
                filter = new FlCdRequirementBySubject(filter, item.value());
            } else if ("part".equals(item.name()) || "partType".equals(item.name())) {
                filter = new FlCdRequirementByPart(filter, item.value());
            }
        }
        return filter.condition();
    }
}
