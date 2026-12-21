/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UserAccount;
import java.util.List;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Profile navigation and removed resources verified through the security filter chain.
 *
 * @since 0.0.1
 * @checkstyle ProhibitFieldsInTestClassesCheck (1000 lines)
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@AutoConfigureMockMvc
@SuppressWarnings({"PMD.UnitTestShouldIncludeAssert", "UnusedMethod"})
final class AccountHttpTest {

    /** Test database. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16");

    /** Database context. */
    private final DSLContext ctx;

    /** HTTP client. */
    private final MockMvc mvc;

    @Autowired
    AccountHttpTest(final DSLContext ctx, final MockMvc mvc) {
        this.ctx = ctx;
        this.mvc = mvc;
    }

    /**
     * A manager can revoke one local position through the member profile.
     *
     * @param role Manager role
     * @throws Exception If assignment or the request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "DIRECTOR"})
    void managesIndividualPositionsFromTheProfile(final String role) throws Exception {
        final UserAccountAuthenticated manager = this.user();
        if ("ADMIN".equals(role)) {
            manager.grant(Roles.RoleEnum.ADMIN);
        } else {
            new PostgresMemberships(this.ctx, 1L).add(manager, Roles.RoleEnum.DIRECTOR);
        }
        final UserAccountAuthenticated member = this.user(1L);
        final UserAccount local = new PostgresMemberships(
            this.ctx, 1L
        ).identification(member.uid());
        final long assignment = local.grant(Roles.RoleEnum.DEPUTY_DIRECTOR).uid();
        final UserAccount other = new PostgresMemberships(this.ctx, 2L).add(member);
        other.grant(Roles.RoleEnum.DEPUTY_DIRECTOR);
        final String path = String.format("/schools/1/users/%d", member.uid());
        final String removal = String.format("%s/roles/%d", path, assignment);
        this.mvc.perform(
            MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(manager))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString(String.format("data-revoke=\"%s\"", removal)),
                    Matchers.containsString("data-role=\"TEACHER\""),
                    Matchers.not(Matchers.containsString("data-role=\"STUDENT\""))
                )
            )
        );
        this.mvc.perform(
            MockMvcRequestBuilders.delete(removal).with(SecurityMockMvcRequestPostProcessors.csrf())
                .with(SecurityMockMvcRequestPostProcessors.user(manager))
        ).andExpect(MockMvcResultMatchers.status().isNoContent());
        MatcherAssert.assertThat(
            "Revocation affected unrelated positions or retained the revoked assignment",
            List.of(
                local.roles().contains(Roles.RoleEnum.STUDENT),
                local.roles().contains(Roles.RoleEnum.DEPUTY_DIRECTOR),
                other.roles().contains(Roles.RoleEnum.DEPUTY_DIRECTOR)
            ), Matchers.contains(true, false, true)
        );
    }

    @BeforeEach
    void insertSchoolContext() {
        this.ctx.execute(
            "INSERT INTO public.school (id, name) VALUES (1, 'Своя школа'), (2, 'Чужая школа')"
        );
        this.ctx.execute(
            """
            INSERT INTO public.schedule (id, school_id, name, is_deleted)
            VALUES (10, 1, 'Учебный год', false), (11, 1, 'Архив', true),
                (20, 2, 'Чужое расписание', false)
            """
        );
    }

    @AfterEach
    void truncateAccounts() {
        this.ctx.execute(
            "TRUNCATE TABLE public.school, subject, public.\"user\" RESTART IDENTITY CASCADE"
        );
    }

    /**
     * Administrator follows the list card to a different account's school roles.
     *
     * @throws Exception If the account cannot be displayed
     */
    @Test
    void opensTheSelectedUsersProfile() throws Exception {
        final UserAccountAuthenticated admin = this.user();
        admin.grant(Roles.RoleEnum.ADMIN);
        final UserAccountAuthenticated student = this.user(1L);
        final String path = String.format("/admin/users/%d", student.uid());
        this.mvc.perform(
            MockMvcRequestBuilders.get("/admin/users")
                .param("filter", String.format("name:%s", student.getName()))
                .accept("text/vnd.surok.users-fragment+html")
                .with(SecurityMockMvcRequestPostProcessors.user(admin))
        ).andExpect(MockMvcResultMatchers.content().string(Matchers.containsString(path)));
        this.mvc.perform(
            MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(admin))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString(student.getName()),
                    Matchers.containsString("Своя школа"),
                    Matchers.containsString("Ученик"),
                    Matchers.not(Matchers.containsString("Чужая школа"))
                )
            )
        );
        this.mvc.perform(
            MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(student))
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
        this.mvc.perform(
            MockMvcRequestBuilders.get("/admin/users/999999").accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(admin))
        ).andExpect(MockMvcResultMatchers.status().isNotFound());
    }

    @Test
    void requiresAuthentication() throws Exception {
        this.mvc.perform(MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML))
            .andExpect(MockMvcResultMatchers.status().isFound()).andExpect(
                MockMvcResultMatchers.redirectedUrl("http://localhost/users/login")
            );
    }

    /**
     * Keeps removed subscription resources unavailable to authenticated accounts.
     *
     * @param method HTTP method
     * @param path Removed resource path
     * @param status Expected rejection status
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @CsvSource({
        "GET, /users/subscription, 405", "POST, /users/subscription/checkout, 404",
        "POST, /users/subscription/cancel, 404"
    })
    void excludesSubscriptionResources(
        final HttpMethod method, final String path, final int status
    ) throws Exception {
        final UserAccountAuthenticated user = this.user(1L);
        final MockHttpServletRequestBuilder request;
        if (HttpMethod.GET.equals(method)) {
            request = MockMvcRequestBuilders.get(path)
                .with(SecurityMockMvcRequestPostProcessors.user(user));
        } else {
            request = this.form(path, user);
        }
        this.mvc.perform(request.accept(MediaType.TEXT_HTML).param("plan", "PRO"))
            .andExpect(MockMvcResultMatchers.status().is(status));
    }

    @Test
    void printsProfileAndSchoolNavigationWithoutSecrets() throws Exception {
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(this.user(1L))
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("Информация об аккаунте"),
                    Matchers.containsString("STUDENT"),
                    Matchers.containsString("href=\"/schools/1\""),
                    Matchers.containsString("href=\"/schools/1/schedules/10\""),
                    Matchers.not(Matchers.containsString("href=\"/users/subscription\"")),
                    Matchers.containsString("action=\"/logout\""),
                    Matchers.not(Matchers.containsString("Архив")),
                    Matchers.not(Matchers.containsString("Чужое расписание")),
                    Matchers.not(Matchers.containsString("ValidPassword1!")),
                    Matchers.not(Matchers.containsString("$2a$")),
                    Matchers.not(Matchers.containsString("th:"))
                )
            )
        );
    }

    /**
     * Preserves Unicode initials and the empty-name fallback in the profile avatar.
     *
     * @param name Account name
     * @param initial Expected avatar text
     * @throws Exception If the profile cannot be rendered
     */
    @ParameterizedTest
    @CsvSource({"соколова, С", "élise, &Eacute;", "ßeta, SS", "😀лицей, &#128512;", "'', U"})
    void printsTheCompleteProfileInitial(final String name, final String initial) throws Exception {
        final UserAccountAuthenticated user = this.user(1L);
        this.ctx.execute("UPDATE public.\"user\" SET username = ? WHERE id = ?", name, user.uid());
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(user)
            )
        ).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.matchesPattern(
                    String.format(
                        "(?s).*class=\"profile-avatar\">\\s*<span>\\s*%s\\s*</span>.*", initial
                    )
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void printsProfileWithoutSchool(final boolean admin) throws Exception {
        final UserAccountAuthenticated user = this.user();
        if (admin) {
            user.grant(Roles.RoleEnum.ADMIN);
        }
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(user)
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString(user.getUsername()),
                    Matchers.not(Matchers.containsString("/schools//")),
                    Matchers.not(Matchers.containsString("href=\"/schools/1\""))
                )
            )
        );
    }

    @Test
    void printsEmptyRoles() throws Exception {
        final UserAccountAuthenticated user = this.user(1L);
        this.ctx.execute("DELETE FROM public.user_role WHERE user_id = ?", user.uid());
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(user)
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(Matchers.containsString("Нет ролей"))
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void protectsLogout(final boolean protectedform) throws Exception {
        final UserAccountAuthenticated user = this.user(1L);
        final MockHttpServletRequestBuilder request;
        if (protectedform) {
            request = this.form("/logout", user).accept(MediaType.TEXT_HTML);
        } else {
            request = MockMvcRequestBuilders.post("/logout")
                .with(SecurityMockMvcRequestPostProcessors.user(user));
        }
        final int status;
        if (protectedform) {
            status = 302;
        } else {
            status = 403;
        }
        this.mvc.perform(request).andExpect(MockMvcResultMatchers.status().is(status));
    }

    /**
     * Rejects unsupported profile representations.
     *
     * @param accept Unsupported Accept header
     * @throws Exception If the request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/xml", "*/*;q=0", "invalid"})
    void rejectsUnsupportedProfileRepresentations(final String accept) throws Exception {
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").header("Accept", accept)
                .with(SecurityMockMvcRequestPostProcessors.user(this.user(1L)))
        ).andExpect(MockMvcResultMatchers.status().isNotAcceptable());
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AccountHttpTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", AccountHttpTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", AccountHttpTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }

    private UserAccountAuthenticated user() throws Exception {
        final String name = UUID.randomUUID().toString();
        return new UserAccountAuthenticated(
            new UsersPostgres(this.ctx).register(
                name, "ValidPassword1!", String.format("%s@example.com", name)
            )
        );
    }

    private UserAccountAuthenticated user(final long school) throws Exception {
        final UserAccountAuthenticated account = this.user();
        new PostgresMemberships(this.ctx, school).add(account, Roles.RoleEnum.STUDENT);
        return account;
    }

    private MockHttpServletRequestBuilder form(
        final String path, final UserAccountAuthenticated user
    ) throws Exception {
        final MvcResult page = this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML)
                .with(SecurityMockMvcRequestPostProcessors.user(user))
        ).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
        final CsrfToken token = (CsrfToken) page.getRequest().getAttribute(
            CsrfToken.class.getName()
        );
        return MockMvcRequestBuilders.post(path)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .cookie(page.getResponse().getCookies())
            .param(token.getParameterName(), token.getToken())
            .with(SecurityMockMvcRequestPostProcessors.user(user));
    }
}
