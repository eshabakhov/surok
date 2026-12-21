/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.school.schedule.Schedule;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursPlanned;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursProposed;
import com.eshabakhov.surok.school.schoolclass.SchoolClass;
import com.eshabakhov.surok.school.schoolclass.SchoolClassInput;
import com.eshabakhov.surok.school.schoolclass.SchoolClassPostgres;
import com.eshabakhov.surok.school.schoolclass.SchoolClasses;
import com.eshabakhov.surok.sql.ClasspathSql;
import org.jooq.DSLContext;

/**
 * Classes of one grade with their current and planned additional hours.
 * For example, printing the collection exposes the totals used to check the grade allowance.
 *
 * @since 0.0.1
 */
public final class SchoolClassesAdditional implements SchoolClasses {

    /** School classes. */
    private final SchoolClasses origin;

    /** Draft transaction context. */
    private final DSLContext ctx;

    /** Owning schedule. */
    private final Schedule schedule;

    /** Grade shared by the affected classes. */
    private final int grade;

    /**
     * New classes with additional-hour totals.
     *
     * @param ctx Draft transaction context
     * @param schedule Owning schedule
     * @param grade School grade
     * @param origin School classes
     */
    public SchoolClassesAdditional(
        final DSLContext ctx, final Schedule schedule, final int grade, final SchoolClasses origin
    ) {
        this.ctx = ctx;
        this.schedule = schedule;
        this.grade = grade;
        this.origin = origin;
    }

    @Override
    public SchoolClass create(final SchoolClassInput input) throws Exception {
        return this.origin.create(input);
    }

    @Override
    public SchoolClass clazz(final long id) throws Exception {
        return this.origin.clazz(id);
    }

    @Override
    public SchoolClasses selection(final Filters filters, final Page page, final Sorts sorts)
        throws Exception {
        return this.origin.selection(filters, page, sorts);
    }

    @Override
    public void remove(final long id) throws Exception {
        this.origin.remove(id);
    }

    @Override
    public Iterable<SchoolClass> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("load-addition/usage.sql").text(), this.grade, this.schedule.uid()
        ).fetch(
            row -> new SchoolClassHours(
                new SchoolClassPostgres(this.ctx, row.get("school_class_id", Long.class)),
                new WeeklyHoursPlanned(
                    new WeeklyHoursProposed(
                        new WeeklyHoursFake(row.get("current", Integer.class)),
                        new WeeklyHoursFake(0)
                    ),
                    new WeeklyHoursFake(row.get("planned", Integer.class))
                )
            )
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("schoolClass", this.iterate());
    }
}
