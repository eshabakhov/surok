/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.user.RlNamed;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UrAnonymous;
import java.util.List;
import java.util.Set;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * One role list is evaluated against account and target-school assignments.
 * For example, a director in another school cannot use the same local permission.
 *
 * @since 0.0.1
 */
final class PmAssignedTest {

    /**
     * Preserves the scope of each assignment with one expected role list.
     *
     * @param role Account role
     * @param member Whether the account belongs to the target school
     * @param expected Expected access
     */
    @ParameterizedTest
    @CsvSource({
        "ADMIN, false, true", "DIRECTOR, true, true", "DIRECTOR, false, false",
        "STUDENT, true, false", "TEACHER, true, false"
    })
    void respectsTheScopeOfAssignedRoles(
        final Roles.RoleEnum role, final boolean member, final boolean expected
    ) {
        final Roles assigned = () -> List.of(new RlNamed(role));
        final Roles local;
        if (member) {
            local = assigned;
        } else {
            local = List::of;
        }
        MatcherAssert.assertThat(
            "The permission ignored the expected role or its school",
            new PmAssigned(
                assigned, () -> local,
                Set.of(Roles.RoleEnum.ADMIN, Roles.RoleEnum.DIRECTOR)
            ).allows(), Matchers.is(expected)
        );
    }

    /** Grants anonymous access only when that role is explicitly listed. */
    @Test
    void permitsAnExplicitAnonymousRole() {
        MatcherAssert.assertThat(
            "The declared anonymous role was denied",
            new PmAssigned(new UrAnonymous().roles(), Set.of(Roles.RoleEnum.ANONYMOUS)).allows(),
            Matchers.is(true)
        );
    }

    /** An empty list grants access to nobody. */
    @Test
    void deniesAnEmptyRoleList() {
        MatcherAssert.assertThat(
            "An empty role list granted administrator access",
            new PmAssigned(() -> List.of(new RlNamed(Roles.RoleEnum.ADMIN)), Set.of()).allows(),
            Matchers.is(false)
        );
    }

    /** School roles are unavailable without a target school. */
    @Test
    void deniesSchoolRolesWithoutASchool() {
        MatcherAssert.assertThat(
            "A local student role became a global permission",
            new PmAssigned(
                () -> List.of(new RlNamed(Roles.RoleEnum.STUDENT)), Set.of(Roles.RoleEnum.STUDENT)
            ).allows(), Matchers.is(false)
        );
    }
}
