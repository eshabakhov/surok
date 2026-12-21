/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load;

import com.eshabakhov.surok.federal.subject.SubjectFake;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.school.schoolclass.SchoolClassFake;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.Map;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Versioned loads expose their public representation.
 * For example, class and subject identities are included with weekly hours.
 *
 * @since 0.0.1
 */
final class ClassLoadV1Test {

    @Test
    void printsTheVersionedLoad() throws Exception {
        MatcherAssert.assertThat(
            "The versioned load changed its class, subject, or current hours",
            new ClassLoadV1(
                new ClassLoadFake(
                    41L, new SchoolClassFake(17L), new SubjectFake(29L),
                    new WeeklyHoursFake(7)
                )
            ).print(new MediaJson()).print(),
            Matchers.equalTo(
                JsonNodeFactory.instance.objectNode().put("id", 41L).put("hours", 7).setAll(
                    Map.of(
                        "schoolClass", JsonNodeFactory.instance.objectNode().put("id", 17L),
                        "subject", JsonNodeFactory.instance.objectNode().put("id", 29L)
                    )
                )
            )
        );
    }
}
