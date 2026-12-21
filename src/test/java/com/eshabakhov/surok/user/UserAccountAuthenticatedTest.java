/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.security.OperationsFake;
import java.util.ArrayList;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Acting users authorize an operation before exposing their domain navigation.
 * For example, a director may change buildings only within the director's school.
 *
 * @since 0.0.1
 */
final class UserAccountAuthenticatedTest {

    /**
     * Preserves global account roles in the Spring principal.
     *
     * @param role Global role
     */
    @ParameterizedTest
    @EnumSource(
        value = Roles.RoleEnum.class,
        names = "ADMIN"
    )
    void exposesGlobalRolesAsAuthorities(final Roles.RoleEnum role) {
        MatcherAssert.assertThat(
            "The Spring principal lost its global account role",
            new UserAccountAuthenticated(
                new UserAccountRole(role), new OperationsFake(List.of())
            ).getAuthorities(),
            Matchers.contains(new SimpleGrantedAuthority(String.format("ROLE_%s", role.name())))
        );
    }

    /**
     * Keeps school roles outside the Spring authority collection.
     *
     * @param role School role
     */
    @ParameterizedTest
    @EnumSource(
        value = Roles.RoleEnum.class,
        names = {"DIRECTOR", "DEPUTY_DIRECTOR", "TEACHER", "STUDENT"}
    )
    void excludesSchoolRolesFromAuthorities(final Roles.RoleEnum role) {
        MatcherAssert.assertThat(
            "The Spring principal exposed a school role as an authority",
            new UserAccountAuthenticated(
                new UserAccountRole(role), new OperationsFake(List.of())
            ).getAuthorities(),
            Matchers.empty()
        );
    }

    /**
     * Global administrators can start a permitted chain from the same actor.
     *
     * @throws Exception If the operation catalog cannot be read
     */
    @Test
    void permitsAGlobalOperationForAnAdministrator() throws Exception {
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(Roles.RoleEnum.ADMIN), new OpenApiYaml().operations()
        );
        MatcherAssert.assertThat(
            "The global permission lost the acting user",
            actor.permit("Curriculums.create"), Matchers.sameInstance(actor)
        );
    }

    /**
     * School roles cannot grant access to global administration.
     *
     * @throws Exception If the operation catalog cannot be read
     */
    @Test
    void deniesAGlobalOperationForASchoolDirector() throws Exception {
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(Roles.RoleEnum.DIRECTOR), new OpenApiYaml().operations()
        );
        Assertions.assertThrows(
            AccessDeniedException.class, () -> actor.permit("Curriculums.create"),
            "A school director gained global administration rights"
        );
    }

    /**
     * Managers can navigate their school after one permission check.
     *
     * @param role School management role
     * @throws Exception If the operation catalog or school cannot be read
     */
    @ParameterizedTest
    @EnumSource(value = Roles.RoleEnum.class, names = {"DIRECTOR", "DEPUTY_DIRECTOR"})
    void permitsAnOperationWithinTheActorsSchool(final Roles.RoleEnum role) throws Exception {
        final UserAccount account = new UserAccountRole(37L, role);
        MatcherAssert.assertThat(
            "The permitted user lost access to the target school",
            new UserAccountAuthenticated(account, new OpenApiYaml().operations())
                .permit("Buildings.create", account.schools().school(37L))
                .schools().school(37L).uid(),
            Matchers.is(37L)
        );
    }

    /**
     * A director's role does not apply to another school.
     *
     * @throws Exception If the operation catalog cannot be read
     */
    @Test
    void deniesAnOperationInAnotherSchool() throws Exception {
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(41L, Roles.RoleEnum.DIRECTOR), new OpenApiYaml().operations()
        );
        final UserAccount unrelated = new UserAccountRole(43L, Roles.RoleEnum.DIRECTOR);
        Assertions.assertThrows(
            AccessDeniedException.class,
            () -> actor.permit("Buildings.create", unrelated.schools().school(43L)),
            "A director gained access to another school's operation"
        );
    }

    /**
     * Administrators can authorize an operation without target-school membership.
     *
     * @throws Exception If the catalog or target school cannot be read
     */
    @Test
    void permitsAnAdministratorWithoutSchoolMembership() throws Exception {
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(47L, Roles.RoleEnum.ADMIN), new OpenApiYaml().operations()
        );
        MatcherAssert.assertThat(
            "An administrator required a role in the target school",
            actor.permit(
                "Buildings.create", new UserAccountRole(53L, Roles.RoleEnum.DIRECTOR).schools().school(53L)
            ),
            Matchers.sameInstance(actor)
        );
    }

    /**
     * Navigation does not repeat the operation lookup after authorization.
     *
     * @throws Exception If the catalog or target school cannot be read
     */
    @Test
    void checksTheOperationOnlyBeforeNavigation() throws Exception {
        final Operations catalog = new OpenApiYaml().operations();
        final List<String> checks = new ArrayList<>(1);
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(59L, Roles.RoleEnum.DIRECTOR), new OperationsFake(
                () -> {
                    checks.add("permission");
                    return catalog.iterate().iterator();
                }
            )
        );
        actor.permit("Buildings.create", actor.schools().school(59L)).schools().school(59L);
        MatcherAssert.assertThat(
            "Navigation repeated the operation lookup", checks, Matchers.contains("permission")
        );
    }

    /**
     * Missing catalog entries cannot authorize even a global administrator.
     */
    @Test
    void deniesAnOperationAbsentFromTheActorsCatalog() {
        final UserAccount actor = new UserAccountAuthenticated(
            new UserAccountRole(Roles.RoleEnum.ADMIN), new OperationsFake(List.of())
        );
        Assertions.assertThrows(
            IllegalArgumentException.class, () -> actor.permit("Buildings.create"),
            "An operation absent from the actor's catalog was permitted"
        );
    }
}
