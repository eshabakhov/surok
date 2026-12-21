/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserAccountRole;
import java.util.Locale;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Operation permissions filtered for visitors and printed as a role matrix.
 * For example, every operation has one cell per role with its access scope.
 *
 * @since 0.0.1
 */
final class PermissionsSpringTest {

    /**
     * Rejects protected operations for anonymous visitors.
     *
     * @throws Exception If the document cannot be read
     */
    @Test
    void deniesAnonymousBuildingCreation() throws Exception {
        MatcherAssert.assertThat(
            "An anonymous visitor received building creation permission",
            new PermissionsSpring(
                new OpenApiYaml().operations(), Locale.ROOT
            ).allows("/schools/{school}/buildings", RequestMethod.POST),
            Matchers.is(false)
        );
    }

    /**
     * Uses the operation's declared roles for the selected account.
     *
     * @param role Acting role
     * @param expected Expected access
     * @throws Exception If the document cannot be read
     */
    @ParameterizedTest
    @CsvSource({
        "ADMIN, true", "DIRECTOR, true", "DEPUTY_DIRECTOR, true", "TEACHER, false",
        "STUDENT, false"
    })
    void honorsTheSelectedAccountsRole(final Roles.RoleEnum role, final boolean expected)
        throws Exception {
        MatcherAssert.assertThat(
            "The selected audience received incorrect building creation permission",
            new PermissionsSpring(
                new OpenApiYaml().operations(),
                Locale.forLanguageTag("ru")
            ).selection(new UserAccountRole(37L, role))
                .allows("/schools/{school}/buildings", RequestMethod.POST),
            Matchers.is(expected)
        );
    }
}
