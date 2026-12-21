/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.input;

import java.util.Map;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test for {@link RequirementInputSubject}.
 *
 * @since 0.0.1
 */
final class RequirementInputSubjectTest {

    @ParameterizedTest
    @ValueSource(strings = {"173", "29"})
    void printsTrimmedSubject(final String subject) throws Exception {
        MatcherAssert.assertThat(
            "Subject must be printed without surrounding spaces",
            new RequirementInputSubject(new RequirementInput(), subject)
                .print(new MediaRequirementInput()).print(),
            Matchers.is(Map.of("subjectId", subject.trim()))
        );
    }

    @Test
    void rejectsNullSubject() {
        Assertions.assertThrows(
            RequirementInputException.class,
            () -> new RequirementInputSubject(new RequirementInput(), null)
                .print(new MediaRequirementInput())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t"})
    void rejectsBlankSubject(final String subject) {
        Assertions.assertThrows(
            RequirementInputException.class,
            () -> new RequirementInputSubject(new RequirementInput(), subject)
                .print(new MediaRequirementInput())
        );
    }
}
