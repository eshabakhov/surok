/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.input;

import java.util.Collections;
import java.util.Map;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Test for {@link MediaRequirementInput}.
 *
 * @since 0.0.1
 */
final class MediaRequirementInputTest {

    @Test
    void printsEmptyFields() {
        MatcherAssert.assertThat(
            "A new medium must contain no fields",
            new MediaRequirementInput().print(),
            Matchers.is(Collections.emptyMap())
        );
    }

    @Test
    void returnsNewMediumForStringField() {
        final MediaRequirementInput origin = new MediaRequirementInput();
        MatcherAssert.assertThat(
            "A string field must produce a new input medium",
            origin.with("text", "value"),
            Matchers.not(Matchers.sameInstance(origin))
        );
    }

    @Test
    void printsStringField() {
        MatcherAssert.assertThat(
            "Input medium must retain a string field",
            new MediaRequirementInput().with("text", "value").print(),
            Matchers.is(Map.of("text", "value"))
        );
    }

    @Test
    void printsLongField() {
        MatcherAssert.assertThat(
            "Input medium must retain a long field",
            new MediaRequirementInput().with("long", Long.MIN_VALUE).print(),
            Matchers.is(Map.of("long", Long.toString(Long.MIN_VALUE)))
        );
    }

    @Test
    void printsIntegerField() {
        MatcherAssert.assertThat(
            "Input medium must retain an integer field",
            new MediaRequirementInput().with("integer", Integer.MAX_VALUE).print(),
            Matchers.is(
                Map.of("integer", Integer.toString(Integer.MAX_VALUE))
            )
        );
    }

    @Test
    void printsBooleanField() {
        MatcherAssert.assertThat(
            "Input medium must retain a boolean field",
            new MediaRequirementInput().with("boolean", true).print(),
            Matchers.is(Map.of("boolean", "true"))
        );
    }

    @Test
    void keepsNullString() {
        MatcherAssert.assertThat(
            "Null string must be retained",
            new MediaRequirementInput().with("value", (String) null).print(),
            Matchers.is(Collections.singletonMap("value", null))
        );
    }

    @Test
    void keepsNullLong() {
        MatcherAssert.assertThat(
            "Null long must be retained",
            new MediaRequirementInput().with("value", (Long) null).print(),
            Matchers.is(Collections.singletonMap("value", null))
        );
    }

    @Test
    void keepsNullInteger() {
        MatcherAssert.assertThat(
            "Null integer must be retained",
            new MediaRequirementInput().with("value", (Integer) null).print(),
            Matchers.is(Collections.singletonMap("value", null))
        );
    }

    @Test
    void keepsNullBoolean() {
        MatcherAssert.assertThat(
            "Null boolean must be retained",
            new MediaRequirementInput().with("value", (Boolean) null).print(),
            Matchers.is(Collections.singletonMap("value", null))
        );
    }

    @Test
    void printsNamedPrintable() throws Exception {
        MatcherAssert.assertThat(
            "Named printable must write into the current level",
            new MediaRequirementInput().with(
                "ignored",
                new RequirementInputSubject(new RequirementInput(), "504")
            ).print(),
            Matchers.is(Map.of("subjectId", "504"))
        );
    }

    @Test
    void printsUnnamedPrintable() throws Exception {
        MatcherAssert.assertThat(
            "Unnamed printable must write into the current level",
            new MediaRequirementInput().with(
                new RequirementInputSubject(new RequirementInput(), "504")
            ).print(),
            Matchers.is(Map.of("subjectId", "504"))
        );
    }

    @Test
    void ignoresIncludedFields() {
        final MediaRequirementInput media = new MediaRequirementInput();
        MatcherAssert.assertThat(
            "Included fields must not affect an input medium",
            media.include(),
            Matchers.sameInstance(media)
        );
    }

    @Test
    void exposesUnmodifiableFields() {
        final Map<String, String> fields = new MediaRequirementInput()
            .with("subjectId", "504").print();
        Assertions.assertThrows(
            UnsupportedOperationException.class,
            () -> fields.put("grade", "5")
        );
    }
}
