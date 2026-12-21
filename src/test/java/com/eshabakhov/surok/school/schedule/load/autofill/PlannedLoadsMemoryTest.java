/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.federal.subject.SubjectFake;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.school.schoolclass.SchoolClassFake;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Immutable snapshots of prepared teaching loads and explicit decisions.
 * For example, iteration retains the original order and rejects duplicate pairs.
 *
 * @since 0.0.1
 */
final class PlannedLoadsMemoryTest {

    @Test
    void rejectsDuplicatePreparedPairs() throws Exception {
        Assertions.assertThrows(
            LoadInputException.class,
            () -> new PlannedLoadsMemory(
                List.of(
                    new PlannedLoadInitial(
                        new SchoolClassFake(17L),
                        new SubjectFake(29L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new PlannedLoadInitial(
                        new SchoolClassFake(17L),
                        new SubjectFake(29L),
                        new WeeklyHoursFake(7),
                        new WeeklyHoursFake(3)
                    )
                )
            ).iterate(),
            "Duplicate loads for the same class and subject were silently merged"
        );
    }

    @Test
    void copiesTheSuppliedCollection() throws Exception {
        final List<PlannedLoad> loads = new ArrayList<>(
            List.of(
                new PlannedLoadInitial(
                    new SchoolClassFake(17L),
                    new SubjectFake(29L),
                    new WeeklyHoursFake(5),
                    new WeeklyHoursFake(3)
                )
            )
        );
        final PlannedLoads plan = new PlannedLoadsMemory(loads);
        loads.clear();
        MatcherAssert.assertThat(
            "Changing the supplied collection changed the prepared plan",
            plan.iterate(),
            Matchers.contains(
                new PlannedLoadInitial(
                    new SchoolClassFake(17L),
                    new SubjectFake(29L),
                    new WeeklyHoursFake(5),
                    new WeeklyHoursFake(3)
                )
            )
        );
    }

    @Test
    void preventsChangesThroughTheReturnedIterator() throws Exception {
        Assertions.assertThrows(
            UnsupportedOperationException.class,
            () -> {
                final Iterator<PlannedLoad> iterator = new PlannedLoadsMemory(
                    List.of(
                        new PlannedLoadInitial(
                            new SchoolClassFake(17L),
                            new SubjectFake(29L),
                            new WeeklyHoursFake(5),
                            new WeeklyHoursFake(3)
                        )
                    )
                ).iterate().iterator();
                iterator.next();
                iterator.remove();
            },
            "The returned iterator allowed removal of a prepared load"
        );
    }

    @Test
    void representsAnEmptyPlan() throws Exception {
        MatcherAssert.assertThat(
            "An empty preview introduced an unexpected load",
            new PlannedLoadsMemory(List.of()).iterate(),
            Matchers.emptyIterable()
        );
    }

    @Test
    void printsPreparedLoadsAndTheirDecisions() throws Exception {
        final PlannedLoads plan = new PlannedLoadsMemory(
            List.of(
                new PlannedLoadInitial(
                    new SchoolClassFake(17L), new SubjectFake(29L), new WeeklyHoursFake(5),
                    new WeeklyHoursFake(3)
                ).with(new WeeklyHoursFake(3))
            )
        );
        MatcherAssert.assertThat(
            "The plan representation lost its current hours, proposal, or explicit decision",
            List.of(
                new PlannedLoadsMemory(List.of()).print(new MediaJson()).print(),
                plan.print(new MediaJson()).print(),
                plan.print(new MediaXml("plan")).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().set(
                    "items", JsonNodeFactory.instance.arrayNode()
                ),
                JsonNodeFactory.instance.objectNode().set(
                    "items", JsonNodeFactory.instance.arrayNode().add(
                        JsonNodeFactory.instance.objectNode()
                            .<ObjectNode>set(
                                "schoolClass", JsonNodeFactory.instance.objectNode().put("id", 17L)
                            )
                            .<ObjectNode>set(
                                "subject", JsonNodeFactory.instance.objectNode().put("id", 29L)
                            )
                            .put("decision", "manual")
                            .<ObjectNode>set(
                                "hours", JsonNodeFactory.instance.objectNode()
                                    .put("current", 5).put("proposed", 3).put("planned", 3)
                            )
                    )
                ),
                String.join(
                    "", "<plan><load><schoolClass id=\"17\"></schoolClass>",
                    "<subject id=\"29\"></subject>",
                    "<hours><current>5</current><proposed>3</proposed><planned>3</planned></hours>",
                    "<decision>manual</decision></load></plan>"
                )
            )
        );
    }
}
