/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school.schedule.load.autofill;

import com.eshabakhov.surok.federal.subject.SubjectFake;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.school.schedule.load.hours.WeeklyHoursFake;
import com.eshabakhov.surok.school.schoolclass.SchoolClassFake;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Planned teaching loads and successive user decisions.
 *
 * @since 0.0.1
 */
final class PlannedLoadInitialTest {

    @ParameterizedTest
    @CsvSource({"0, 3, 3", "5, 3, 5", "5, 0, 5", "0, 0, 0"})
    void printsCurrentAndProposedHours(
        final int current, final int proposed, final int expected
    ) throws Exception {
        final ObjectNode hours = JsonNodeFactory.instance.objectNode()
            .put("current", current).put("planned", expected);
        if (proposed > 0) {
            hours.put("proposed", proposed);
        }
        MatcherAssert.assertThat(
            "The initial representation lost the current hours or curriculum proposal",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(current),
                new WeeklyHoursFake(proposed)
            ).print(new MediaJson())
                .print(),
            Matchers.equalTo(
                JsonNodeFactory.instance.objectNode()
                    .<ObjectNode>set(
                        "schoolClass", JsonNodeFactory.instance.objectNode().put("id", 11L)
                    )
                    .<ObjectNode>set(
                        "subject", JsonNodeFactory.instance.objectNode().put("id", 22L)
                    )
                    .put("decision", "none")
                    .<ObjectNode>set("hours", hours)
            )
        );
    }

    @Test
    void acceptsTheProposalWithoutChangingTheOriginal() throws Exception {
        final PlannedLoad origin = new PlannedLoadInitial(
            new SchoolClassFake(11L),
            new SubjectFake(22L),
            new WeeklyHoursFake(5),
            new WeeklyHoursFake(3)
        );
        MatcherAssert.assertThat(
            "Accepting the proposal altered the original load",
            List.of(
                origin.accept(),
                origin
            ),
            Matchers.contains(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new WeeklyHoursFake(3),
                    "plan"
                ),
                new PlannedLoadInitial(
                    new SchoolClassFake(11L),
                    new SubjectFake(22L),
                    new WeeklyHoursFake(5),
                    new WeeklyHoursFake(3)
                )
            )
        );
    }

    @Test
    void replacesAnEarlierDecisionWithManualHours() throws Exception {
        MatcherAssert.assertThat(
            "Manual editing failed to replace the previous curriculum decision",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(3)
            ).accept().with(new WeeklyHoursFake(7)),
            Matchers.is(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new WeeklyHoursFake(7),
                    "manual"
                )
            )
        );
    }

    @Test
    void removesTheLoadWithoutLosingCurrentOrProposedHours() throws Exception {
        MatcherAssert.assertThat(
            "Removal lost the original hours or curriculum proposal",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(3)
            ).accept().with(new WeeklyHoursFake(0)),
            Matchers.is(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new WeeklyHoursFake(0),
                    "removed"
                )
            )
        );
    }

    @Test
    void treatsZeroHoursAsRemoval() throws Exception {
        MatcherAssert.assertThat(
            "Zero manual hours did not mark the load for removal",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(3)
            ).with(new WeeklyHoursFake(0)),
            Matchers.is(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new WeeklyHoursFake(0),
                    "removed"
                )
            )
        );
    }

    @Test
    void acceptsTheProposalAfterAnEarlierRemoval() throws Exception {
        MatcherAssert.assertThat(
            "The curriculum decision failed to replace the previous removal",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(3)
            ).with(new WeeklyHoursFake(0)).accept(),
            Matchers.is(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(3)
                    ),
                    new WeeklyHoursFake(3),
                    "plan"
                )
            )
        );
    }

    @Test
    void allowsManualHoursWithoutACurriculumProposal() throws Exception {
        MatcherAssert.assertThat(
            "Manual editing failed without a curriculum proposal",
            new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(0)
            ).with(new WeeklyHoursFake(7)),
            Matchers.is(
                new PlannedLoadDecided(
                    new PlannedLoadInitial(
                        new SchoolClassFake(11L),
                        new SubjectFake(22L),
                        new WeeklyHoursFake(5),
                        new WeeklyHoursFake(0)
                    ),
                    new WeeklyHoursFake(7),
                    "manual"
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 5})
    void rejectsAcceptingAnAbsentProposal(final int current) {
        Assertions.assertThrows(
            LoadInputException.class,
            () -> new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(current),
                new WeeklyHoursFake(0)
            ).accept(),
            "A curriculum decision was accepted without a proposal"
        );
    }

    @Test
    void rejectsNegativeManualHours() {
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new PlannedLoadInitial(
                new SchoolClassFake(11L),
                new SubjectFake(22L),
                new WeeklyHoursFake(5),
                new WeeklyHoursFake(3)
            ).with(new WeeklyHoursFake(-1)),
            "Negative manual hours were accepted"
        );
    }

    @Test
    void writesAnAbsentLoadWithProposedHours() throws Exception {
        final List<List<Object>> written = new ArrayList<>(0);
        new PlannedLoadInitial(
            new SchoolClassFake(17L), new SubjectFake(29L), new WeeklyHoursFake(0),
            new WeeklyHoursFake(3)
        ).apply(
            (clazz, subject, hours) -> written.add(List.of(clazz, subject, hours))
        );
        MatcherAssert.assertThat(
            "An absent load was not written with the proposed hours and original identities",
            written,
            Matchers.contains(
                List.of(
                    new SchoolClassFake(17L), new SubjectFake(29L),
                    new WeeklyHoursFake(3)
                )
            )
        );
    }

    @ParameterizedTest
    @CsvSource({"5, 3", "5, 0", "0, 0"})
    void leavesExistingAndUnproposedLoadsUnwritten(final int current, final int proposed)
        throws Exception {
        final List<List<Object>> written = new ArrayList<>(0);
        new PlannedLoadInitial(
            new SchoolClassFake(17L), new SubjectFake(29L), new WeeklyHoursFake(current),
            new WeeklyHoursFake(proposed)
        ).apply(
            (clazz, subject, hours) -> written.add(List.of(clazz, subject, hours))
        );
        MatcherAssert.assertThat(
            "An undecided load overwrote existing hours or created an empty proposal",
            written,
            Matchers.empty()
        );
    }
}
