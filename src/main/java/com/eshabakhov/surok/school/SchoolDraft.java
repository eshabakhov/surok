/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Members;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.federal.subject.Subjects;
import com.eshabakhov.surok.school.building.Buildings;
import com.eshabakhov.surok.school.schedule.Schedules;
import com.eshabakhov.surok.school.schoolclass.SchoolClasses;

/**
 * Unsaved school supplying the fields of a creation form.
 * For example, {@code draft.revise(input)} returns new fields without writing to storage.
 *
 * @since 0.0.1
 */
public final class SchoolDraft implements School {

    /** Fields entered before creation. */
    private final SchoolInput input;

    /**
     * New unsaved school.
     *
     * @param input Fields entered before creation
     */
    public SchoolDraft(final SchoolInput input) {
        this.input = input;
    }

    @Override
    public Long uid() {
        throw new IllegalStateException("An unsaved school has no identifier");
    }

    @Override
    public School revise(final SchoolInput fields) {
        return new SchoolDraft(fields);
    }

    @Override
    public Members members() {
        throw new IllegalStateException("An unsaved school has no members");
    }

    @Override
    public Buildings buildings() {
        throw new IllegalStateException("An unsaved school has no buildings");
    }

    @Override
    public SchoolClasses schoolClasses() {
        throw new IllegalStateException("An unsaved school has no school classes");
    }

    @Override
    public Subjects subjects() {
        throw new IllegalStateException("An unsaved school has no subjects");
    }

    @Override
    public Schedules schedules() {
        throw new IllegalStateException("An unsaved school has no schedules");
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.input.print(media.with("name", ""));
    }
}
