/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.filter;

import com.eshabakhov.surok.federal.curriculum.requirement.Requirement;
import com.eshabakhov.surok.filter.FilterConditional;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.impl.DSL;

/**
 * Federal curriculum requirement part filter.
 *
 * @since 0.0.1
 */
public final class FilterConditionalRequirementByPart implements FilterConditional {

    /**
     * Origin filter.
     */
    private final FilterConditional origin;

    /**
     * Part to search.
     */
    private final Optional<Requirement.PartType> part;

    /**
     * New part filter from a string value.
     *
     * @param origin Origin filter
     * @param part Part to search
     */
    public FilterConditionalRequirementByPart(final FilterConditional origin, final String part) {
        this(
            origin,
            Optional.ofNullable(part)
                .filter(item -> !item.isBlank())
                .map(Requirement.PartType::valueOf)
        );
    }

    private FilterConditionalRequirementByPart(
        final FilterConditional origin,
        final Optional<Requirement.PartType> part
    ) {
        this.origin = origin;
        this.part = part;
    }

    @Override
    public Condition condition() {
        Condition condition = this.origin.condition();
        if (this.part.isPresent()) {
            condition = condition.and(
                DSL.condition(
                    new ClasspathSql("curriculum/requirement/conditions/by-part-type.sql").text(),
                    this.part.get().name()
                )
            );
        }
        return condition;
    }
}
