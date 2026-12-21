/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import java.util.Map;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * PostgreSQL account details and the credentials used by Spring Security.
 * For example, accounts retain their stored identity and password hash.
 *
 * @since 0.0.1
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
final class AccountPostgresTest {

    /** Isolated account database. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void preservesAccountIdentityAndAvailability(@Autowired final DSLContext ctx) throws Exception {
        final String name = String.format("Пользователь-%s", UUID.randomUUID());
        final Account account = new AccountPostgres(
            ctx,
            new UsersPostgres(ctx).register(
                name, "ValidPassword1!",
                String.format("%s@example.com", UUID.randomUUID())
            ).uid()
        );
        MatcherAssert.assertThat(
            "The account lost its stored identity or availability",
            Map.of(
                "username", account.username(),
                "alive", account.alive()
            ),
            Matchers.is(
                Map.of(
                    "username", name, "alive", true
                )
            )
        );
    }

    @Test
    void suppliesTheStoredPasswordHashToAuthentication(@Autowired final DSLContext ctx)
        throws Exception {
        final String password = String.format("Пароль-%s!", UUID.randomUUID());
        MatcherAssert.assertThat(
            "The account did not supply the stored hash for password authentication",
            new BCryptPasswordEncoder().matches(
                password,
                new AccountPostgres(
                    ctx,
                    new UsersPostgres(ctx).register(
                        String.format("Учитель-%s", UUID.randomUUID()), password,
                        String.format("%s@example.com", UUID.randomUUID())
                    ).uid()
                ).password()
            ),
            Matchers.is(true)
        );
    }

    /**
     * Apply the application schema to the isolated account database.
     *
     * @param registry Spring properties
     */
    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AccountPostgresTest.POSTGRES::getJdbcUrl);
        registry.add(
            "spring.datasource.username", AccountPostgresTest.POSTGRES::getUsername
        );
        registry.add(
            "spring.datasource.password", AccountPostgresTest.POSTGRES::getPassword
        );
        registry.add("spring.liquibase.enabled", () -> true);
    }
}
