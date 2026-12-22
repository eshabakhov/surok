/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UsersPostgres;
import com.eshabakhov.surok.user.WebSessions;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.jooq.DSLContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Verifies browser navigation and API authentication after a website session expires.
 *
 * @since 0.0.1
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@AutoConfigureMockMvc
final class ExpiredBrowserSessionTest {

    /** Isolated database for website sessions. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    /**
     * Expired browser sessions must return to the requested page after login.
     *
     * @param accept API representation requested before login
     * @param mvc HTTP client
     * @param ctx Database context
     * @throws Exception If a request fails
     */
    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/xml"})
    void restoresNavigationAfterSessionExpires(
        final String accept, @Autowired final MockMvc mvc, @Autowired final DSLContext ctx
    ) throws Exception {
        final String username = UUID.randomUUID().toString();
        final Cookie expired = new Cookie(
            "SUROK_SESSION",
            new WebSessions(ctx, Duration.ofSeconds(-1L)).open(
                new UsersPostgres(ctx).register(
                    username, "ValidPassword1!", String.format("%s@example.com", username)
                ).uid(),
                "", false
            )
        );
        final URI target = URI.create("/users/profile?tab=schools&name=Day%20one");
        final MvcResult navigation = mvc.perform(
            MockMvcRequestBuilders.get(target).cookie(expired)
                .header("Sec-Fetch-Mode", "navigate").header("Sec-Fetch-Dest", "document")
                .accept("text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        ).andExpect(MockMvcResultMatchers.status().is3xxRedirection())
            .andExpect(MockMvcResultMatchers.header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
            .andExpect(MockMvcResultMatchers.cookie().maxAge("SUROK_SESSION", 0)).andExpect(
                MockMvcResultMatchers.header().string(
                    HttpHeaders.LOCATION,
                    Matchers.oneOf("/users/login", "http://localhost/users/login")
                )
            ).andReturn();
        final MockHttpSession session = (MockHttpSession) navigation.getRequest().getSession(false);
        mvc.perform(
            MockMvcRequestBuilders.get("/users/login").session(session).accept(MediaType.TEXT_HTML)
        ).andExpect(MockMvcResultMatchers.status().isOk()).andExpect(
            MockMvcResultMatchers.content().string(Matchers.containsString("action=\"/login\""))
        );
        mvc.perform(
            MockMvcRequestBuilders.get("/schools/2/schedules").session(session)
                .cookie(expired).accept(accept)
        ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
            .andExpect(MockMvcResultMatchers.content().contentTypeCompatibleWith(accept)).andExpect(
                MockMvcResultMatchers.header().string(
                    HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"Surok\""
                )
            );
        final MvcResult login = mvc.perform(
            MockMvcRequestBuilders.post("/login").session(session)
                .param("username", username)
                .param("password", "ValidPassword1!")
                .with(SecurityMockMvcRequestPostProcessors.csrf())
        ).andExpect(MockMvcResultMatchers.status().is3xxRedirection())
            .andExpect(MockMvcResultMatchers.redirectedUrl(target.toString())).andReturn();
        MatcherAssert.assertThat(
            "The restored profile did not show the signed-in user",
            mvc.perform(
                MockMvcRequestBuilders.get(URI.create(login.getResponse().getRedirectedUrl()))
                    .cookie(login.getResponse().getCookie("SUROK_SESSION"))
                    .accept(MediaType.TEXT_HTML)
            ).andExpect(MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString(),
            Matchers.containsString(username)
        );
    }

    /**
     * Connects Spring to the isolated database and applies migrations.
     *
     * @param registry Spring properties
     */
    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", ExpiredBrowserSessionTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", ExpiredBrowserSessionTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", ExpiredBrowserSessionTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }
}
