/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.filter.FiltersRequest;
import com.eshabakhov.surok.media.MediaXml;
import com.eshabakhov.surok.page.PageRequest;
import com.eshabakhov.surok.school.SchoolsPostgres;
import com.eshabakhov.surok.school.input.SchoolInput;
import com.eshabakhov.surok.school.input.SchoolInputName;
import com.eshabakhov.surok.security.OpenApiYaml;
import com.eshabakhov.surok.security.Operations;
import com.eshabakhov.surok.security.OperationsFake;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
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
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * User endpoints authorize each operation using the actor's current roles.
 * For example, a regular user cannot assign the global administrator role.
 *
 * @since 0.0.1
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
final class UserControllerTest {

    /** Isolated database. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine");

    /**
     * Only administrators can open the account form and persist a new account.
     *
     * @param scenario Administrator role and expected response statuses
     * @param ctx Database
     * @param mvc HTTP client
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @CsvSource({"true, 200, 303", "false, 403, 403"})
    void createsIndependentAccountsAsAdministrator(
        final ArgumentsAccessor scenario,
        @Autowired final DSLContext ctx, @Autowired final MockMvc mvc
    ) throws Exception {
        final UsersPostgres accounts = new UsersPostgres(ctx);
        final String login = UUID.randomUUID().toString();
        final UserAccount actor = accounts.register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final boolean admin = scenario.getBoolean(0);
        if (admin) {
            actor.grant(Roles.RoleEnum.ADMIN);
        }
        final UserAccountAuthenticated principal = new UserAccountAuthenticated(actor);
        final MvcResult page = mvc.perform(
            MockMvcRequestBuilders.get("/admin/users/create").accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
        ).andReturn();
        final MvcResult result = mvc.perform(
            MockMvcRequestBuilders.post("/admin/users").accept(MediaType.TEXT_HTML)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", login).param("email", String.format("%s@example.org", login))
                .param("password", "ValidPassword1!").param("confirmPassword", "ValidPassword1!")
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andReturn();
        final MvcResult listed = mvc.perform(
            MockMvcRequestBuilders.get("/admin/users").accept("text/vnd.surok.users-fragment+html")
                .param("filter", String.format("name:%s", login))
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
        ).andReturn();
        final boolean exists = ctx.fetchOne(
            "SELECT id FROM public.\"user\" WHERE username = ?", login
        ) != null;
        MatcherAssert.assertThat(
            "The administrator form or its account creation permission was incorrect",
            List.of(
                page.getResponse().getStatus(), result.getResponse().getStatus(), exists,
                listed.getResponse().getStatus(),
                listed.getResponse().getContentAsString().contains(login),
                "/admin/users?created".equals(result.getResponse().getRedirectedUrl()),
                page.getResponse().getContentAsString().contains("action=\"/admin/users\""),
                exists && accounts.identification(login).roles().list().isEmpty()
                    && !accounts.identification(login).schools().iterate().iterator().hasNext()
            ),
            Matchers.contains(
                scenario.getInteger(1), scenario.getInteger(2), admin, scenario.getInteger(1),
                admin, admin, admin, admin
            )
        );
    }

    /**
     * Exercises the roster form with global, local and insufficient rights.
     *
     * @param scenario Actor and submitted position
     * @param ctx Database
     * @param mvc HTTP client
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @CsvSource(
        {
            "ADMIN, DIRECTOR, 303, 200", "DIRECTOR, STUDENT, 303, 200",
            "TEACHER, STUDENT, 403, 403", "DIRECTOR, ADMIN, 400, 200",
            "DIRECTOR, UNKNOWN, 400, 200"
        }
    )
    void assignsSchoolPositionsFromTheRoster(
        final ArgumentsAccessor scenario,
        @Autowired final DSLContext ctx, @Autowired final MockMvc mvc
    ) throws Exception {
        final UsersPostgres accounts = new UsersPostgres(ctx);
        final String email = String.format("%s@example.org", UUID.randomUUID());
        final UserAccount member = accounts.register(
            UUID.randomUUID().toString(), "ValidPassword1!", email
        );
        final UserAccount actor = accounts.register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        final School school = new SchoolsPostgres(
            ctx
        ).create(new SchoolInputName(new SchoolInput(), "Школа"));
        final Roles.RoleEnum role = Roles.RoleEnum.valueOf(scenario.getString(0));
        final String query;
        if (role == Roles.RoleEnum.ADMIN) {
            query = email;
            actor.grant(role);
        } else {
            query = member.account().username().substring(0, 12);
            school.members().add(actor).grant(role);
        }
        final String path = String.format("/schools/%d/users", school.uid());
        final UserAccountAuthenticated principal = new UserAccountAuthenticated(actor);
        final boolean allowed = role != Roles.RoleEnum.TEACHER;
        final String form = String.format("%s/create", path);
        final MvcResult lookup = mvc.perform(
            MockMvcRequestBuilders.get(form).param("q", query).accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
        ).andReturn();
        MatcherAssert.assertThat(
            "The roster form visibility, authorization or saved position was incorrect",
            List.of(
                mvc.perform(
                    MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML)
                        .with(SecurityMockMvcRequestPostProcessors.user(principal))
                ).andReturn().getResponse().getContentAsString().contains(form),
                lookup.getResponse().getStatus(),
                lookup.getResponse().getContentAsString().contains(member.account().username()),
                mvc.perform(
                    MockMvcRequestBuilders.post(path)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .accept(MediaType.TEXT_HTML).param("login", email)
                        .param("role", scenario.getString(1))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .with(SecurityMockMvcRequestPostProcessors.user(principal))
                ).andReturn().getResponse().getStatus(),
                school.members().contains(member),
                school.members().contains(member)
                    && school.members().identification(member.uid()).roles().list().stream()
                    .anyMatch(assigned -> assigned.name().equals(scenario.getString(1)))
            ),
            Matchers.contains(
                allowed, scenario.getInteger(3), allowed, scenario.getInteger(2),
                scenario.getInteger(2) == 303, scenario.getInteger(2) == 303
            )
        );
    }

    /**
     * The school roster accepts only school positions as its role filter.
     *
     * @param role Non-school or unknown role
     * @param mvc HTTP client
     * @param ctx Database
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "ANONYMOUS", "UNKNOWN"})
    void rejectsInvalidRosterFilters(
        final String role, @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        actor.grant(Roles.RoleEnum.ADMIN);
        MatcherAssert.assertThat(
            "The roster accepted an invalid role filter",
            mvc.perform(
                MockMvcRequestBuilders.get(
                    "/schools/{school}/users", new SchoolsPostgres(ctx).create(
                        new SchoolInputName(new SchoolInput(), "Школа")
                    ).uid()
                ).param("role", role).accept(MediaType.TEXT_HTML).with(
                    SecurityMockMvcRequestPostProcessors.user(
                        new UserAccountAuthenticated(actor)
                    )
                )
            ).andReturn().getResponse().getStatus(),
            Matchers.is(HttpStatus.BAD_REQUEST.value())
        );
    }

    /**
     * Invalid school role requests leave the existing member without a new role.
     *
     * @param scenario Submitted role and expected message
     * @param mvc HTTP client
     * @param ctx Database
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @CsvSource(
        {
            "ADMIN, Only school roles can be assigned within a school",
            "ANONYMOUS, Only school roles can be assigned within a school",
            "UNKNOWN, Unknown school role"
        }
    )
    void rejectsInvalidSchoolRoles(
        final ArgumentsAccessor scenario, @Autowired final MockMvc mvc,
        @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        actor.grant(Roles.RoleEnum.ADMIN);
        final School school = new SchoolsPostgres(
            ctx
        ).create(new SchoolInputName(new SchoolInput(), "Школа"));
        final String role = scenario.getString(0);
        final UserAccountAuthenticated principal = new UserAccountAuthenticated(actor);
        final MvcResult form = mvc.perform(
            MockMvcRequestBuilders.post("/schools/{school}/users", school.uid())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).accept(MediaType.TEXT_HTML)
                .param("login", actor.account().username()).param("role", role)
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
        ).andReturn();
        final boolean enrolled = school.members().contains(actor);
        school.members().add(actor);
        final MvcResult api = mvc.perform(
            MockMvcRequestBuilders.post(
                "/schools/{school}/users/{id}/roles", school.uid(), actor.uid()
            ).contentType("application/vnd.surok.school-role.v1+json")
                .content(String.format("{\"role\":\"%s\"}", role))
                .with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user(principal))
        ).andReturn();
        final ObjectMapper mapper = new ObjectMapper();
        MatcherAssert.assertThat(
            "The form or API lost the role error or persisted an invalid assignment",
            List.of(
                form.getResponse().getStatus(),
                mapper.readTree(form.getResponse().getContentAsString()).path("message").asText(),
                enrolled, api.getResponse().getStatus(),
                mapper.readTree(api.getResponse().getContentAsString()).path("message").asText(),
                school.members().identification(actor.uid()).roles().list()
            ),
            Matchers.contains(
                400, scenario.getString(1), false, 400, scenario.getString(1), List.of()
            )
        );
    }

    /**
     * Live results switch actions after enrollment and school-scoped removal.
     *
     * @param ctx Database
     * @param mvc HTTP client
     * @throws Exception If membership cannot be changed
     */
    @Test
    void refreshesMembershipInLiveSearch(
        @Autowired final DSLContext ctx, @Autowired final MockMvc mvc
    ) throws Exception {
        final UsersPostgres accounts = new UsersPostgres(ctx);
        final String login = UUID.randomUUID().toString();
        final UserAccount member = accounts.register(
            login, "ValidPassword1!", String.format("%s@example.org", login)
        );
        final UserAccount admin = accounts.register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        admin.grant(Roles.RoleEnum.ADMIN);
        final UserAccountAuthenticated principal = new UserAccountAuthenticated(admin);
        final String path = String.format(
            "/schools/%d/users", new SchoolsPostgres(ctx).create(
                new SchoolInputName(new SchoolInput(), "Школа")
            ).uid()
        );
        final String profile = String.format("%s/%d", path, member.uid());
        final MockHttpServletRequestBuilder lookup = MockMvcRequestBuilders.get(
            String.format("%s/create", path)
        ).param("q", login).param("results", "true").accept(MediaType.TEXT_HTML)
            .with(SecurityMockMvcRequestPostProcessors.user(principal));
        MatcherAssert.assertThat(
            "The live search failed to reflect a school membership change",
            List.of(
                mvc.perform(lookup).andReturn().getResponse().getContentAsString()
                    .contains(String.format("data-member=\"%s\"", profile)),
                mvc.perform(
                    MockMvcRequestBuilders.post(path)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("login", login).param("role", "TEACHER").accept(MediaType.TEXT_HTML)
                        .with(SecurityMockMvcRequestPostProcessors.user(principal))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                ).andReturn().getResponse().getStatus(),
                mvc.perform(lookup).andReturn().getResponse().getContentAsString()
                    .contains(String.format("data-remove=\"%s\"", profile)),
                mvc.perform(
                    MockMvcRequestBuilders.delete(profile)
                        .with(SecurityMockMvcRequestPostProcessors.user(principal))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                ).andReturn().getResponse().getStatus(),
                mvc.perform(lookup).andReturn().getResponse().getContentAsString()
                    .contains(String.format("data-member=\"%s\"", profile))
            ),
            Matchers.contains(true, 303, true, 204, true)
        );
    }

