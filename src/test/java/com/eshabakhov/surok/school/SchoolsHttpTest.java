/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.school;

import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.page.PageRequest;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.security.OperationsFake;
import com.eshabakhov.surok.user.PostgresMemberships;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UserAccountAuthenticated;
import com.eshabakhov.surok.user.UserAccountPostgres;
import com.eshabakhov.surok.user.UsersPostgres;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * School HTTP negotiation, authorization and mutation behavior.
 *
 * @since 0.0.1
 * @checkstyle NoJavadocForPrivateMethodsCheck (1000 lines)
 * @checkstyle ProhibitFieldsInTestClassesCheck (1000 lines)
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@AutoConfigureMockMvc
@SuppressWarnings({
    "PMD.UnusedPrivateMethod", "UnusedMethod",
    "PMD.UnitTestShouldIncludeAssert", "PMD.UnitTestContainsTooManyAsserts"
})
final class SchoolsHttpTest {

    /** Postgres container. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("surok")
        .withUsername("test")
        .withPassword("test");

    /** Database context. */
    private final DSLContext ctx;

    /** HTTP client with security filters. */
    private final MockMvc mvc;

    @Autowired
    SchoolsHttpTest(final DSLContext ctx, final MockMvc mvc) {
        this.ctx = ctx;
        this.mvc = mvc;
    }

