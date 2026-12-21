/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.school.SchoolsPostgres;
import com.eshabakhov.surok.school.input.SchoolInput;
import com.eshabakhov.surok.school.input.SchoolInputName;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Public pages and native registration verified through the security filter chain.
 *
 * @since 0.0.1
 * @checkstyle ProhibitFieldsInTestClassesCheck (1000 lines)
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@AutoConfigureMockMvc
@SuppressWarnings({"PMD.UnitTestShouldIncludeAssert", "UnusedMethod"})
final class AuthenticationHttpTest {

    /** Test database. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16");

    /** Database context. */
    private final DSLContext ctx;

    /** HTTP client. */
    private final MockMvc mvc;

    @Autowired
    AuthenticationHttpTest(final DSLContext ctx, final MockMvc mvc) {
        this.ctx = ctx;
        this.mvc = mvc;
    }

    @AfterEach
    void truncateAccounts() {
        this.ctx.query(
            "TRUNCATE TABLE public.school, subject, public.\"user\" RESTART IDENTITY CASCADE"
        ).execute();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/users/login", "/users/register"})
    void rendersPublicPages(final String path) throws Exception {
        this.mvc.perform(MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML))
            .andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
                MockMvcResultMatchers.content().contentTypeCompatibleWith(MediaType.TEXT_HTML)
            ).andExpect(
                MockMvcResultMatchers.content().string(
                    Matchers.not(Matchers.containsString("th:"))
                )
            );
    }

    @ParameterizedTest
    @ValueSource(strings = {"/users/login", "/users/register"})
    void printsAnonymousCsrfToken(final String path) throws Exception {
        final MvcResult result = this.mvc.perform(
            MockMvcRequestBuilders.get(path).accept(MediaType.TEXT_HTML)
        ).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
        final CsrfToken token = (CsrfToken) result.getRequest().getAttribute(
            CsrfToken.class.getName()
        );
        MatcherAssert.assertThat(
            result.getResponse().getContentAsString(),
            Matchers.allOf(
                Matchers.containsString(String.format("value=\"%s\"", token.getToken())),
                Matchers.containsString(
                    String.format("name=\"_csrf_header\" content=\"%s\"", token.getHeaderName())
                )
            )
        );
    }

    @Test
    void directsAnonymousVisitorsToLogin() throws Exception {
        this.mvc.perform(MockMvcRequestBuilders.get("/").accept(MediaType.TEXT_HTML)).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.containsString("class=\"cta\" href=\"/users/login\"")
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        {
            "ADMIN, false, /schools", "STUDENT, false, /schools", "DIRECTOR, true, /schools"
        }
    )
    void selectsAuthenticatedDestination(
        final Roles.RoleEnum role, final boolean school, final String destination
    ) throws Exception {
        final UserAccount user = new UsersPostgres(this.ctx).register(
            "visitor", "ValidPassword1!", "visitor@example.com"
        );
        if (school) {
            new SchoolsPostgres(this.ctx).create(
                new SchoolInputName(new SchoolInput(), "Школа")
            ).members().add(user, role);
        } else if (role == Roles.RoleEnum.ADMIN) {
            user.grant(role);
        }
        this.mvc.perform(
            MockMvcRequestBuilders.get("/").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.user(new UserAccountAuthenticated(user))
            )
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.containsString(String.format("class=\"cta\" href=\"%s\"", destination))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/xml", "*/*;q=0", "invalid"})
    void rejectsUnsupportedRepresentations(final String accept) throws Exception {
        for (final String path : List.of("/", "/users/login", "/users/register")) {
            this.mvc.perform(MockMvcRequestBuilders.get(path).header("Accept", accept))
                .andExpect(MockMvcResultMatchers.status().isNotAcceptable());
        }
    }

    @Test
    void registersAnAccountWithoutRolesAndAllowsLogin() throws Exception {
        this.mvc.perform(this.registration())
            .andExpect(MockMvcResultMatchers.status().isFound()).andExpect(
                MockMvcResultMatchers.redirectedUrl("/users/login?registered")
            );
        final UserAccount created = new UsersPostgres(this.ctx).identification("visitor");
        this.mvc.perform(
            SecurityMockMvcRequestBuilders.formLogin().user("visitor").password("ValidPassword1!")
        ).andExpect(MockMvcResultMatchers.status().isFound()).andExpect(
            MockMvcResultMatchers.redirectedUrl("/schools")
        );
        MatcherAssert.assertThat(
            Map.of("roles", created.roles().list(), "schools", this.schools()),
            Matchers.equalTo(Map.of("roles", List.of(), "schools", 0))
        );
    }

    @Test
    void keepsTheSignedInUserWhenOldBasicCredentialsRemain() throws Exception {
        final UserAccount admin = new UsersPostgres(this.ctx).register(
            "administrator", "ValidPassword1!", "administrator@example.com"
        );
        admin.grant(Roles.RoleEnum.ADMIN);
        new UsersPostgres(this.ctx).register(
            "regular", "ValidPassword1!", "regular@example.com"
        );
        final Cookie initial = this.mvc.perform(
            MockMvcRequestBuilders.post("/login").param("username", "administrator")
                .param("password", "ValidPassword1!")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andExpect(MockMvcResultMatchers.status().isFound()).andReturn()
            .getResponse().getCookie("SUROK_SESSION");
        this.mvc.perform(
            MockMvcRequestBuilders.post("/logout").accept(MediaType.TEXT_HTML)
                .cookie(initial)
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andExpect(MockMvcResultMatchers.status().isFound());
        this.mvc.perform(
            MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML).with(
                SecurityMockMvcRequestPostProcessors.httpBasic(
                    "administrator", "ValidPassword1!"
                )
            )
        ).andExpect(MockMvcResultMatchers.status().isFound()).andExpect(
            MockMvcResultMatchers.redirectedUrlPattern("**/users/login")
        );
        this.mvc.perform(
            MockMvcRequestBuilders.get("/schools").cookie(initial).accept(MediaType.TEXT_HTML)
        ).andExpect(MockMvcResultMatchers.redirectedUrlPattern("**/users/login"));
        final MvcResult second = this.mvc.perform(
            MockMvcRequestBuilders.post("/login").param("username", "regular")
                .param("password", "ValidPassword1!")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andExpect(MockMvcResultMatchers.status().isFound()).andReturn();
        MatcherAssert.assertThat(
            "An old Basic authorization replaced the new browser session",
            this.mvc.perform(
                MockMvcRequestBuilders.get("/users/profile").accept(MediaType.TEXT_HTML)
                    .cookie(second.getResponse().getCookie("SUROK_SESSION")).with(
                        SecurityMockMvcRequestPostProcessors.httpBasic(
                            "administrator", "ValidPassword1!"
                        )
                    )
            ).andReturn().getResponse().getContentAsString(),
            Matchers.allOf(
                Matchers.containsString("regular"),
                Matchers.not(Matchers.containsString("administrator"))
            )
        );
        this.mvc.perform(
            MockMvcRequestBuilders.get(
                "/schools/{school}/buildings",
                new SchoolsPostgres(this.ctx).create(
                    new SchoolInputName(new SchoolInput(), "Школа администратора")
                ).uid()
            ).accept("application/vnd.surok.buildings.v1+json").cookie(
                second.getResponse().getCookie("SUROK_SESSION")
            ).with(
                SecurityMockMvcRequestPostProcessors.httpBasic(
                    "administrator", "ValidPassword1!"
                )
            )
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
    }

    @Test
    void rejectsRegistrationWithoutCsrf() throws Exception {
        this.mvc.perform(
            MockMvcRequestBuilders.post("/users")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", "visitor").param("email", "visitor@example.com")
                .param("password", "ValidPassword1!").param("confirmPassword", "ValidPassword1!")
        ).andExpect(MockMvcResultMatchers.status().isForbidden());
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "username, ab", "email, invalid", "password, weak", "confirmPassword, different"
        }
    )
    void rollsBackInvalidRegistration(final String field, final String value) throws Exception {
        this.mvc.perform(
            this.registration().with(AuthenticationHttpTest.parameter(field, value))
        ).andExpect(MockMvcResultMatchers.status().isBadRequest()).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.allOf(
                    Matchers.containsString("id=\"error-message\" role=\"alert\""),
                    Matchers.containsString("action=\"/users\""),
                    Matchers.not(Matchers.containsString("value=\"ValidPassword1!\"")),
                    Matchers.not(Matchers.containsString("value=\"weak\""))
                )
            )
        );
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @Test
    void rejectsWeakMatchingPasswordsWithoutLeavingSchool() throws Exception {
        this.mvc.perform(
            this.registration().with(AuthenticationHttpTest.parameter("password", "weak"))
                .with(AuthenticationHttpTest.parameter("confirmPassword", "weak"))
        ).andExpect(MockMvcResultMatchers.status().isBadRequest());
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"username", "email"})
    void rejectsDuplicateRegistrationWithoutLeavingSchool(final String field) throws Exception {
        this.mvc.perform(this.registration()).andExpect(MockMvcResultMatchers.status().isFound());
        final MockHttpServletRequestBuilder request = this.registration();
        if ("username".equals(field)) {
            request.with(AuthenticationHttpTest.parameter("email", "other@example.com"));
        } else {
            request.with(AuthenticationHttpTest.parameter("username", "another"));
        }
        this.mvc.perform(request).andExpect(
            MockMvcResultMatchers.status().isBadRequest()
        ).andExpect(
            MockMvcResultMatchers.content().string(
                Matchers.containsString("Пользователь с таким логином или email уже существует")
            )
        );
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @Test
    void checksAcceptBeforeRegistration() throws Exception {
        this.mvc.perform(this.registration().accept(MediaType.APPLICATION_JSON))
            .andExpect(MockMvcResultMatchers.status().isNotAcceptable());
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @Test
    void rejectsUnsupportedRegistrationFormat() throws Exception {
        this.mvc.perform(
            this.registration().contentType(MediaType.APPLICATION_XML).content("<account/>")
        ).andExpect(MockMvcResultMatchers.status().isUnsupportedMediaType());
        MatcherAssert.assertThat(this.schools(), Matchers.equalTo(0));
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AuthenticationHttpTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", AuthenticationHttpTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", AuthenticationHttpTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }

    private static RequestPostProcessor parameter(final String name, final String value) {
        return request -> {
            request.setParameter(name, value);
            return request;
        };
    }

    private MockHttpServletRequestBuilder registration() {
        return MockMvcRequestBuilders.post("/users")
            .accept(MediaType.TEXT_HTML).contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .with(SecurityMockMvcRequestPostProcessors.csrf())
            .param("username", "visitor").param("email", "visitor@example.com")
            .param("password", "ValidPassword1!").param("confirmPassword", "ValidPassword1!");
    }

    private int schools() {
        return this.ctx.fetchCount(DSL.table("public.school"));
    }
}