    /**
     * Invalid JSON registration returns the documented error envelope.
     *
     * @param mvc HTTP client
     * @throws Exception If the request or JSON parsing fails
     */
    @Test
    void returnsTheDocumentedErrorForInvalidRegistration(@Autowired final MockMvc mvc)
        throws Exception {
        final MvcResult result = mvc.perform(
            MockMvcRequestBuilders.post("/users").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON).content("{}")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andReturn();
        MatcherAssert.assertThat(
            "The registration error departed from its HTTP or JSON contract",
            List.of(
                result.getResponse().getStatus(),
                new ObjectMapper().readTree(
                    result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                )
            ),
            Matchers.contains(
                HttpStatus.BAD_REQUEST.value(),
                new ObjectMapper().readTree("{\"message\":\"Username is required\"}")
            )
        );
    }

    /**
     * Creates an account through the canonical collection path.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If registration fails
     */
    @Test
    void registersAccountWithoutAnApiPrefix(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final String name = UUID.randomUUID().toString();
        final MvcResult result = mvc.perform(
            MockMvcRequestBuilders.post("/users").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON).content(
                    String.format(
                        """
                        {"username":"%s","password":"ValidPassword1!",
                        "email":"%s@example.com"}
                        """,
                        name, name
                    )
                ).with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andReturn();
        final UserAccount created = new UsersPostgres(ctx).identification(name);
        MatcherAssert.assertThat(
            "Registration did not create an account at the canonical user URI",
            List.of(
                String.valueOf(result.getResponse().getStatus()),
                result.getResponse().getHeader("Location"),
                new ObjectMapper().readTree(result.getResponse().getContentAsString())
            ),
            Matchers.contains(
                Matchers.is(String.valueOf(HttpStatus.CREATED.value())),
                Matchers.is(String.format("/users/%d", created.uid())),
                Matchers.is(
                    new ObjectMapper().readTree(
                        String.format(
                            """
                            {"uid":%d,"credentials":{"username":"%s"},
                            "roles":[],
                            "info":{"alive":true},"admin":false}
                            """,
                            created.uid(), name
                        )
                    )
                )
            )
        );
    }

