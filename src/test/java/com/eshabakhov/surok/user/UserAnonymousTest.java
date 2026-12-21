/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Anonymous access with a dedicated role and without account data.
 * For example, an anonymous visitor cannot acquire an administrator role.
 *
 * @since 0.0.1
 */
final class UserAnonymousTest {

    @Test
    void deniesAdministratorAccess() {
        MatcherAssert.assertThat(
            "An anonymous visitor received administrator access",
            new UserAnonymous().roles().contains(Roles.RoleEnum.ADMIN), Matchers.is(false)
        );
    }

    @Test
    void hasTheAnonymousRole() {
        MatcherAssert.assertThat(
            "An anonymous visitor did not have the anonymous role",
            new UserAnonymous().roles().contains(Roles.RoleEnum.ANONYMOUS), Matchers.is(true)
        );
    }

    @Test
    void hasOnlyTheAnonymousRole() {
        MatcherAssert.assertThat(
            "An anonymous visitor had unexpected roles",
            new UserAnonymous().roles().list().stream().map(Role::name).toList(),
            Matchers.contains(Roles.RoleEnum.ANONYMOUS.name())
        );
    }
}
