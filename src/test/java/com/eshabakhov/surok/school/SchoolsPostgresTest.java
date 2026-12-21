/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school;

import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.Sort;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.filter.FilterRequest;
import com.eshabakhov.surok.filter.FiltersRequest;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.page.PageRequest;
import com.eshabakhov.surok.school.input.SchoolInput;
import com.eshabakhov.surok.school.input.SchoolInputName;
import com.eshabakhov.surok.sort.SortRequest;
import com.eshabakhov.surok.sort.SortsRequest;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UsersPostgres;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;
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
 * Test for {@link SchoolsPostgres}.
 *
 * @since 0.0.1
 * @checkstyle NoJavadocForPrivateMethodsCheck (1000 lines)
 * @checkstyle ProhibitFieldsInTestClassesCheck (1000 lines)
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@SuppressWarnings({"PMD.UnusedPrivateMethod", "UnusedMethod"})
final class SchoolsPostgresTest {

    /** Postgres container. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("surok")
        .withUsername("test")
        .withPassword("test");

    /** JOOQ DSL context for executing database queries. */
    private final DSLContext ctx;

    @Autowired
    SchoolsPostgresTest(final DSLContext ctx) {
        this.ctx = ctx;
    }

    /**
     * Gives an administrator access without requiring school membership.
     *
     * @throws Exception If setup or selection fails
     */
    @Test
    void includesUnrelatedSchoolsForAnAdministrator() throws Exception {
        final UserAccount actor = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
        actor.grant(Roles.RoleEnum.ADMIN);
        final School school = this.collection().create(
            new SchoolInputName(new SchoolInput(), "Школа вне членства")
        );
        MatcherAssert.assertThat(
            "An administrator could not access a school outside their memberships",
            List.of(
                actor.schools().contains(school.uid()),
                StreamSupport.stream(actor.schools().iterate().spliterator(), false)
                    .anyMatch(item -> item.uid().equals(school.uid())),
                StreamSupport.stream(
                    actor.schools().selection(
                        new FiltersRequest(Set.of()), new PageRequest(Integer.MAX_VALUE, 1),
                        new SortsRequest(List.of())
                    ).iterate().spliterator(), false
                ).anyMatch(item -> item.uid().equals(school.uid()))
            ), Matchers.contains(true, true, true)
        );
    }

    /** Checks Unicode values are bound as literal data. */
    @Test
    void preservesQuotedUnicodeSchoolNames() throws Exception {
        final String name = String.format(
            "Школа O'Brien '%s'; DROP TABLE school; --",
            java.util.UUID.randomUUID()
        );
        MatcherAssert.assertThat(
            "School creation changed the bound name",
            this.collection().create(new SchoolInputName(new SchoolInput(), name))
            .print(new MediaJson()).print().path("name").asText(),
            Matchers.equalTo(name)
        );
    }

    /** Checks identity lookup preserves quoted Unicode names. */
    @Test
    void findsSchoolsByIdentity() throws Exception {
        final Schools schools = this.collection();
        final String name = String.format("Лицей '%s' OR '1'='1", java.util.UUID.randomUUID());
        MatcherAssert.assertThat(
            "School lookup changed its quoted Unicode name",
            schools.school(
                schools.create(new SchoolInputName(new SchoolInput(), name)).uid()
            ).print(new MediaJson()).print().path("name").asText(),
            Matchers.equalTo(name)
        );
    }

    /** Checks normalization is applied in persistence input. */
    @Test
    void revisesSchoolUsingValidatedInput() throws Exception {
        final Schools schools = this.collection();
        MatcherAssert.assertThat(
            "Revised school name was not normalized",
            schools.revise(
                schools.create(new SchoolInputName(new SchoolInput(), "Школа")).uid(),
                new SchoolInputName(new SchoolInput(), "  Лицей  ")
            ).print(new MediaJson()).print().path("name").asText(),
            Matchers.equalTo("Лицей")
        );
    }

