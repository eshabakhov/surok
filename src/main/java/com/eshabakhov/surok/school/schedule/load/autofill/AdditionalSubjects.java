/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.federal.subject.Subject;

/**
 * Subjects and weekly hours assigned to one grade in a draft's additional part.
 * For example, iterating the collection supplies subjects with their selected hours.
 *
 * @since 0.0.1
 */
public interface AdditionalSubjects extends Printable {

    /**
     * Subjects with assigned hours, including pending removals of archived subjects.
     *
     * @return Selected subjects
     */
    Iterable<Subject> iterate();
}
