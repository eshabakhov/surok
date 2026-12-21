/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.subject.Subject;
import com.eshabakhov.surok.federal.subject.SubjectInput;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHours;

/**
 * A subject with assigned weekly hours in the additional part of a draft.
 * For example, printing the decorated subject preserves its identity and appends its hours.
 *
 * @since 0.0.1
 */
public final class SubjectHours implements Subject {

    /** Assigned weekly hours. */
    private final WeeklyHours hours;

    /** Original subject. */
    private final Subject subject;

    /**
     * New subject with assigned hours.
     *
     * @param subject Original subject
     * @param hours Assigned weekly hours
     */
    public SubjectHours(final Subject subject, final WeeklyHours hours) {
        this.subject = subject;
        this.hours = hours;
    }

    @Override
    public Long uid() {
        return this.subject.uid();
    }

    @Override
    public String name() throws Exception {
        return this.subject.name();
    }

    @Override
    public Origin origin() throws Exception {
        return this.subject.origin();
    }

    @Override
    public Subject revise(final SubjectInput input) throws Exception {
        return new SubjectHours(this.subject.revise(input), this.hours);
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.subject.print(media).with(this.hours);
    }
}
