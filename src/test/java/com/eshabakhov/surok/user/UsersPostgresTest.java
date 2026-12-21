/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Accounts;
import com.eshabakhov.surok.Members;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.page.PageRequest;
import com.eshabakhov.surok.school.SchoolsPostgres;
import com.eshabakhov.surok.school.input.SchoolInput;
import com.eshabakhov.surok.school.input.SchoolInputName;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Verifies parameterized user SQL against PostgreSQL.
 * For example, quoted usernames must remain data during identification.
 *
 * @since 0.0.1
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
final class UsersPostgresTest {

    /** Isolated runtime-version database. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:14-alpine");

    /**
     * Registers an account without granting global privileges.
     *
     * @param ctx Database context
     * @throws Exception If registration fails
     */
    @Test
    void registersWithoutGlobalRoles(@Autowired final DSLContext ctx) throws Exception {
        MatcherAssert.assertThat(
            "Registration granted an account an unsolicited global role",
            new UsersPostgres(ctx).register(
                String.format("Участник-%s", UUID.randomUUID()), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            ).roles().list(),
            Matchers.empty()
        );
    }

    /**
     * Enrollment search returns the registered account even for an existing school member.
     *
     * @param ctx Database context
     * @throws Exception If the account cannot be enrolled or found
     */
    @Test
    void searchesGlobalAccountsFromSchoolMembership(@Autowired final DSLContext ctx)
        throws Exception {
        final String login = UUID.randomUUID().toString();
        final UserAccount admin = new UsersPostgres(ctx).register(
            login, "ValidPassword1!", String.format("%s@example.org", login)
        );
        admin.grant(Roles.RoleEnum.ADMIN);
        final Members members = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Школа")
        ).members();
        members.add(admin, Roles.RoleEnum.TEACHER);
        MatcherAssert.assertThat(
            "The enrollment search returned school positions instead of global roles",
            members.search(login).iterator().next().roles().list().stream().map(Role::name)
                .toList(),
            Matchers.contains(Roles.RoleEnum.ADMIN.name())
        );
    }

    /**
     * Pages global accounts matching the supplied login fragment.
     *
     * @param ctx Database
     * @throws Exception If the accounts cannot be registered
     */
    @Test
    void pagesGlobalAccountsByLogin(@Autowired final DSLContext ctx) throws Exception {
        final Accounts accounts = new UsersPostgres(ctx);
        final String prefix = UUID.randomUUID().toString();
        for (final String suffix : List.of("b", "a")) {
            final String login = String.format("%s-%s", prefix, suffix);
            accounts.register(login, "ValidPassword1!", String.format("%s@example.org", login));
        }
        MatcherAssert.assertThat(
            "The global search returned the wrong account on its second page",
            accounts.selection(Set.of(), prefix, new PageRequest(1, 2))
                .iterate().iterator().next().account().username(),
            Matchers.is(String.format("%s-b", prefix))
        );
    }

    /**
     * Verifies lookup with quoted Unicode input.
     *
     * @param ctx Database context
     */
    @Test
    void identifiesQuotedUnicodeUsernames(@Autowired final DSLContext ctx) throws Exception {
        final String username = String.format("Ученик O'Brien '%s' OR '1'='1", UUID.randomUUID());
        Assertions.assertEquals(
            new UsersPostgres(ctx).register(
                username,
                "ValidPassword1!",
                String.format("%s@example.com", UUID.randomUUID())
            ).uid(),
            new UsersPostgres(ctx).identification(username).uid(),
            "User identification did not bind the supplied username"
        );
    }

    /**
     * Verifies that recent failures trigger the existing lockout rule.
     *
     * @param ctx Database context
     */
    @Test
    void rejectsUsersWithRecentFailedAttempts(@Autowired final DSLContext ctx) throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            String.format("Блокировка %s", UUID.randomUUID()),
            "ValidPassword1!", String.format("%s@example.com", UUID.randomUUID())
        );
        ctx.execute(
            """
                INSERT INTO public.login_attempt (user_id, time, success)
                SELECT ?, CURRENT_TIMESTAMP, false FROM generate_series(1, 6)
                """,
            user.uid()
        );
        Assertions.assertThrows(
            UserLockedException.class,
            () -> new UsersPostgres(ctx).authentication(user.account().username()),
            "Recent login failures did not lock the user"
        );
    }

    /**
     * Verifies that failures outside the lockout window are ignored.
     *
     * @param ctx Database context
     */
    @Test
    void acceptsUsersWithExpiredFailedAttempts(@Autowired final DSLContext ctx) throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            String.format("История %s", UUID.randomUUID()),
            "ValidPassword1!", String.format("%s@example.com", UUID.randomUUID())
        );
        ctx.execute(
            """
                INSERT INTO public.login_attempt (user_id, time, success)
                SELECT ?, CURRENT_TIMESTAMP - INTERVAL '10 minutes', false
                FROM generate_series(1, 6)
                """,
            user.uid()
        );
        Assertions.assertEquals(
            user.uid(),
            new UsersPostgres(ctx).authentication(user.account().username()).uid(),
            "Expired login failures incorrectly locked the user"
        );
    }

    /**
     * Verifies timestamp binding when a user is soft deleted.
     *
     * @param ctx Database context
     */
    @Test
    void excludesRemovedUsersFromIdentification(@Autowired final DSLContext ctx) throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            String.format("Удаление %s", UUID.randomUUID()),
            "ValidPassword1!", String.format("%s@example.com", UUID.randomUUID())
        );
        new UsersPostgres(ctx).deactivate(user.uid());
        Assertions.assertThrows(
            UserNotFoundException.class,
            () -> new UsersPostgres(ctx).identification(user.uid()),
            "Deleted user remained available for identification"
        );
    }

    /**
     * A user may join two schools with separate roles and leave one school.
     *
     * @param ctx Database context
     * @throws Exception If persistence fails
     */
    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void keepsMembershipsAndSchoolRolesIndependent(@Autowired final DSLContext ctx)
        throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
        Assertions.assertFalse(user.schools().iterate().iterator().hasNext());
        final long first = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Первая школа")
        ).uid();
        final long second = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Вторая школа")
        ).uid();
        final UserAccount initial = new PostgresMemberships(ctx, first).add(user);
        initial.grant(Roles.RoleEnum.DIRECTOR);
        final UserAccount other = new PostgresMemberships(ctx, second).add(user);
        initial.revoke(other.grant(Roles.RoleEnum.TEACHER).uid());
        Assertions.assertEquals(
            List.of("DIRECTOR"),
            initial.roles().list().stream().map(Role::name).toList()
        );
        Assertions.assertEquals(
            List.of("TEACHER"),
            other.roles().list().stream().map(Role::name).toList()
        );
        final WebSessions sessions = new WebSessions(ctx, Duration.ofMinutes(30));
        final String token = sessions.open(user.uid(), "", false);
        new PostgresMemberships(ctx, first).remove(user.uid());
        Assertions.assertEquals(
            user.uid(), sessions.resume(token), "Removing membership revoked the session"
        );
        Assertions.assertFalse(user.schools().contains(first));
        Assertions.assertTrue(user.schools().contains(second));
        Assertions.assertEquals(
            user.uid(), new UsersPostgres(ctx).identification(user.uid()).uid()
        );
    }

    /**
     * Creating a school as administrator leaves its roster empty.
     *
     * @param ctx Database context
     * @throws Exception If creation fails
     */
    @Test
    void createsAnEmptyRosterForTheAdministrator(@Autowired final DSLContext ctx) throws Exception {
        final UserAccount creator = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
        creator.grant(Roles.RoleEnum.ADMIN);
        MatcherAssert.assertThat(
            "Creating the school added an unsolicited member",
            creator.schools().create(
                new SchoolInputName(new SchoolInput(), "Школа создателя")
            ).members().iterate(),
            Matchers.emptyIterable()
        );
    }

    /**
     * Student is a school role and cannot be granted globally.
     *
     * @param ctx Database context
     * @throws Exception If user registration fails
     */
    @Test
    void rejectsGlobalStudentRole(@Autowired final DSLContext ctx) throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
        Assertions.assertThrows(
            RoleGrantException.class, () -> user.grant(Roles.RoleEnum.STUDENT)
        );
    }

    /**
     * Deleted accounts cannot remain enabled through a retained security adapter.
     *
     * @param ctx Database context
     * @throws Exception If account creation or deletion fails
     */
    @Test
    void disablesADeletedAccountInTheSecurityAdapter(@Autowired final DSLContext ctx)
        throws Exception {
        final UserAccount user = new UsersPostgres(ctx).register(
            String.format("Удалённый-%s", UUID.randomUUID()), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
        new UsersPostgres(ctx).deactivate(user.uid());
        Assertions.assertFalse(
            new UserAccountAuthenticated(user).isEnabled(),
            "A deleted account remained enabled for authentication"
        );
    }

    /**
     * Account deactivation removes sessions from all browsers and prevents a new login.
     *
     * @param ctx Database context
     * @throws Exception If persistence fails
     */
    @Test
    void deactivationRevokesEverySessionAndPreventsLogin(@Autowired final DSLContext ctx)
        throws Exception {
        final String login = UUID.randomUUID().toString();
        final Accounts accounts = new UsersPostgres(ctx);
        final UserAccount user = accounts.register(
            login, "ValidPassword1!", String.format("%s@example.org", login)
        );
        final WebSessions sessions = new WebSessions(ctx, Duration.ofMinutes(30));
        sessions.open(user.uid(), "", false);
        sessions.open(user.uid(), "", false);
        accounts.deactivate(user.uid());
        Assertions.assertAll(
            () -> Assertions.assertThrows(
                UserNotFoundException.class, () -> accounts.authentication(login)
            ),
            () -> Assertions.assertEquals(
                0, ctx.fetchOne(
                    "SELECT COUNT(*) FROM public.web_session WHERE user_id = ?", user.uid()
                ).get(0, Integer.class),
                "Deactivation retained browser sessions"
            )
        );
    }

    /**
     * Enrollment assigns a school role to an existing account.
     *
     * @param ctx Database context
     * @throws Exception If registration fails
     */
    @Test
    void enrollsAnExistingAccountAsAStudent(@Autowired final DSLContext ctx) throws Exception {
        final Members members = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Гимназия")
        ).members();
        final String login = UUID.randomUUID().toString();
        final UserAccount account = new UsersPostgres(ctx).register(
            login, "ValidPassword1!", String.format("%s@example.org", login)
        );
        members.add(account, Roles.RoleEnum.STUDENT);
        MatcherAssert.assertThat(
            "The enrolled student has incorrect school roles",
            members.identification(account.uid()).roles().list().stream().map(Role::name).toList(),
            Matchers.contains(Roles.RoleEnum.STUDENT.name())
        );
    }

    /**
     * A failed school enrollment leaves the platform account available for login.
     *
     * @param ctx Database context
     * @throws Exception If registration or authentication fails
     */
    @Test
    void preservesTheAccountWhenEnrollmentFails(@Autowired final DSLContext ctx) throws Exception {
        final String login = UUID.randomUUID().toString();
        final Accounts accounts = new UsersPostgres(ctx);
        final UserAccount account = accounts.register(
            login, "ValidPassword1!", String.format("%s@example.org", login)
        );
        Assertions.assertThrows(
            UserNotFoundException.class, () -> new PostgresMemberships(ctx, -1L).add(account)
        );
        Assertions.assertEquals(
            account.uid(), accounts.authentication(login).uid(),
            "Failed enrollment made the platform account unavailable"
        );
    }

    /**
     * Connects Spring to the isolated database and applies migrations.
     *
     * @param registry Spring property registry
     */
    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", UsersPostgresTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", UsersPostgresTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", UsersPostgresTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }
}
