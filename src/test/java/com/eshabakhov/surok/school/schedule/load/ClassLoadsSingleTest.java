/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load;

import com.eshabakhov.surok.federal.subject.SubjectFake;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.school.schoolclass.SchoolClassFake;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

/**
 * A single selected load retains the collection contract in both formats.
 * For example, its nested class and subject keep their own identities.
 *
 * @since 0.0.1
 */
final class ClassLoadsSingleTest {

    /**
     * Preserves identities, nested resources, and the collection wrapper.
     *
     * @throws Exception If the selected load cannot be printed
     */
    @Test
    void printsACollectionWithNestedResources() throws Exception {
        final ClassLoads loads = new ClassLoadsSingle(
            new ClassLoadsPostgres(DSL.using(SQLDialect.POSTGRES), 13L),
            new ClassLoadFake(
                19L, new SchoolClassFake(23L), new SubjectFake(37L), new WeeklyHoursFake(3)
            )
        );
        MatcherAssert.assertThat(
            "The selected load lost its collection or nested resource identities",
            List.of(
                loads.print(new MediaJson()).print().toString(),
                loads.print(new MediaXml("loads")).print()
            ),
            Matchers.contains(
                """
                    {"items":[{"id":19,"schoolClass":{"id":23},"subject":{"id":37},"hours":3}]}
                    """.strip(),
                String.join(
                    "", "<loads><load id=\"19\"><schoolClass id=\"23\"></schoolClass>",
                    "<subject id=\"37\"></subject><hours>3</hours></load></loads>"
                )
            )
        );
    }
}
