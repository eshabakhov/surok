/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.filter;

import com.eshabakhov.surok.federal.curriculum.requirement.Requirement;
import com.eshabakhov.surok.filter.FilterConditionalTrue;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test for {@link FilterConditionalRequirementByPart}.
 *
 * @since 0.0.1
 */
final class FilterConditionalRequirementByPartTest {

    @ParameterizedTest
    @ValueSource(strings = {"MANDATORY", "OPTIONAL"})
    void addsPartToCondition(final String part) {
        MatcherAssert.assertThat(
            "Part condition must include the part",
            new FilterConditionalRequirementByPart(
                new FilterConditionalTrue(),
                part
            ).condition(),
            Matchers.is(
                DSL.trueCondition().and(
                    DSL.condition(
                        """
                        federal_curriculum_requirement.part_type = CAST(? AS curriculum_part_type)
                        """,
                        Requirement.PartType.valueOf(part).name()
                    )
                )
            )
        );
    }

    @Test
    void keepsAcceptingConditionForNullPart() {
        MatcherAssert.assertThat(
            "Null part must keep the accepting condition",
            new FilterConditionalRequirementByPart(
                new FilterConditionalTrue(),
                null
            ).condition(),
            Matchers.is(DSL.trueCondition())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "\t"})
    void keepsAcceptingConditionForEmptyPart(final String part) {
        MatcherAssert.assertThat(
            "Empty part must keep the accepting condition",
            new FilterConditionalRequirementByPart(
                new FilterConditionalTrue(),
                part
            ).condition(),
            Matchers.is(DSL.trueCondition())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"mandatory", "UNKNOWN"})
    void rejectsUnknownPart(final String part) {
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new FilterConditionalRequirementByPart(
                new FilterConditionalTrue(),
                part
            )
        );
    }
}
