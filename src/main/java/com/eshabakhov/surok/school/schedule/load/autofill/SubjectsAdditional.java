/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Filters;
import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.Sorts;
import com.eshabakhov.surok.federal.subject.Subject;
import com.eshabakhov.surok.federal.subject.SubjectInput;
import com.eshabakhov.surok.federal.subject.SubjectPostgres;
import com.eshabakhov.surok.federal.subject.Subjects;
import com.eshabakhov.surok.school.schedule.Schedule;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.sql.ClasspathSql;
import org.jooq.DSLContext;

/**
 * Saved additional subjects of one grade in a schedule's draft.
 * For example, printing the collection includes each subject and its selected weekly hours.
 *
 * @since 0.0.1
 */
public final class SubjectsAdditional implements Subjects {

    /** School subject catalogue. */
    private final Subjects origin;

    /** Draft transaction context. */
    private final DSLContext ctx;

    /** Owning schedule. */
    private final Schedule schedule;

    /** Grade shared by the affected classes. */
    private final int grade;

    /**
     * New additional subjects for a grade.
     *
     * @param ctx Draft transaction context
     * @param schedule Owning schedule
     * @param grade School grade
     * @param origin School subject catalogue
     */
    public SubjectsAdditional(
        final DSLContext ctx, final Schedule schedule, final int grade, final Subjects origin
    ) {
        this.ctx = ctx;
        this.schedule = schedule;
        this.grade = grade;
        this.origin = origin;
    }

    @Override
    public Subject create(final SubjectInput input) throws Exception {
        return this.origin.create(input);
    }

    @Override
    public Subject subject(final long id) throws Exception {
        return this.origin.subject(id);
    }

    @Override
    public Subjects selection(final Filters filters, final Page page, final Sorts sorts)
        throws Exception {
        return this.origin.selection(filters, page, sorts);
    }

    @Override
    public void remove(final long id) throws Exception {
        this.origin.remove(id);
    }

    @Override
    public Iterable<Subject> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("load-addition/list.sql").text(), this.schedule.uid(), this.grade
        ).fetch(
            row -> new SubjectHours(
                new SubjectPostgres(this.ctx, row.get("subject_id", Long.class)),
                new WeeklyHoursFake(row.get("hours", Integer.class))
            )
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("subject", this.iterate());
    }
}