    /**
     * Verifies school formats share a single resource.
     *
     * @param path Request suffix
     * @param resource Representation resource
     * @param format Serialization format
     */
    @ParameterizedTest
    @CsvSource({
        "'', schools.v1, json", "'', schools.v1, xml", "/3, school-v1, json",
        "/3/edit, school-v1, xml"
    })
    void negotiatesVersionedSchoolReads(
        final String path, final String resource,
        final String format
    ) throws Exception {
        this.prepare();
        final String type = String.format("application/vnd.surok.%s+%s", resource, format);
        this.mvc.perform(
            MockMvcRequestBuilders.get(String.format("/schools%s", path)).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            ).accept(type)
        ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.content().contentTypeCompatibleWith(type));
    }

    /** Verifies JSON pagination describes the collection directly. */
    @Test
    void printsCollectionMetadataInJson() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").param("limit", "1").param("offset", "2")
                .accept("application/vnd.surok.schools.v1+json").with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpectAll(
            MockMvcResultMatchers.status().isOk(),
            MockMvcResultMatchers.jsonPath("$.items", Matchers.hasSize(1)),
            MockMvcResultMatchers.jsonPath("$.items[0].id").isNumber(),
            MockMvcResultMatchers.jsonPath("$.limit").value(1),
            MockMvcResultMatchers.jsonPath("$.offset").value(2),
            MockMvcResultMatchers.jsonPath("$.total").value(2),
            MockMvcResultMatchers.jsonPath("$.hasPrev").value(true),
            MockMvcResultMatchers.jsonPath("$.hasNext").value(false),
            MockMvcResultMatchers.jsonPath("$.page").doesNotExist()
        );
    }

    /** Verifies school identifiers and pagination are XML attributes. */
    @Test
    void printsCollectionMetadataInXml() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").param("limit", "1").param("offset", "2")
                .accept("application/vnd.surok.schools.v1+xml").with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpectAll(
            MockMvcResultMatchers.status().isOk(),
            MockMvcResultMatchers.xpath("/schools/school").nodeCount(1),
            MockMvcResultMatchers.xpath("/schools/school/@id").exists(),
            MockMvcResultMatchers.xpath("/schools/school/id").doesNotExist(),
            MockMvcResultMatchers.xpath("/schools/@limit").string("1"),
            MockMvcResultMatchers.xpath("/schools/@offset").string("2"),
            MockMvcResultMatchers.xpath("/schools/@total").string("2"),
            MockMvcResultMatchers.xpath("/schools/@hasPrev").string("true"),
            MockMvcResultMatchers.xpath("/schools/@hasNext").string("false"),
            MockMvcResultMatchers.xpath("/schools/page").doesNotExist()
        );
    }

    /** Verifies fragment pagination and school links use the same metadata as the API. */
    @Test
    void rendersSchoolMetadataIntoFragmentNavigation() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").param("limit", "1").param("offset", "2")
                .accept("text/vnd.surok.schools-fragment+html").with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpectAll(
            MockMvcResultMatchers.status().isOk(),
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("class=\"pagination-btn pagination-prev\""),
                    Matchers.containsString("data-offset=\"1\""),
                    Matchers.containsString("data-id=\"4\""),
                    Matchers.not(Matchers.containsString("NaN"))
                )
            )
        );
    }

    /**
     * Verifies removed school API routes cannot handle authenticated requests.
     *
     * @param path Legacy resource suffix
     * @throws Exception If the HTTP request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "/3"})
    void removesLegacySchoolRoutes(final String path) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(String.format("/api/schools%s", path)).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isNotFound());
    }

    /**
     * Verifies shared navigation keeps the schools link.
     *
     * @param path Page suffix
     */
    @ParameterizedTest
    @ValueSource(strings = {"", "/create", "/3", "/3/edit"})
    void rendersSchoolPagesWithNavigation(final String path) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(String.format("/schools%s", path)).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content()
            .string(Matchers.containsString("href=\"/schools\""))
        );
    }

    /** Verifies the creation page submits to the school collection. */
    @Test
    void rendersTheCreationFormWithTheCanonicalAction() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/create").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(
            MockMvcResultMatchers.content().string(Matchers.containsString("action=\"/schools\""))
        );
    }

    /** Verifies the edit page connects the form to the school resource and its script. */
    @Test
    void rendersTheEditFormWithTheCanonicalAction() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3/edit").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("action=\"/schools/3\""),
                    Matchers.containsString("id=\"school-edit-form\""),
                    Matchers.containsString("src=\"/js/school/school-edit.js\"")
                )
            )
        );
    }

    /** Verifies the old form action cannot update an existing school. */
    @Test
    void rejectsTheLegacySchoolUpdateRoute() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools/3/edit")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("name", "Чужое название").accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpect(MockMvcResultMatchers.status().isMethodNotAllowed());
    }

    /** Verifies the filtered list can be refreshed without the surrounding page. */
    @Test
    void rendersOnlyTheFilteredResultsWhenAFragmentIsRequested() throws Exception {
        this.prepare();
        final String type = "text/vnd.surok.schools-fragment+html";
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").param("filter", "name:Школа №3")
                .accept(type).with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpectAll(
            MockMvcResultMatchers.status().isOk(),
            MockMvcResultMatchers.content().contentTypeCompatibleWith(type),
            MockMvcResultMatchers.header().stringValues(
                HttpHeaders.VARY, Matchers.hasItem(HttpHeaders.ACCEPT)
            ),
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("id=\"schools-results\""),
                    Matchers.containsString("Школа №3"),
                    Matchers.not(Matchers.containsString("Школа №4")),
                    Matchers.not(Matchers.containsString("id=\"school-search\""))
                )
            )
        );
    }

    /** Verifies that the former query parameter no longer selects the fragment. */
    @Test
    void rendersTheFullPageWhenHtmlIsAcceptedWithTheOldFlag() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").param("fragment", "true")
                .accept(MediaType.TEXT_HTML).with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpect(
            MockMvcResultMatchers.content().string(Matchers.containsString("id=\"school-search\""))
        );
    }

    /**
     * Verifies old list aliases no longer return the school collection.
     *
     * @param path Legacy list route
     */
    @ParameterizedTest
    @ValueSource(strings = {"/schools/", "/schools/fragment"})
    void rejectsLegacySchoolListRoutes(final String path) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(path).accept("application/vnd.surok.schools.v1+json").with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().is4xxClientError());
    }

    /** Verifies that the creation form does not serve a second copy of the collection API. */
    @Test
    void rejectsJsonRequestsForTheSchoolCreationForm() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/create").accept(
                "application/vnd.surok.schools.v1+json"
            ).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isNotAcceptable());
    }

    /** Verifies unsupported representations are rejected before database writes. */
    @Test
    void rejectsUnsupportedAcceptBeforeCreatingSchools() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .param("name", "Лишняя").accept("application/pdf")
            .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isNotAcceptable());
        MatcherAssert.assertThat(
            "Rejected school request changed the database",
            this.ctx.fetchCount(org.jooq.impl.DSL.table("school")), Matchers.equalTo(2)
        );
    }

    /**
     * Verifies an unknown identifier never creates a school through PUT.
     *
     * @param id Missing school identifier
     */
    @ParameterizedTest
    @ValueSource(longs = {0, 99_999})
    void rejectsUnknownSchoolUpdatesWithoutCreatingRows(final long id) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.put(String.format("/schools/%d", id))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Лишняя\"}")
            .accept("application/vnd.surok.school-v1+json")
            .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isNotFound());
        MatcherAssert.assertThat(
            "Unknown school update created a row",
            this.ctx.fetchCount(org.jooq.impl.DSL.table("school")), Matchers.equalTo(2)
        );
    }

    /**
     * Verifies JSON creation uses validated input and a canonical Location.
     *
     * @param type Supported JSON media type
     */
    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/vnd.surok.school-v1+json"})
    void createsVersionedSchoolsFromJson(final String type) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools")
            .contentType(type)
            .content("{\"name\":\"  Лицей №42  \"}")
            .accept("application/vnd.surok.school-v1+json")
            .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isCreated()).andExpect(
            MockMvcResultMatchers.header().string(
                "Location",
                Matchers.matchesPattern("/schools/[0-9]+")
            )
        ).andExpect(MockMvcResultMatchers.jsonPath("$.name").value("Лицей №42"));
    }

    /** Verifies the browser navigates to the saved school. */
    @Test
    void redirectsAfterCreatingSchoolsFromForms() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .param("name", "Лицей").accept(MediaType.TEXT_HTML)
            .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isFound()).andExpect(
            MockMvcResultMatchers.header().string(
                "Location",
                Matchers.matchesPattern("/schools/[0-9]+")
            )
        );
    }

    /**
     * Verifies that neither media type can create a school through an old address.
     *
     * @param path Legacy creation route
     * @param type Request media type
     * @param status Expected response status
     */
    @ParameterizedTest
    @CsvSource({
        "/schools/create, application/json, METHOD_NOT_ALLOWED",
        "/schools/create, application/x-www-form-urlencoded, METHOD_NOT_ALLOWED",
        "/schools/, application/json, NOT_FOUND",
        "/schools/, application/x-www-form-urlencoded, NOT_FOUND"
    })
    void rejectsLegacySchoolCreationRoutes(
        final String path, final String type, final HttpStatus status
    ) throws Exception {
        this.prepare();
        final MockHttpServletRequestBuilder request =
            MockMvcRequestBuilders.post(path).contentType(type);
        if (MediaType.APPLICATION_JSON_VALUE.equals(type)) {
            request.content("{\"name\":\"Лицей № 56\"}");
        } else {
            request.param("name", "Лицей № 56");
        }
        this.mvc.perform(
            request.with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().is(status.value()));
    }

    /**
     * Verifies access restrictions for a director.
     *
     * @param path Restricted school page
     */
    @ParameterizedTest
    @ValueSource(strings = {"/schools/4", "/schools/create"})
    void deniesRestrictedSchoolPagesToDirector(final String path) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(path).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.DIRECTOR))
            )
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    /** Verifies staff can list schools to which they belong. */
    @Test
    void restrictsSchoolCollectionsToMemberships() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.DIRECTOR))
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(Matchers.containsString("Школа №3"))
        ).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.not(Matchers.containsString("Школа №4"))
            )
        );
    }

    /** Verifies staff can see their school and nested navigation. */
    @Test
    void allowsReadingOwnSchool() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3").with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.DIRECTOR))
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content()
            .string(Matchers.containsString("href=\"/schools/3/schedules\""))
        );
    }

    /** A student cannot revise a school. */
    @Test
    void deniesSchoolRevisionToStudent() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.put("/schools/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Чужое название\"}")
                .accept("application/vnd.surok.school-v1+json")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(
                        this.principal(Roles.RoleEnum.STUDENT)
                    )
                )
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    /** A director may revise the school to which they belong. */
    @Test
    void revisesSchoolForItsDirector() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.put("/schools/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Новая школа №3\"}")
                .accept("application/vnd.surok.school-v1+json")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(
                        this.principal(Roles.RoleEnum.DIRECTOR)
                    )
                )
        ).andExpect(MockMvcResultMatchers.jsonPath("$.name").value("Новая школа №3"));
    }

    /** An administrator may remove a school through its protected collection. */
    @Test
    void removesSchoolForAnAdministrator() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.delete("/schools/4")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(
                        this.principal(Roles.RoleEnum.ADMIN)
                    )
                )
        ).andExpect(MockMvcResultMatchers.status().isNoContent());
    }

    /**
     * Rejects deletion by school staff or subscribers before changing stored data.
     *
     * @param role Acting role
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @CsvSource({"DIRECTOR", "DEPUTY_DIRECTOR", "STUDENT"})
    void preservesSchoolsWhenRemovalIsForbidden(final Roles.RoleEnum role) throws Exception {
        this.prepare();
        MatcherAssert.assertThat(
            "A non-administrator removed a school",
            List.of(
                this.mvc.perform(
                    MockMvcRequestBuilders.delete("/schools/3")
                        .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                            SecurityMockMvcRequestPostProcessors.user(this.principal(role))
                        )
                ).andReturn().getResponse().getStatus(),
                new SchoolsPostgres(this.ctx).contains(3L)
            ), Matchers.contains(403, true)
        );
    }

    /** A director can add an existing account, assign a role, and remove membership. */
    @Test
    void managesExistingSchoolMembers() throws Exception {
        this.prepare();
        final UserAccountAuthenticated director = this.principal(Roles.RoleEnum.DIRECTOR);
        final UserAccount member = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final String path = String.format("/schools/3/users/%d", member.uid());
        this.mvc.perform(
            MockMvcRequestBuilders.put(path).with(
                SecurityMockMvcRequestPostProcessors.user(director)
            ).with(SecurityMockMvcRequestPostProcessors.csrf())
                .accept("application/vnd.surok.school-user.v1+xml")
        ).andExpect(MockMvcResultMatchers.status().isCreated()).andExpect(
            MockMvcResultMatchers.content().string(
                String.format(
                    "<user id=\"%d\"><username>%s</username><admin>false</admin></user>",
                    member.uid(), member.account().username()
                )
            )
        );
        this.mvc.perform(
            MockMvcRequestBuilders.post(String.format("%s/roles", path))
                .with(SecurityMockMvcRequestPostProcessors.user(director))
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .contentType("application/vnd.surok.school-role.v1+json")
                .accept("application/vnd.surok.school-role.v1+json")
                .content("{\"role\":\"TEACHER\"}")
        ).andExpect(MockMvcResultMatchers.status().isCreated());
        MatcherAssert.assertThat(
            new PostgresMemberships(this.ctx, 3L).identification(member.uid())
                .roles().list().getFirst().name(),
            Matchers.is("TEACHER")
        );
        this.mvc.perform(
            MockMvcRequestBuilders.delete(path).with(
                SecurityMockMvcRequestPostProcessors.user(director)
            ).with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andExpect(MockMvcResultMatchers.status().isNoContent());
        MatcherAssert.assertThat(
            new PostgresMemberships(this.ctx, 3L).contains(member), Matchers.is(false)
        );
        MatcherAssert.assertThat(
            new UsersPostgres(this.ctx).contains(member), Matchers.is(true)
        );
    }

    /** A director can find and attach an existing account by login. */
    @Test
    void attachesExistingAccountByLogin() throws Exception {
        this.prepare();
        final String login = UUID.randomUUID().toString();
        final UserAccount member = new UsersPostgres(this.ctx).register(
            login, "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools/3/users").with(
                SecurityMockMvcRequestPostProcessors.user(
                    this.principal(Roles.RoleEnum.DIRECTOR)
                )
            ).with(SecurityMockMvcRequestPostProcessors.csrf())
                .contentType("application/vnd.surok.school-user.v1+json")
                .accept("application/vnd.surok.school-user.v1+json")
                .content(String.format("{\"login\":\"%s\"}", login))
        ).andExpect(MockMvcResultMatchers.status().isCreated()).andExpect(
            MockMvcResultMatchers.content().json(
                String.format(
                    "{\"id\":%d,\"username\":\"%s\",\"admin\":false}", member.uid(), login
                ), JsonCompareMode.STRICT
            )
        );
        MatcherAssert.assertThat(
            new PostgresMemberships(this.ctx, 3L).contains(member), Matchers.is(true)
        );
    }

    /** A member without the director role cannot add another account. */
    @Test
    void deniesMemberManagementToNonDirectors() throws Exception {
        this.prepare();
        final UserAccountAuthenticated student = this.principal(Roles.RoleEnum.STUDENT);
        final UserAccount target = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        this.mvc.perform(
            MockMvcRequestBuilders.put(
                String.format("/schools/3/users/%d", target.uid())
            ).with(SecurityMockMvcRequestPostProcessors.user(student))
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .accept("application/vnd.surok.school-user.v1+json")
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
        MatcherAssert.assertThat(
            new PostgresMemberships(this.ctx, 3L).contains(target), Matchers.is(false)
        );
    }

    /** A school student may inspect its members through the protected collection. */
    @Test
    void allowsSchoolStudentToReadMembers() throws Exception {
        this.prepare();
        final UserAccountAuthenticated student = this.principal(Roles.RoleEnum.STUDENT);
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3/users")
                .accept("application/vnd.surok.school-users.v1+json")
                .with(SecurityMockMvcRequestPostProcessors.user(student))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().json(
                String.format(
                    "{\"items\":[{\"id\":%d,\"username\":\"%s\",\"admin\":false}]}",
                    student.uid(), student.account().username()
                ), JsonCompareMode.STRICT
            )
        );
    }

    /** Matching both administrative positions yields one account with both local roles. */
    @Test
    void listsAnAdministratorOnceForBothSchoolPositions() throws Exception {
        this.prepare();
        final UserAccountAuthenticated director = this.principal(Roles.RoleEnum.DIRECTOR);
        final PostgresMemberships members = new PostgresMemberships(this.ctx, 3L);
        members.identification(director.uid()).grant(Roles.RoleEnum.DEPUTY_DIRECTOR);
        this.principal(Roles.RoleEnum.TEACHER);
        MatcherAssert.assertThat(
            "The administration selection lost or repeated a school position",
            members.selection(
                Set.of(Roles.RoleEnum.DIRECTOR, Roles.RoleEnum.DEPUTY_DIRECTOR), "",
                new PageRequest(15, 1)
            ).print(new MediaXml("users")).print(),
            Matchers.allOf(
                Matchers.containsString("<name>DIRECTOR</name>"),
                Matchers.containsString("DEPUTY_DIRECTOR</name>"),
                Matchers.not(Matchers.containsString("</user><user"))
            )
        );
    }

    /** Search and school roles determine the total before the second page is selected. */
    @Test
    void pagesMatchingSchoolAccountsInTheRosterFragment() throws Exception {
        this.prepare();
        final UserAccountAuthenticated director = this.principal(Roles.RoleEnum.DIRECTOR);
        for (final String login : List.of("Группа-Zulu", "Группа-Alpha", "Группа-Bravo")) {
            final UserAccount account = new UsersPostgres(this.ctx).register(
                login, "ValidPassword1!", String.format("%s@example.org", UUID.randomUUID())
            );
            new PostgresMemberships(this.ctx, 3L).add(account, Roles.RoleEnum.STUDENT);
        }
        this.principal(Roles.RoleEnum.STUDENT);
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3/users").param("role", "STUDENT")
                .param("filter", "name:ГРУППА-").param("limit", "1").param("offset", "2")
                .accept("text/vnd.surok.school-users-fragment+html")
                .with(SecurityMockMvcRequestPostProcessors.user(director))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("Группа-Bravo"),
                    Matchers.containsString("pagination-next"),
                    Matchers.not(Matchers.containsString("Группа-Alpha")),
                    Matchers.not(Matchers.containsString("Группа-Zulu")),
                    Matchers.not(Matchers.containsString("<html"))
                )
            )
        );
    }

    /** A school profile shows every local position and excludes positions in other schools. */
    @Test
    void displaysOnlyTheTargetMembersLocalPositions() throws Exception {
        this.prepare();
        final UserAccountAuthenticated actor = this.principal(Roles.RoleEnum.STUDENT);
        final UserAccountAuthenticated member = this.principal(Roles.RoleEnum.TEACHER);
        new PostgresMemberships(this.ctx, 3L).identification(member.uid())
            .grant(Roles.RoleEnum.DEPUTY_DIRECTOR);
        final PostgresMemberships other = new PostgresMemberships(this.ctx, 4L);
        other.add(member).grant(Roles.RoleEnum.DIRECTOR);
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3/users/{id}", member.uid())
                .accept(MediaType.TEXT_HTML).with(SecurityMockMvcRequestPostProcessors.user(actor))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString(member.account().username()),
                    Matchers.containsString("Педагог"), Matchers.containsString("Завуч"),
                    Matchers.not(Matchers.containsString(">Директор<")),
                    Matchers.not(Matchers.containsString("Управление ролями"))
                )
            )
        );
    }

    /** Even a global administrator cannot open a nonmember through a school's member URL. */
    @Test
    void rejectsSchoolProfilesForAccountsOutsideThatSchool() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(
                "/schools/4/users/{id}", this.principal(Roles.RoleEnum.STUDENT).uid()
            ).accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isNotFound());
    }

    /** The roster selects teaching roles within the requested school. */
    @Test
    void displaysTeachersAssignedToTheSelectedSchool() throws Exception {
        this.prepare();
        final UserAccountAuthenticated director = this.principal(Roles.RoleEnum.DIRECTOR);
        final UserAccountAuthenticated teacher = this.principal(Roles.RoleEnum.TEACHER);
        final UserAccountAuthenticated student = this.principal(Roles.RoleEnum.STUDENT);
        final PostgresMemberships other = new PostgresMemberships(this.ctx, 4L);
        other.add(student).grant(Roles.RoleEnum.TEACHER);
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/3/users").param("role", "TEACHER")
                .accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(director))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString(teacher.account().username()),
                    Matchers.not(Matchers.containsString(student.account().username()))
                )
            )
        );
    }

    /** A student cannot grant a school role. */
    @Test
    void deniesRoleGrantToStudent() throws Exception {
        this.prepare();
        final UserAccountAuthenticated student = this.principal(Roles.RoleEnum.STUDENT);
        this.mvc.perform(
            MockMvcRequestBuilders.post(
                String.format("/schools/3/users/%d/roles", student.uid())
            ).contentType("application/vnd.surok.school-role.v1+json")
                .accept("application/vnd.surok.school-role.v1+json")
                .content("{\"role\":\"TEACHER\"}")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user(student))
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    /** A member of one school cannot inspect another school's users. */
    @Test
    void deniesReadingAnotherSchoolsMembers() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools/4/users")
                .accept("application/vnd.surok.school-users.v1+json").with(
                    SecurityMockMvcRequestPostProcessors.user(
                        this.principal(Roles.RoleEnum.STUDENT)
                    )
                )
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    /** A new director can manage the school without refreshing their login session. */
    @Test
    void recognizesNewDirectorWithinAnExistingSession() throws Exception {
        this.prepare();
        final UserAccount director = new UsersPostgres(this.ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final RequestPostProcessor session = SecurityMockMvcRequestPostProcessors.user(
            new UserAccountAuthenticated(director)
        );
        new PostgresMemberships(this.ctx, 3L).add(director);
        this.mvc.perform(
            MockMvcRequestBuilders.post("/schools/3/users/{user}/roles", director.uid())
                .contentType("application/vnd.surok.school-role.v1+json")
                .content("{\"role\":\"DIRECTOR\"}")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
                )
        ).andExpect(MockMvcResultMatchers.status().isCreated());
        this.mvc.perform(
            MockMvcRequestBuilders.put(
                "/schools/3/users/{user}", new UsersPostgres(this.ctx).register(
                    UUID.randomUUID().toString(), "ValidPassword1!",
                    String.format("%s@example.org", UUID.randomUUID())
                ).uid()
            ).with(session)
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .accept("application/vnd.surok.school-user.v1+json")
        ).andExpect(MockMvcResultMatchers.status().isCreated());
    }

    /** Verifies mutations require CSRF protection. */
    @Test
    void rejectsSchoolRemovalWithoutCsrf() throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.delete("/schools/3").with(
                SecurityMockMvcRequestPostProcessors.user(this.principal(Roles.RoleEnum.ADMIN))
            )
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    /**
     * Verifies nested XSLT pages accept the printed school model.
     *
     * @param path Page suffix
     */
    @ParameterizedTest
    @ValueSource(strings = {"/subjects", "/classes", "/schedules"})
    void preservesNestedSchoolPages(final String path) throws Exception {
        this.prepare();
        this.mvc.perform(
            MockMvcRequestBuilders.get(String.format("/schools/3%s", path))
                .queryParam("unused", "ignored").with(
                    SecurityMockMvcRequestPostProcessors.user(
                        this.principal(Roles.RoleEnum.DIRECTOR)
                    )
                )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.containsString(
                    String.format("rel=\"canonical\" href=\"https://surok.com/schools/3%s\"", path)
                )
            )
        );
    }

    /** Prepares independent school fixtures before a scenario. */
    private void prepare() {
        this.ctx.execute("TRUNCATE TABLE public.school, subject RESTART IDENTITY CASCADE");
        this.ctx.execute(
            """
            INSERT INTO public.school (id, name, is_deleted)
            VALUES (3, 'Школа №3', false), (4, 'Школа №4', false)
            """
        );
    }

    /**
     * Creates an authenticated wrapper around a persisted school user.
     *
     * @param role User role
     * @return School principal
     * @throws Exception If role creation fails
     */
    private UserAccountAuthenticated principal(final Roles.RoleEnum role) throws Exception {
        final UserAccount user = new UserAccountPostgres(
            this.ctx,
            this.ctx.resultQuery(
                """
                INSERT INTO public."user" (username, password, email)
                VALUES (?, 'secret', ?) RETURNING id
                """,
                UUID.randomUUID().toString(),
                String.format("%s@example.org", UUID.randomUUID())
            ).fetchSingle("id", Long.class)
        );
        new PostgresMemberships(this.ctx, 3L).add(user);
        if (role == Roles.RoleEnum.ADMIN) {
            user.grant(role);
        } else {
            new PostgresMemberships(this.ctx, 3L).identification(user.uid()).grant(role);
        }
        return new UserAccountAuthenticated(user);
    }

    /**
     * Configures the disposable database.
     *
     * @param registry Test properties
     */
    @DynamicPropertySource
    private static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.liquibase.enabled", () -> true);
        registry.add("spring.datasource.url", SchoolsHttpTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", SchoolsHttpTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", SchoolsHttpTest.POSTGRES::getPassword);
    }

    /**
     * Checks authorization before resource navigation and rendering.
     *
     * @since 0.0.1
     */
    @Nested
    final class Authorization {

        /**
         * Renders every representation using the supplied account without a security context.
         *
         * @param format Response format
         * @throws Exception If the request fails
         */
        @ParameterizedTest
        @ValueSource(
            strings = {
                "text/html",
                "application/vnd.surok.school-v1+json",
                "application/vnd.surok.school-v1+xml"
            }
        )
        void authorizesOnlyOnce(final String format) throws Exception {
            SchoolsHttpTest.this.prepare();
            final UserAccount actor = new UsersPostgres(SchoolsHttpTest.this.ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            new PostgresMemberships(SchoolsHttpTest.this.ctx, 3L)
                .add(actor).grant(Roles.RoleEnum.DIRECTOR);
            final Operations catalog = new OpenApiYaml().operations();
            final List<String> checks = new ArrayList<>(1);
            final MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/schools/3"
            );
            request.addHeader(HttpHeaders.ACCEPT, format);
            new SchoolsHttp(
                SchoolsHttpTest.this.ctx, new OperationsFake(
                    () -> {
                        checks.add("permission");
                        return catalog.iterate().iterator();
                    }
                )
            ).school(3L, request, actor);
            MatcherAssert.assertThat(
                "The controller repeated authorization while rendering the school",
                checks.size(), Matchers.is(1)
            );
        }
    }
}
