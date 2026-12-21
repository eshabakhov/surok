/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.filter;

import com.eshabakhov.surok.filter.FilterConditionalTrue;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test for {@link FilterConditionalRequirementBySubject}.
 *
 * @since 0.0.1
 */
final class FilterConditionalRequirementBySubjectTest {

    @Test
    void addsTrimmedSubjectToCondition() {
        MatcherAssert.assertThat(
            "Subject condition must include the trimmed subject",
            new FilterConditionalRequirementBySubject(
                new FilterConditionalTrue(),
                "  Mathematics  "
            ).condition(),
            Matchers.is(
                DSL.trueCondition().and(
                    DSL.condition(
                        """
                            EXISTS (
                                SELECT 1 FROM public.subject
                                WHERE subject.id = federal_curriculum_requirement.subject_id
                                    AND subject.name = ?
                                    AND subject.is_deleted = false
                            )
                            """,
                        "Mathematics"
                    )
                )
            )
        );
    }

    @Test
    void acceptsOneCharacterSubject() {
        MatcherAssert.assertThat(
            "Subject condition must include a one-character subject",
            new FilterConditionalRequirementBySubject(
                new FilterConditionalTrue(),
                "Я"
            ).condition(),
            Matchers.is(
                DSL.trueCondition().and(
                    DSL.condition(
                        """
                            EXISTS (
                                SELECT 1 FROM public.subject
                                WHERE subject.id = federal_curriculum_requirement.subject_id
                                    AND subject.name = ?
                                    AND subject.is_deleted = false
                            )
                            """,
                        "Я"
                    )
                )
            )
        );
    }

    @Test
    void keepsAcceptingConditionForNullSubject() {
        MatcherAssert.assertThat(
            "Null subject must keep the accepting condition",
            new FilterConditionalRequirementBySubject(
                new FilterConditionalTrue(),
                null
            ).condition(),
            Matchers.is(DSL.trueCondition())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "\t"})
    void keepsAcceptingConditionForEmptySubject(final String subject) {
        MatcherAssert.assertThat(
            "Empty subject must keep the accepting condition",
            new FilterConditionalRequirementBySubject(
                new FilterConditionalTrue(),
                subject
            ).condition(),
            Matchers.is(DSL.trueCondition())
        );
    }
}
