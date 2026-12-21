/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.filter;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.filter.FilterConditional;
import com.eshabakhov.surok.filter.FilterConditionalTrue;
import com.eshabakhov.surok.filter.FiltersConditional;
import java.util.Set;
import org.jooq.Condition;

/**
 * Federal curriculum conditional filters.
 *
 * @since 0.0.1
 */
public final class FiltersConditionalCurriculum implements FiltersConditional {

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
    public FiltersConditionalCurriculum(final Filters origin) {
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
            if ("title".equals(item.name()) || "title_ct".equals(item.name())) {
                filter = new FilterConditionalCurriculumByTitle(filter, item.value());
            }
        }
        return filter.condition();
    }
}