    /**
     * Rejects tariff roles and roles that cannot be assigned globally.
     *
     * @param role Rejected role name
     * @param ctx Database context
     * @param mvc HTTP client
     * @throws Exception If setup or the request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"BASIC_MAKER", "ADVANCED_MAKER", "PRO_MAKER", "ANONYMOUS", "STUDENT"})
    void rejectsUnsupportedGlobalRoleAssignments(
        final String role, @Autowired final DSLContext ctx, @Autowired final MockMvc mvc
    ) throws Exception {
        final UserAccount actor = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        actor.grant(Roles.RoleEnum.ADMIN);
        final UserAccount target = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        MatcherAssert.assertThat(
            "A tariff, anonymous or school role was granted as a global assignment",
            List.of(
                mvc.perform(
                    MockMvcRequestBuilders.post(String.format("/users/%d/roles", target.uid()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"role\":\"%s\"}", role))
                        .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                            SecurityMockMvcRequestPostProcessors.user(
                                new UserAccountAuthenticated(actor)
                            )
                        )
                ).andReturn().getResponse().getStatus(),
                target.roles().list()
            ),
            Matchers.contains(HttpStatus.BAD_REQUEST.value(), List.of())
        );
    }

    /**
     * Prints the registration fields and an empty role collection through the XML medium.
     *
     * @param ctx Database context
     * @throws Exception If registration or printing fails
     */
    @Test
    void preservesTheRegistrationShapeWithNoRoles(@Autowired final DSLContext ctx)
        throws Exception {
        final String name = String.format("Lycée & %s", UUID.randomUUID());
        final UserAccount user = new UsersPostgres(ctx).register(
            name, "ValidPassword1!", String.format("%s@example.org", UUID.randomUUID())
        );
        MatcherAssert.assertThat(
            "The public registration representation lost fields or exposed private account data",
            user.account().print(new MediaXml("account")).print(),
            Matchers.equalTo(
                String.format(
                    String.join(
                        "",
                        "<account uid=\"%d\"><credentials><username>%s</username></credentials>",
                        "<roles></roles><info><alive>true</alive>",
                        "</info><admin>false</admin></account>"
                    ),
                    user.uid(), name.replace("&", "&amp;")
                )
            )
        );
    }

