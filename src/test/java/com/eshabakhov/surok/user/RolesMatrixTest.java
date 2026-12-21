/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Locale;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Matrix roles expose every role once with its access scope for the operation.
 * For example, directors can remove their own buildings while administrators have global access.
 *
 * @since 0.0.1
 */
final class RolesMatrixTest {

    /**
     * Prints each role once and preserves its scope.
     *
     * @throws Exception If printing fails
     */
    @Test
    void printsEveryRoleWithItsAccessScope() throws Exception {
        final JsonNode access = new RolesMatrix(
            new OpenApiYaml().operations().operation("Buildings.remove"),
            Locale.forLanguageTag("ru")
        ).print(new MediaJson()).print();
        MatcherAssert.assertThat(
            "The matrix omitted a role or changed its access scope",
            List.of(access.findValuesAsText("role"), access.findValuesAsText("scope")),
            Matchers.contains(
                List.of(
                    "ADMIN", "DIRECTOR", "DEPUTY_DIRECTOR", "TEACHER", "STUDENT", "ANONYMOUS"
                ),
                List.of(
                    "all", "school", "school", "denied", "denied", "denied"
                )
            )
        );
    }
}
