/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.federal.curriculum.requirement.Requirement;
import com.eshabakhov.surok.federal.curriculum.requirement.RequirementInput;
import com.eshabakhov.surok.federal.curriculum.requirement.RequirementMandatory;
import com.eshabakhov.surok.federal.curriculum.requirement.Requirements;
import com.eshabakhov.surok.school.schedule.Schedule;
import com.eshabakhov.surok.sql.ClasspathSql;
import java.util.List;
import org.jooq.DSLContext;

/**
 * Mandatory requirements whose federal subjects are unavailable for a draft.
 * For example, printing this collection explains why a requirement cannot be applied.
 *
 * @since 0.0.1
 */
public final class RequirementsUnavailable implements Requirements {

    /**
     * Complete collection.
     */
    private final Requirements origin;

    /** Draft transaction context. */
    private final DSLContext ctx;

    /** Owning schedule. */
    private final Schedule schedule;

    /** Grades applicable to the selected plan. */
    private final List<Integer> grades;

    /**
     * New unavailable draft requirements.
     *
     * @param ctx Draft transaction context
     * @param schedule Owning schedule
     * @param origin Curriculum requirements
     * @param grades Applicable grades
     */
    public RequirementsUnavailable(
        final DSLContext ctx, final Schedule schedule,
        final Requirements origin, final List<Integer> grades
    ) {
        this.ctx = ctx;
        this.schedule = schedule;
        this.origin = origin;
        this.grades = grades;
    }

    @Override
    public Iterable<Requirement> optional(final int requested) {
        return this.origin.optional(requested);
    }

    @Override
    public void check(final int requested, final int hours) throws Exception {
        this.origin.check(requested, hours);
    }

    @Override
    public Requirement create(final RequirementInput input) throws Exception {
        return this.origin.create(input);
    }

    @Override
    public Requirement requirement(final long id) throws Exception {
        return this.origin.requirement(id);
    }

    @Override
    public Requirements selection(
        final Filters filters,
        final Page requested,
        final Sorts sorts
    ) throws Exception {
        return this.origin.selection(filters, requested, sorts);
    }

    @Override
    public Iterable<Requirement> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("load-draft/unavailable.sql").text(),
            this.schedule.uid(), this.grades.toArray(Integer[]::new)
        ).fetch(row -> new RequirementMandatory(this.ctx, row.get("id", Long.class)));
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("requirement", this.iterate());
    }

    @Override
    public void remove(final long id) throws Exception {
        this.origin.remove(id);
    }
}
