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
 * School represented only by its identity and member collection.
 * For example, the permission matrix evaluates ordinary school rights against its members.
 *
 * @since 0.0.1
 */
public final class SchoolMembers implements School {

    /** Represented school identifier. */
    private final long id;

    /** Represented school members. */
    private final Members members;

    /**
     * New school membership model.
     *
     * @param id Representative school identifier
     * @param members School members
     */
    public SchoolMembers(final long id, final Members members) {
        this.id = id;
        this.members = members;
    }

    @Override
    public Long uid() {
        return this.id;
    }

    @Override
    public School revise(final SchoolInput input) {
        throw new UnsupportedOperationException("A membership model cannot revise a school");
    }

    @Override
    public Members members() {
        return this.members;
    }

    @Override
    public Buildings buildings() {
        throw new UnsupportedOperationException("A membership model has no buildings");
    }

    @Override
    public SchoolClasses schoolClasses() {
        throw new UnsupportedOperationException("A membership model has no school classes");
    }

    @Override
    public Subjects subjects() {
        throw new UnsupportedOperationException("A membership model has no subjects");
    }

    @Override
    public Schedules schedules() {
        throw new UnsupportedOperationException("A membership model has no schedules");
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.attribute("id", this.id);
    }
}