    /**
     * Rejects a regular user's attempt to list global roles.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If request or registration fails
     */
    @Test
    void rejectsRoleListingByARegularUser(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = UserControllerTest.register(ctx);
        MatcherAssert.assertThat(
            "A regular user listed global roles",
            mvc.perform(
                MockMvcRequestBuilders.get("/users/{user}/roles", actor.uid()).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(actor))
                )
            ).andReturn().getResponse().getStatus(),
            Matchers.is(HttpStatus.FORBIDDEN.value())
        );
    }

    /**
     * Rejects a regular user's attempt to assign a global role.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If request or registration fails
     */
    @Test
    void rejectsRoleAssignmentByARegularUser(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = UserControllerTest.register(ctx);
        MatcherAssert.assertThat(
            "A regular user assigned a global role",
            mvc.perform(
                MockMvcRequestBuilders.post("/users/{user}/roles", actor.uid())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"role\":\"ADMIN\"}")
                    .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                        SecurityMockMvcRequestPostProcessors.user(
                            new UserAccountAuthenticated(actor)
                        )
                    )
            ).andReturn().getResponse().getStatus(),
            Matchers.is(HttpStatus.FORBIDDEN.value())
        );
    }

    /**
     * The default roster filter includes a school member without an assigned role.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If storage or the request fails
     */
    @Test
    void includesMembersWithoutPositionsInTheDefaultRoster(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final School school = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Школа состава")
        );
        final UserAccount actor = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        school.members().add(actor, Roles.RoleEnum.STUDENT);
        school.members().add(
            new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            )
        );
        MatcherAssert.assertThat(
            "The default roster omitted the member without a school role",
            mvc.perform(
                MockMvcRequestBuilders.get("/schools/{school}/users", school.uid())
                    .accept(MediaType.TEXT_HTML).with(
                        SecurityMockMvcRequestPostProcessors.user(
                            new UserAccountAuthenticated(actor)
                        )
                    )
            ).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8),
            Matchers.containsString("Роли не назначены")
        );
    }

    /**
     * Denies a profile request outside the visitor's schools.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If storage or the request fails
     */
    @Test
    void deniesAMemberAccessToProfilesInAnotherSchool(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final School school = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Школа профиля")
        );
        final UserAccount actor = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        MatcherAssert.assertThat(
            "A visitor read profiles outside their schools",
            mvc.perform(
                MockMvcRequestBuilders.get(
                    "/schools/{school}/users/{id}", school.uid(), actor.uid()
                ).accept(MediaType.TEXT_HTML).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(actor))
                )
            ).andReturn().getResponse().getStatus(),
            Matchers.is(HttpStatus.FORBIDDEN.value())
        );
    }

    /**
     * Prints a profile's assigned role in the negotiated format.
     *
     * @param format Requested representation
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If storage or the request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"json", "xml"})
    void printsSchoolProfilesInTheRequestedFormat(
        final String format, @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final School school = new SchoolsPostgres(ctx).create(
            new SchoolInputName(new SchoolInput(), "Школа ученика")
        );
        final UserAccount member = new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.org", UUID.randomUUID())
        );
        school.members().add(member, Roles.RoleEnum.STUDENT);
        final String type = String.format("application/vnd.surok.school-user.v1+%s", format);
        final MvcResult result = mvc.perform(
            MockMvcRequestBuilders.get("/schools/{school}/users/{id}", school.uid(), member.uid())
                .accept(type).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(member))
                )
        ).andReturn();
        MatcherAssert.assertThat(
            "The school profile departed from its negotiated representation",
            List.of(
                result.getResponse().getContentType(), result.getResponse().getContentAsString()
            ),
            Matchers.contains(Matchers.startsWith(type), Matchers.containsString("STUDENT"))
        );
    }

    /**
     * Allows an administrator to assign a global role.
     *
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If request or registration fails
     */
    @Test
    void assignsGlobalRoleForAnAdministrator(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = UserControllerTest.register(ctx);
        final UserAccount target = UserControllerTest.register(ctx);
        actor.grant(Roles.RoleEnum.ADMIN);
        final MvcResult result = mvc.perform(
            MockMvcRequestBuilders.post("/users/{user}/roles", target.uid())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ADMIN\"}")
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(actor))
                )
        ).andReturn();
        MatcherAssert.assertThat(
            "An administrator did not create a global role at the canonical URI",
            List.of(
                String.valueOf(result.getResponse().getStatus()),
                result.getResponse().getHeader("Location")
            ),
            Matchers.contains(
                Matchers.is(String.valueOf(HttpStatus.CREATED.value())),
                Matchers.startsWith(String.format("/users/%d/roles/", target.uid()))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void printsGrantedAndListedRolesWithoutReflectiveSerialization(
        final boolean scoped, @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final UserAccount actor = UserControllerTest.register(ctx);
        actor.grant(Roles.RoleEnum.ADMIN);
        final UserAccount target = UserControllerTest.register(ctx);
        for (final Role role : target.roles().list()) {
            target.revoke(role.uid());
        }
        final School school = actor.schools().create(
            new SchoolInputName(new SchoolInput(), "Школа для проверки ролей")
        );
        school.members().add(target);
        final String path;
        final String name;
        final String type;
        final Roles roles;
        if (scoped) {
            path = String.format("/schools/%d/users/%d/roles", school.uid(), target.uid());
            name = "STUDENT";
            type = "application/vnd.surok.school-role.v1+json";
            roles = school.members().identification(target.uid()).roles();
        } else {
            path = String.format("/users/%d/roles", target.uid());
            name = "ADMIN";
            type = MediaType.APPLICATION_JSON_VALUE;
            roles = target.roles();
        }
        final JsonNode empty = new ObjectMapper().readTree(
            mvc.perform(
                MockMvcRequestBuilders.get(path).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(actor))
                )
            ).andReturn().getResponse().getContentAsString()
        );
        final MvcResult granted = mvc.perform(
            MockMvcRequestBuilders.post(path).contentType(type)
                .content(String.format("{\"role\":\"%s\"}", name))
                .with(SecurityMockMvcRequestPostProcessors.csrf()).with(
                    SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(actor))
                )
        ).andReturn();
        final String expected = String.format(
            "{\"uid\":%d,\"name\":\"%s\"}", roles.list().getFirst().uid(), name
        );
        MatcherAssert.assertThat(
            "Role endpoints lost the assignment or its items envelope",
            List.of(
                empty, new ObjectMapper().readTree(granted.getResponse().getContentAsString()),
                new ObjectMapper().readTree(
                    mvc.perform(
                        MockMvcRequestBuilders.get(path).with(
                            SecurityMockMvcRequestPostProcessors.user(
                                new UserAccountAuthenticated(actor)
                            )
                        )
                    ).andReturn().getResponse().getContentAsString()
                )
            ),
            Matchers.contains(
                new ObjectMapper().readTree("{\"items\":[]}"),
                new ObjectMapper().readTree(expected),
                new ObjectMapper().readTree(String.format("{\"items\":[%s]}", expected))
            )
        );
    }

    /**
     * Configures the isolated database.
     *
     * @param registry Spring properties
     */
    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", UserControllerTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", UserControllerTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", UserControllerTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }

    private static UserAccount register(final DSLContext ctx) throws Exception {
        return new UsersPostgres(ctx).register(
            UUID.randomUUID().toString(), "ValidPassword1!",
            String.format("%s@example.com", UUID.randomUUID())
        );
    }

    /**
     * Verifies permission selection at the HTTP boundary.
     *
     * @since 0.0.1
     */
    @Nested
    final class Authorization {

        /**
         * Uses only the permission declared for the requested endpoint.
         *
         * @param operation Operation identifier
         * @param ctx Database context
         * @throws Exception If the operation fails
         */
        @ParameterizedTest
        @ValueSource(
            strings = {
                "SchoolUsers.list", "SchoolUsers.add", "SchoolUsers.attach", "SchoolUsers.remove",
                "SchoolRoles.list", "SchoolRoles.grant", "SchoolRoles.revoke", "SchoolUsers.profile"
            }
        )
        void authorizesOnlyTheRequestedOperation(
            final String operation, @Autowired final DSLContext ctx
        ) throws Exception {
            final UserAccount actor = new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            actor.grant(Roles.RoleEnum.ADMIN);
            final UserAccount target = new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            final School school = new SchoolsPostgres(ctx).create(
                new SchoolInputName(new SchoolInput(), "Школа для проверки доступа")
            );
            school.members().add(target);
            final long assignment = school.members().identification(target.uid())
                .grant(Roles.RoleEnum.STUDENT).uid();
            final Operations catalog = new OpenApiYaml().operations();
            final List<String> checks = new ArrayList<>(1);
            final SchoolMembersHttp controller = new SchoolMembersHttp(
                ctx, new OperationsFake(
                    () -> {
                        checks.add(operation);
                        return List.of(catalog.operation(operation)).iterator();
                    }
                )
            );
            final MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader(HttpHeaders.ACCEPT, "application/*+json");
            switch (operation) {
                case "SchoolUsers.list" -> controller.schoolUsers(
                    school.uid(), new FiltersRequest(Set.of()), new PageRequest(15, 1),
                    request, actor
                );
                case "SchoolUsers.profile" ->
                    controller.member(school.uid(), target.uid(), request, actor);
                case "SchoolUsers.add" ->
                    controller.addSchoolUser(school.uid(), target.uid(), request, actor);
                case "SchoolUsers.attach" -> controller.attachSchoolUser(
                    school.uid(), new ObjectMapper().createObjectNode()
                        .put("login", target.account().username()), request, actor
                );
                case "SchoolUsers.remove" ->
                    controller.removeSchoolUser(school.uid(), target.uid(), actor);
                case "SchoolRoles.list" ->
                    controller.schoolRoles(school.uid(), target.uid(), actor);
                case "SchoolRoles.grant" -> controller.grantSchoolRole(
                    school.uid(), target.uid(),
                    new ObjectMapper().readTree("{\"role\":\"TEACHER\"}"), actor
                );
                case "SchoolRoles.revoke" ->
                    controller.revokeSchoolRole(school.uid(), target.uid(), assignment, actor);
                case null, default -> throw new IllegalArgumentException(operation);
            }
            MatcherAssert.assertThat(
                "The controller required unrelated permissions or repeated authorization",
                checks, Matchers.contains(operation)
            );
        }

        /**
         * Authorizes global account and role operations without nested read permissions.
         *
         * @param operation Operation identifier
         * @param ctx Database context
         * @throws Exception If the operation fails
         */
        @ParameterizedTest
        @ValueSource(
            strings = {"Users.remove", "UserRoles.list", "UserRoles.grant", "UserRoles.revoke"}
        )
        void authorizesOnlyTheRequestedGlobalOperation(
            final String operation, @Autowired final DSLContext ctx
        ) throws Exception {
            final UserAccount actor = new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            actor.grant(Roles.RoleEnum.ADMIN);
            final UserAccount target = new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            if ("UserRoles.revoke".equals(operation)) {
                target.grant(Roles.RoleEnum.ADMIN);
            }
            final Operations catalog = new OpenApiYaml().operations();
            final List<String> checks = new ArrayList<>(1);
            final AccountAdminHttp controller = new AccountAdminHttp(
                ctx, new OperationsFake(
                    () -> {
                        checks.add(operation);
                        return List.of(catalog.operation(operation)).iterator();
                    }
                )
            );
            switch (operation) {
                case "Users.remove" -> controller.remove(target.uid(), actor);
                case "UserRoles.list" -> controller.listRoles(target.uid(), actor);
                case "UserRoles.grant" -> controller.assignRole(
                    target.uid(), new ObjectMapper().readTree("{\"role\":\"ADMIN\"}"), actor
                );
                case "UserRoles.revoke" -> controller.removeRole(
                    target.uid(), target.roles().list().getFirst().uid(), actor
                );
                case null, default -> throw new IllegalArgumentException(operation);
            }
            MatcherAssert.assertThat(
                "The global operation required unrelated permissions or repeated authorization",
                checks, Matchers.contains(operation)
            );
        }

        /**
         * Rejects a new role grant after the caller's assignment or membership is removed.
         *
         * @param change Revoked access
         * @param ctx Database context
         * @param mvc HTTP client
         * @throws Exception If setup or the request fails
         */
        @ParameterizedTest
        @CsvSource({"global", "school", "membership"})
        void deniesRoleChangesAfterAccessIsRevoked(
            final String change, @Autowired final DSLContext ctx, @Autowired final MockMvc mvc
        ) throws Exception {
            final UserAccount actor = new UsersPostgres(ctx).register(
                UUID.randomUUID().toString(), "ValidPassword1!",
                String.format("%s@example.org", UUID.randomUUID())
            );
            final School school = actor.schools().create(
                new SchoolInputName(new SchoolInput(), "Школа после отзыва роли")
            );
            final String path;
            final String type;
            final String name;
            final UserAccount holder;
            if ("global".equals(change)) {
                actor.grant(Roles.RoleEnum.ADMIN);
                path = String.format("/users/%d/roles", actor.uid());
                type = MediaType.APPLICATION_JSON_VALUE;
                name = "ADMIN";
                holder = actor;
            } else {
                path = String.format("/schools/%d/users/%d/roles", school.uid(), actor.uid());
                type = "application/vnd.surok.school-role.v1+json";
                name = "TEACHER";
                holder = school.members().add(actor);
                holder.grant(Roles.RoleEnum.DIRECTOR);
            }
            final UserAccountAuthenticated principal = new UserAccountAuthenticated(actor);
            if ("membership".equals(change)) {
                school.members().remove(actor.uid());
            } else {
                for (final Role role : holder.roles().list()) {
                    holder.revoke(role.uid());
                }
            }
            MatcherAssert.assertThat(
                "A revoked caller granted a role using an existing principal",
                List.of(
                    mvc.perform(
                        MockMvcRequestBuilders.post(path).contentType(type).accept(type)
                            .content(String.format("{\"role\":\"%s\"}", name))
                            .with(SecurityMockMvcRequestPostProcessors.csrf())
                            .with(SecurityMockMvcRequestPostProcessors.user(principal))
                    ).andReturn().getResponse().getStatus(),
                    holder.roles().contains(Roles.RoleEnum.valueOf(name))
                ),
                Matchers.contains(HttpStatus.FORBIDDEN.value(), false)
            );
        }
    }
}
