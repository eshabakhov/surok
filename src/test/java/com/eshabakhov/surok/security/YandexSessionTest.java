/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import java.time.Instant;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.serializer.support.DeserializingConverter;
import org.springframework.core.serializer.support.SerializingConverter;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.web.client.RestTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Session serialization after a Yandex user-info response.
 *
 * @since 0.0.1
 */
@Testcontainers
@DirtiesContext
@SpringBootTest
@AutoConfigureMockMvc
final class YandexSessionTest {

    /** Local accounts shared by authentication and the controller. */
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16");

    @Test
    void restoresTheLocalActorFromAYandexSession(
        @Autowired final MockMvc mvc, @Autowired final DSLContext ctx,
        @Autowired final ClientRegistrationRepository clients
    ) throws Exception {
        final ClientRegistration client = clients.findByRegistrationId("yandex");
        final RestTemplate rest = new RestTemplate();
        final MockRestServiceServer server = MockRestServiceServer.bindTo(rest).build();
        server.expect(
            MockRestRequestMatchers.requestTo(
                client.getProviderDetails().getUserInfoEndpoint().getUri()
            )
        ).andRespond(
            MockRestResponseCreators.withSuccess(
                "{\"default_email\":\"session-user@example.org\"}", MediaType.APPLICATION_JSON
            )
        );
        final YandexOAuth2UserService service = new YandexOAuth2UserService(
            ctx, new DatabaseUserDetailsService(ctx)
        );
        service.setRestOperations(rest);
        final OAuth2User principal = service.loadUser(
            new OAuth2UserRequest(
                client, new OAuth2AccessToken(
                    OAuth2AccessToken.TokenType.BEARER, "test-token", Instant.now(),
                    Instant.now().plusSeconds(60L)
                )
            )
        );
        final OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(
            principal, principal.getAuthorities(), client.getRegistrationId()
        );
        final MockHttpSession session = new MockHttpSession();
        session.setAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
            new DeserializingConverter().convert(
                new SerializingConverter().convert(new SecurityContextImpl(token))
            )
        );
        mvc.perform(
            MockMvcRequestBuilders.get("/schools").accept(MediaType.TEXT_HTML).session(session)
        ).andExpect(MockMvcResultMatchers.status().isOk());
        Assertions.assertInstanceOf(SessionUser.class, principal, "Unexpected OAuth principal");
        server.verify();
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", YandexSessionTest.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", YandexSessionTest.POSTGRES::getUsername);
        registry.add("spring.datasource.password", YandexSessionTest.POSTGRES::getPassword);
        registry.add("spring.liquibase.enabled", () -> true);
    }
}
