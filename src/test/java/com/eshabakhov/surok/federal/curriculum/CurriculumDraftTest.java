/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.federal.curriculum.input.CurriculumInput;
import com.eshabakhov.surok.federal.curriculum.input.CurriculumInputLevel;
import com.eshabakhov.surok.federal.curriculum.input.CurriculumInputTitle;
import com.eshabakhov.surok.media.MediaJson;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import java.util.stream.IntStream;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Curriculum form fields before the plan is saved.
 * For example, changing the level changes the available grades in the draft.
 *
 * @since 0.0.1
 */
final class CurriculumDraftTest {

    /**
     * Prints form defaults and entered values without creating an identifier.
     *
     * @throws Exception If printing fails
     */
    @Test
    void printsDefaultsAndRevisedFields() throws Exception {
        final Curriculum draft = new CurriculumDraft(new CurriculumInput());
        MatcherAssert.assertThat(
            "The curriculum draft lost its defaults or changed its original fields",
            List.of(
                draft.revise(new CurriculumInputTitle(new CurriculumInput(), "Учебный план"))
                    .print(new MediaJson()).print(),
                draft.print(new MediaJson()).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().put("title", "Учебный план")
                    .put("level", "PRIMARY").put("week", "FIVE_DAYS").put("version", "")
                    .put("year", "").put("description", ""),
                JsonNodeFactory.instance.objectNode().put("title", "")
                    .put("level", "PRIMARY").put("week", "FIVE_DAYS").put("version", "")
                    .put("year", "").put("description", "")
            )
        );
    }

    /**
     * Selects grades from the entered level.
     *
     * @param level Curriculum level
     * @param first First grade
     * @param last Last grade
     * @throws Exception If reading fails
     */
    @ParameterizedTest
    @CsvSource({"PRIMARY, 1, 4", "BASIC, 5, 9", "SECONDARY, 10, 11"})
    void selectsGradesForTheEnteredLevel(final String level, final int first, final int last)
        throws Exception {
        MatcherAssert.assertThat(
            "The curriculum draft offered grades outside its level",
            new CurriculumDraft(
                new CurriculumInputLevel(new CurriculumInput(), level)
            ).grades(),
            Matchers.is(IntStream.rangeClosed(first, last).boxed().toList())
        );
    }
}
