/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.media.MediaXml;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Representative account state used to evaluate role permissions.
 * For example, a representative director has no real password or persisted account data.
 *
 * @since 0.0.1
 */
final class AccountFakeTest {

    @ParameterizedTest
    @EnumSource(Roles.RoleEnum.class)
    void neverEnablesARepresentativeForLogin(final Roles.RoleEnum role) {
        MatcherAssert.assertThat(
            "A representative account could be used to log in",
            new AccountFake(role).alive(), Matchers.is(false)
        );
    }

    @Test
    void printsOnlyTheRepresentedRole() {
        MatcherAssert.assertThat(
            "The representative account printed unexpected fields",
            new AccountFake(Roles.RoleEnum.TEACHER).print(new MediaXml("account")).print(),
            Matchers.equalTo("<account><role>TEACHER</role></account>")
        );
    }

    @Test
    void refusesToInventLoginCredentials() {
        Assertions.assertThrows(
            IllegalStateException.class,
            () -> new AccountFake(Roles.RoleEnum.DIRECTOR).username(),
            "A representative account exposed invented login credentials"
        );
    }

    @Test
    void refusesToInventAPassword() {
        Assertions.assertThrows(
            IllegalStateException.class,
            () -> new AccountFake(Roles.RoleEnum.TEACHER).password(),
            "A representative account exposed an invented password"
        );
    }
}
