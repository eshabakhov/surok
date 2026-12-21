/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.media.MediaJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Offered curriculums preserve collection structure and include requirements.
 * For example, an empty catalogue still prints a JSON items array.
 *
 * @since 0.0.1
 */
final class CurriculumsOfferedTest {

    /**
     * Preserves the representation of empty and populated offers.
     *
     * @param count Number of available plans
     * @throws Exception If the offers cannot be printed
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void printsOffersWithTheirRequirements(final int count) throws Exception {
        try (
            MockConnection connection = new MockConnection(
                query -> {
                    final String rows;
                    if (query.sql().contains("federal_curriculum_requirement")) {
                        rows = String.format("id,grade%n");
                    } else {
                        rows = String.format(
                            "%s%s",
                            """
                            id,title,education_level,study_week_type,version,\
                            academic_year,description
                            """,
                            """
                            61,Лицей,BASIC,FIVE_DAYS,1,2026,Описание
                            """.repeat(count)
                        );
                    }
                    return new MockResult[] {
                        new MockResult(1, DSL.using(SQLDialect.POSTGRES).fetchFromCSV(rows)),
                    };
                }
            )
        ) {
            final Curriculums offers = new CurriculumsOffered(
                new CurriculumsPostgres(DSL.using(connection, SQLDialect.POSTGRES))
            );
            final JsonNode document = offers.print(new MediaJson()).print();
            MatcherAssert.assertThat(
                "The offers lost their collection shape or curriculum requirements",
                List.of(document.path("items").size(), document.findValues("requirements").size()),
                Matchers.contains(count, count)
            );
        }
    }
}
