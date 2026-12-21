/*
 * В© 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UserAnonymous;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Spring security config.
 *
 * @since 0.0.1
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Permissions policy. */
    private static final String PERMISSIONS = String.join(
        ", ",
        "accelerometer=()",
        "camera=()",
        "geolocation=()",
        "gyroscope=()",
        "microphone=()",
        "payment=()",
        "usb=()"
    );

    /** User details service. */
    private final DatabaseUserDetailsService userdetails;

    /** Website login cookie. */
    private final BrowserLogin login;

    /** Login failure handler. */
    private final LoginFailureHandler failure;

    /** OAuth2 user service that resolves Yandex principal to UserAccountAuthenticated. */
    private final YandexOAuth2UserService oauthservice;

    /** Whether API docs are enabled. */
    @Value("${app.security.docs.enabled:false}")
    private boolean docs;

    /** Whether prometheus endpoint is enabled. */
    @Value("${app.security.prometheus.enabled:false}")
    private boolean prom;

    /** Allowed CORS origins. */
    @Value("${app.security.allowed-origins:}")
    private String origins;

    /**
     * New security configuration.
     *
     * @param userdetails User details service
     * @param database Database for browser sessions
     * @param failure Login failure handler
     * @param server Cookie and inactivity settings
     * @param oauthservice OAuth user service
     * @since 0.0.1
     */
    public SecurityConfig(
        final DatabaseUserDetailsService userdetails,
        final DSLContext database,
        final LoginFailureHandler failure,
        final ServerProperties server,
        final YandexOAuth2UserService oauthservice
    ) {
        this.userdetails = userdetails;
        this.login = new BrowserLogin(database, server, userdetails);
        this.failure = failure;
        this.oauthservice = oauthservice;
    }

    /**
     * Public application routes shared with documentation filtering.
     *
     * @return Anonymous routes
     * @checkstyle NonStaticMethodCheck (2 lines)
     */
    @Bean
    List<String> publicPaths() {
        return List.of(
            "/users/login", "/users/register", "/users", "/favicon.svg", "/css/**",
            "/js/**",
            "/", "/actuator/health", "/actuator/health/**"
        );
    }

    /**
     * Isolates Swagger credentials from website login sessions.
     *
     * @param http Security builder
     * @param encoder Password encoder
     * @param anonymous Public application paths
     * @return Documentation and Try it out security
     * @throws Exception If configuration fails
     */
    @Bean
    @Order(0)
    SecurityFilterChain documentationSecurity(
        final HttpSecurity http, final PasswordEncoder encoder,
        @Qualifier("publicPaths") final List<String> anonymous
    ) throws Exception {
        this.authentication(http, encoder);
        final String[] paths = {
            "/api-docs", "/api-docs/**", "/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**",
        };
        return http.securityMatchers(
            matchers -> matchers.requestMatchers(paths)
                .requestMatchers(new RequestHeaderRequestMatcher("X-Surok-Swagger", "true"))
        ).sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        ).securityContext(
            context -> context.securityContextRepository(
                new RequestAttributeSecurityContextRepository()
            )
        ).anonymous(
            access -> access.principal(new UserAnonymous())
        ).requestCache(AbstractHttpConfigurer::disable).csrf(
            csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
        ).authorizeHttpRequests(
            auth -> {
                if (this.docs) {
                    auth.requestMatchers(paths).permitAll();
                } else {
                    auth.requestMatchers(paths).denyAll();
                }
                auth.requestMatchers(anonymous.toArray(String[]::new)).permitAll();
                if (this.prom) {
                    auth.requestMatchers("/actuator/prometheus").permitAll();
                } else {
                    auth.requestMatchers("/actuator/prometheus").denyAll();
                }
                auth.anyRequest().authenticated();
            }
        ).httpBasic(basic -> basic.authenticationEntryPoint(new SecurityError())).exceptionHandling(
            errors -> errors.authenticationEntryPoint(new SecurityError())
                .accessDeniedHandler(new SecurityError())
        ).headers(
            headers -> headers.addHeaderWriter(
                (request, response) -> {
                    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                    response.addHeader(
                        HttpHeaders.VARY, "Authorization, Cookie, X-Surok-Swagger"
                    );
                    final CsrfToken token = (CsrfToken) request.getAttribute(
                        CsrfToken.class.getName()
                    );
                    if (token != null) {
                        response.setHeader(token.getHeaderName(), token.getToken());
                    }
                }
            )
        ).build();
    }

    /**
     * Security filter chain configuration.
     *
     * @param http HttpSecurity to configure
     * @param encoder Password encoder
     * @param anonymous Public paths
     * @return Configured SecurityFilterChain
     * @throws Exception if configuration fails
     */
    @Bean
    @Order(1)
    SecurityFilterChain webSecurity(
        final HttpSecurity http,
        final PasswordEncoder encoder,
        @Qualifier("publicPaths") final List<String> anonymous
    ) throws Exception {
        final BasicAuthenticationFilter basic = new BasicAuthenticationFilter(
            this.authentication(http, encoder), new SecurityError()
        );
        basic.setAuthenticationConverter(new BasicCredentialsWeb());
        final MediaTypeRequestMatcher wildcard = new MediaTypeRequestMatcher(MediaType.ALL);
        wildcard.setUseEquals(true);
        final MediaTypeRequestMatcher data = new MediaTypeRequestMatcher(
            MediaType.APPLICATION_JSON, MediaType.APPLICATION_XML,
            MediaType.parseMediaType("application/*+json"),
            MediaType.parseMediaType("application/*+xml")
        );
        data.setIgnoredMediaTypes(Set.of(MediaType.ALL));
        return http
            .httpBasic(AbstractHttpConfigurer::disable).securityContext(
                context -> context.securityContextRepository(
                    new RequestAttributeSecurityContextRepository()
                )
            )
            .requestCache(AbstractHttpConfigurer::disable)
            .anonymous(access -> access.principal(new UserAnonymous()))
            .addFilterBefore(this.login, BasicAuthenticationFilter.class)
            .addFilterAt(basic, BasicAuthenticationFilter.class)
            .cors(Customizer.withDefaults()).csrf(
                csrf -> csrf
                    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            ).authorizeHttpRequests(
                auth -> {
                    auth.requestMatchers(anonymous.toArray(String[]::new)).permitAll();
                    if (this.prom) {
                        auth.requestMatchers("/actuator/prometheus").permitAll();
                    } else {
                        auth.requestMatchers("/actuator/prometheus").denyAll();
                    }
                    auth.anyRequest().authenticated();
                }
            ).headers(
                headers -> headers.referrerPolicy(
                    policy -> policy.policy(
                        ReferrerPolicyHeaderWriter.ReferrerPolicy
                            .STRICT_ORIGIN_WHEN_CROSS_ORIGIN
                        )
                    ).frameOptions(frame -> frame.deny()).httpStrictTransportSecurity(
                        hsts -> hsts
                            .includeSubDomains(true)
                            .preload(true)
                            .maxAgeInSeconds(31_536_000L)
                    ).permissionsPolicyHeader(
                        permissions -> permissions.policy(SecurityConfig.PERMISSIONS)
                    )
            ).formLogin(
                form -> form
                    .loginPage("/users/login")
                    .loginProcessingUrl("/login")
                    .successHandler(this.login)
                    .failureHandler(this.failure)
                    .permitAll()
            ).oauth2Login(
                oauth -> oauth
                    .loginPage("/users/login").userInfoEndpoint(
                        endpoint -> endpoint.userService(this.oauthservice)
                    )
                    .successHandler(this.login)
            ).logout(
                logout -> logout
                    .logoutUrl("/logout").addLogoutHandler(this.login)
                    .logoutSuccessUrl("/users/login?logout")
            ).exceptionHandling(
                exceptions -> exceptions.defaultAuthenticationEntryPointFor(
                    new SecurityError(), data
                ).defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/users/login"), wildcard
                ).accessDeniedHandler(new SecurityError())
            )
            .build();
    }

    /**
     * CORS configuration source.
     *
     * @return Configured CorsConfigurationSource
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        final CorsConfiguration config = new CorsConfiguration();
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(
            List.of("Authorization", "Content-Type", "X-CSRF-TOKEN", "version")
        );
        final List<String> allowed = Arrays.stream(this.origins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isBlank())
            .toList();
        if (!allowed.isEmpty()) {
            config.setAllowedOrigins(allowed);
        }
        config.setAllowCredentials(!allowed.isEmpty());
        return request -> config;
    }

    /**
     * PasswordEncoder.
     *
     * @return PasswordEncoder
     * @checkstyle NonStaticMethodCheck (2 lines)
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private AuthenticationManager authentication(
        final HttpSecurity http, final PasswordEncoder encoder
    ) {
        final DaoAuthenticationProvider provider = new DaoAuthenticationProvider(this.userdetails);
        provider.setPasswordEncoder(encoder);
        provider.setHideUserNotFoundExceptions(false);
        final AuthenticationManager manager = new ProviderManager(provider);
        http.getSharedObject(AuthenticationManagerBuilder.class)
            .parentAuthenticationManager(manager);
        return manager;
    }
}
