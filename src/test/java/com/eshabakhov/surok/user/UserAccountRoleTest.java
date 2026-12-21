/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.page.PageRequest;
import com.eshabakhov.surok.security.OpenApiYaml;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.access.AccessDeniedException;

/**
 * Representative accounts evaluated by the ordinary domain permissions.
 * For example, a deputy can change school resources but cannot revise the school itself.
 *
 * @since 0.0.1
 */
final class UserAccountRoleTest {

    /**
     * Permits global administration through the account contract.
     *
     * @throws Exception If the operation catalog cannot be read
     */
    @Test
    void permitsAGlobalOperationForTheAdministratorRole() throws Exception {
        final UserAccount actor = new UserAccountRole(Roles.RoleEnum.ADMIN);
        MatcherAssert.assertThat(
            "The representative administrator lost its permitted account",
            actor.permit("Curriculums.create"), Matchers.sameInstance(actor)
        );
    }

    /**
     * A representative school role applies to its own school only.
     *
     * @throws Exception If the school cannot be read
     */
    @Test
    void permitsTheDirectorRoleWithinItsSchool() throws Exception {
        final UserAccount actor = new UserAccountRole(67L, Roles.RoleEnum.DIRECTOR);
        MatcherAssert.assertThat(
            "The representative director could not access its own school",
            actor.permit("Buildings.create", actor.schools().school(67L)),
            Matchers.sameInstance(actor)
        );
    }

    /** A representative director can be listed without credentials. */
    @Test
    void listsTheRepresentativeDirectorInTheSchoolAdministration() throws Exception {
        final UserAccount actor = new UserAccountRole(31L, Roles.RoleEnum.DIRECTOR);
        MatcherAssert.assertThat(
            "The representative account was missing from its school's administration",
            actor.schools().school(actor.uid()).members().selection(
                Set.of(Roles.RoleEnum.DIRECTOR, Roles.RoleEnum.DEPUTY_DIRECTOR), "",
                new PageRequest(15, 1)
            ).iterate().iterator().next().uid(),
            Matchers.is(actor.uid())
        );
    }

    /** Does not grant a school role outside its own school. */
    @Test
    void deniesTheDirectorRoleInAnotherSchool() {
        final UserAccount actor = new UserAccountRole(71L, Roles.RoleEnum.DIRECTOR);
        Assertions.assertThrows(
            AccessDeniedException.class,
            () -> actor.permit(
                "Buildings.create", new UserAccountRole(73L, Roles.RoleEnum.DIRECTOR).schools().school(73L)
            ),
            "The representative director gained permission in another school"
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = Roles.RoleEnum.class, names = "ANONYMOUS", mode = EnumSource.Mode.EXCLUDE
    )
    void appliesSchoolModificationRightsToEveryRole(final Roles.RoleEnum role) throws Exception {
        final UserAccount actor = new UserAccountRole(17L, role);
        MatcherAssert.assertThat(
            "A representative account received incorrect school modification rights",
            new OpenApiYaml().operations().operation("Cabinets.create")
                .permission(actor, actor.schools()).allows(),
            Matchers.is(
                List.of(
                    Roles.RoleEnum.ADMIN, Roles.RoleEnum.DIRECTOR, Roles.RoleEnum.DEPUTY_DIRECTOR
                ).contains(role)
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = Roles.RoleEnum.class, names = "ANONYMOUS", mode = EnumSource.Mode.EXCLUDE
    )
    void appliesSchoolRevisionRightsToEveryRole(final Roles.RoleEnum role) throws Exception {
        final UserAccount actor = new UserAccountRole(29L, role);
        MatcherAssert.assertThat(
            "A representative account received incorrect school revision rights",
            new OpenApiYaml().operations().operation("Schools.revise").permission(
                actor, actor.schools()
            ).allows(),
            Matchers.is(List.of(Roles.RoleEnum.ADMIN, Roles.RoleEnum.DIRECTOR).contains(role))
        );
    }

    @Test
    void rejectsAnUnrelatedSchoolUser() throws Exception {
        MatcherAssert.assertThat(
            "A representative school exposed its director role to an unrelated user",
            new OpenApiYaml().operations().operation("Schools.revise").permission(
                new UserAccountRole(43L, Roles.RoleEnum.STUDENT),
                new UserAccountRole(
                    31L, Roles.RoleEnum.DIRECTOR
                ).schools().iterate().iterator().next()
            ).allows(),
            Matchers.is(false)
        );
    }

    @Test
    void excludesOtherAccountsSchoolsFromItsMemberships() throws Exception {
        final UserAccount actor = new UserAccountRole(
            ThreadLocalRandom.current().nextLong(1L, Long.MAX_VALUE - 1L), Roles.RoleEnum.DIRECTOR
        );
        MatcherAssert.assertThat(
            "A representative account belonged to another account's school",
            new OpenApiYaml().operations().operation("Schools.school").permission(
                actor,
                new UserAccountRole(actor.uid() + 1L, Roles.RoleEnum.DIRECTOR)
                    .schools().iterate().iterator().next().uid()
            ).allows(),
            Matchers.is(false)
        );
    }

    @Test
    void recognizesTheSameAccountThroughItsAuthenticationAdapter() throws Exception {
        final UserAccount actor = new UserAccountRole(53L, Roles.RoleEnum.DEPUTY_DIRECTOR);
        MatcherAssert.assertThat(
            "A representative school lost membership through the authentication adapter",
            new OpenApiYaml().operations().operation("Cabinets.create").permission(
                new UserAccountAuthenticated(actor), actor.schools().iterate().iterator().next()
            ).allows(),
            Matchers.is(true)
        );
    }
}
