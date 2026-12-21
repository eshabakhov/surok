/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.hours;

import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Nonnegative weekly teaching hours.
 *
 * @since 0.0.1
 */
final class WeeklyHoursFakeTest {

    @ParameterizedTest
    @ValueSource(ints = {0, 7})
    void printsHoursWithoutAssigningAPlanningState(final int hours) {
        MatcherAssert.assertThat(
            "Fixed hours introduced a planning state or changed their numeric representation",
            List.of(
                new WeeklyHoursFake(hours).print(new MediaJson()).print(),
                new WeeklyHoursFake(hours).print(new MediaXml("load")).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().put("hours", hours),
                String.format("<load><hours>%d</hours></load>", hours)
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5, Integer.MAX_VALUE})
    void evaluatesNonnegativeHours(final int hours) {
        MatcherAssert.assertThat(
            "Evaluating weekly hours changed the supplied number",
            new WeeklyHoursFake(hours).value(),
            Matchers.is(hours)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -1})
    void rejectsNegativeHoursWhenEvaluated(final int hours) {
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new WeeklyHoursFake(hours).value(),
            "Negative weekly hours were accepted"
        );
    }
}
