/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.federal.subject.SbPostgres;
import com.eshabakhov.surok.federal.subject.Subject;
import com.eshabakhov.surok.school.schedule.Schedule;
import com.eshabakhov.surok.school.schedule.load.hours.WhFake;
import com.eshabakhov.surok.sql.ClasspathSql;
import org.jooq.DSLContext;

/**
 * Saved additional subjects of one grade in a schedule's draft.
 * For example, printing the collection includes each subject and its selected weekly hours.
 *
 * @since 0.0.1
 */
public final class SbsAdditional implements AdditionalSubjects {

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
     */
    public SbsAdditional(final DSLContext ctx, final Schedule schedule, final int grade) {
        this.ctx = ctx;
        this.schedule = schedule;
        this.grade = grade;
    }

    @Override
    public Iterable<Subject> iterate() {
        return this.ctx.resultQuery(
            new ClasspathSql("load-addition/list.sql").text(), this.schedule.uid(), this.grade
        ).fetch(
            row -> new SbHours(
                new SbPostgres(this.ctx, row.get("subject_id", Long.class)),
                new WhFake(row.get("hours", Integer.class))
            )
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("subject", this.iterate());
    }
}
