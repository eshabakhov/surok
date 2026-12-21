/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement;

import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInput;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInputGrade;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInputHours;
import com.eshabakhov.surok.federal.curriculum.requirement.input.RequirementInputPart;
import com.eshabakhov.surok.federal.subject.SubjectsFederal;
import com.eshabakhov.surok.media.MediaJson;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

/**
 * Unsaved requirement fields without database access for empty or optional requirements.
 * For example, an optional draft preserves an explicitly entered zero-hour allowance.
 *
 * @since 0.0.1
 */
final class RequirementDraftTest {

    /**
     * Prints empty fields and a revised optional requirement without inserting rows.
     *
     * @throws Exception If printing fails
     */
    @Test
    void printsEmptyAndOptionalFields() throws Exception {
        final Requirement draft = new RequirementDraft(
            new RequirementInput(), new SubjectsFederal(DSL.using(SQLDialect.POSTGRES))
        );
        MatcherAssert.assertThat(
            "The requirement draft lost zero hours, changed its original fields or read storage",
            List.of(
                draft.revise(
                    new RequirementInputHours(
                        new RequirementInputPart(
                            new RequirementInputGrade(new RequirementInput(), "7"), "OPTIONAL"
                        ), "0"
                    )
                ).print(new MediaJson()).print(),
                draft.print(new MediaJson()).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().put("grade", "7")
                    .put("hours", "0").put("partType", "OPTIONAL"),
                JsonNodeFactory.instance.objectNode().put("grade", "")
                    .put("hours", "").put("partType", "")
            )
        );
    }
}