    /** Checks selection excludes soft deleted rows without caller conditions. */
    @Test
    void scopesSchoolSelectionsToActiveRows() throws Exception {
        final Schools schools = this.collection();
        final School removed = schools.create(
            new SchoolInputName(new SchoolInput(), "Удалённая")
        );
        schools.create(new SchoolInputName(new SchoolInput(), "Живая"));
        schools.remove(removed.uid());
        MatcherAssert.assertThat(
            "School selection counted deleted rows",
            schools.selection(
                new FiltersRequest(Set.of()), new PageRequest(1, 1),
                new SortsRequest(List.of())
            ).print(new MediaJson()).print().path("total").asInt(),
            Matchers.equalTo(1)
        );
    }

    /** Checks filtering, descending sorting and pagination share the same scope. */
    @Test
    void filtersAndSortsSchoolPages() throws Exception {
        final Schools schools = this.collection();
        schools.create(new SchoolInputName(new SchoolInput(), "Лицей А"));
        schools.create(new SchoolInputName(new SchoolInput(), "Лицей Я"));
        schools.create(new SchoolInputName(new SchoolInput(), "Школа"));
        MatcherAssert.assertThat(
            "School page ignored its filter or descending order",
            schools.selection(
                new FiltersRequest(Set.of(new FilterRequest("name", "Лицей"))),
                new PageRequest(1, 2), new SortsRequest(
                    List.of(
                        new SortRequest(
                            "name",
                            Sort.Direction.DESC
                        )
                    )
                )
            ).print(new MediaJson()).print().path("items").path(0).path("name").asText(),
            Matchers.equalTo("Лицей А")
        );
    }

    /** Checks updates cannot revive a school through a stale object. */
    @Test
    void rejectsRevisionOfDeletedSchools() throws Exception {
        final Schools schools = this.collection();
        final School school = schools.create(new SchoolInputName(new SchoolInput(), "Школа"));
        schools.remove(school.uid());
        Assertions.assertThrows(
            SchoolNotFoundException.class,
            () -> school.revise(new SchoolInputName(new SchoolInput(), "Лицей")),
            "Deleted school was revised"
        );
    }

    /**
     * Leaves permission decisions to the caller while retaining collection ownership.
     *
     * @throws Exception If persistence fails
     */
    @Test
    void removesSchoolWithinTheScopedCollection() throws Exception {
        final UserAccount actor = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final School school = this.collection().create(
            new SchoolInputName(new SchoolInput(), "Школа в коллекции")
        );
        school.members().add(actor);
        actor.schools().remove(school.uid());
        MatcherAssert.assertThat(
            "The scoped repository did not remove its school",
            this.collection().contains(school.uid()), Matchers.is(false)
        );
    }

    /**
     * Preserves the collection boundary even without operation-level authorization.
     *
     * @throws Exception If setup fails
     */
    @Test
    void rejectsRemovalOutsideTheScopedCollection() throws Exception {
        final UserAccount actor = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final School school = this.collection().create(
            new SchoolInputName(new SchoolInput(), "Чужая школа")
        );
        Assertions.assertThrows(
            SchoolNotFoundException.class, () -> actor.schools().remove(school.uid()),
            "The scoped repository allowed removing an unrelated school"
        );
    }

    /** Checks iteration consistently hides deleted schools. */
    @Test
    void iteratesOnlyActiveSchools() throws Exception {
        final Schools schools = this.collection();
        schools.remove(
            schools.create(new SchoolInputName(new SchoolInput(), "Удалённая")).uid()
        );
        MatcherAssert.assertThat(
            "School iteration exposed deleted rows", schools.iterate(),
            Matchers.emptyIterable()
        );
    }

    /**
     * Prepares a clean collection before each behavioral scenario.
     *
     * @return Empty school collection
     */
    private Schools collection() {
        this.ctx.execute("TRUNCATE TABLE public.school, subject RESTART IDENTITY CASCADE");
        return new SchoolsPostgres(this.ctx);
    }

    /**
     * Configures the disposable database.
     *
     * @param registry Test properties
     */
    @DynamicPropertySource
    private static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.datasource.url", SchoolsPostgresTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", SchoolsPostgresTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", SchoolsPostgresTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }
}
