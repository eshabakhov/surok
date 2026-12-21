/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;

/**
 * Optional curriculum requirements for one grade.
 * For example, printing the collection exposes the additional-hour limit for that grade.
 *
 * @since 0.0.1
 */
public final class RequirementsOptional implements Requirements {

    /**
     * Complete collection.
     */
    private final Requirements origin;

    /** Parallel whose optional requirements are represented. */
    private final int grade;

    /**
     * New optional requirements for one grade.
     *
     * @param origin Curriculum requirements
     * @param grade School grade
     */
    public RequirementsOptional(final Requirements origin, final int grade) {
        this.origin = origin;
        this.grade = grade;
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
        return this.origin.optional(this.grade);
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
