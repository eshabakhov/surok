/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHours;
import com.eshabakhov.surok.school.schoolclass.SchoolClass;
import com.eshabakhov.surok.school.schoolclass.SchoolClassInput;

/**
 * School class with additional-hour totals for a draft.
 * For example, printing the class includes its current and planned additional hours.
 *
 * @since 0.0.1
 */
public final class SchoolClassHours implements SchoolClass {

    /** Original class. */
    private final SchoolClass origin;

    /** Represented weekly hours. */
    private final WeeklyHours hours;

    /**
     * New class with weekly hours.
     *
     * @param origin Original class
     * @param hours Represented weekly hours
     */
    public SchoolClassHours(final SchoolClass origin, final WeeklyHours hours) {
        this.origin = origin;
        this.hours = hours;
    }

    @Override
    public Long uid() {
        return this.origin.uid();
    }

    @Override
    public int grade() throws Exception {
        return this.origin.grade();
    }

    @Override
    public SchoolClass revise(final SchoolClassInput input) throws Exception {
        return new SchoolClassHours(this.origin.revise(input), this.hours);
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return this.origin.print(media).with("hours", this.hours);
    }
}
