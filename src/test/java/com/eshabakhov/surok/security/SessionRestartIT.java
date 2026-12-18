/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import java.io.IOException;
import java.net.CookieManager;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Browser session continuity across two independent runs of the packaged application.
 *
 * @since 0.0.1
 */
@Testcontainers
final class SessionRestartIT {

    /** Database shared by both processes. */
    @Container
    private static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:16");

    /** Protected response when a browser login is invalid. */
    private static final Set<Integer> DENIED = Set.of(302, 401, 403);

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void preservesActiveSessionsAndRejectsExpiredAndLoggedOutSessions() throws Exception {
        final URI base;
        try (ServerSocket socket = new ServerSocket(0)) {
            base = URI.create(String.format("http://127.0.0.1:%d", socket.getLocalPort()));
        }
        final String password = String.format("Aa1!%s", UUID.randomUUID());
        final SessionRestartIT.Browser active = SessionRestartIT.Browser.open(base);
        final SessionRestartIT.Browser expired = SessionRestartIT.Browser.open(base);
        final SessionRestartIT.Browser ended = SessionRestartIT.Browser.open(base);
        final JdbcTemplate store = new JdbcTemplate(
            new DriverManagerDataSource(
                SessionRestartIT.DATABASE.getJdbcUrl(), SessionRestartIT.DATABASE.getUsername(),
                SessionRestartIT.DATABASE.getPassword()
            )
        );
        final ProcessBuilder app = SessionRestartIT.application(base, password);
        final Process first = app.start();
        final String cookie;
        try {
            active.awaitStartup(first);
            active.login(password);
            final String replaced = active.session();
            active.login(password);
            Assertions.assertTrue(SessionRestartIT.DENIED.contains(active.replay(replaced)));
            expired.login(password);
            ended.login(password);
            cookie = ended.session();
            Assertions.assertEquals(302, ended.post("/logout", ended.csrf("/schools")));
        } finally {
            first.destroyForcibly().waitFor();
        }
        final String deadline = """
            SELECT expires_at::text FROM web_session WHERE token_hash=sha256(convert_to(?, 'UTF8'))
            """;
        final String identity = active.session();
        final String original = store.queryForObject(deadline, String.class, identity);
        Assertions.assertEquals(
            1, store.update(
                """
                UPDATE web_session SET expires_at=now()
                WHERE token_hash=sha256(convert_to(?, 'UTF8'))
                """, expired.session()
            )
        );
        final Process second = app.start();
        try {
            active.awaitStartup(second);
            Assertions.assertEquals(
                original, store.queryForObject(deadline, String.class, identity)
            );
            Assertions.assertEquals(200, active.get("/schools").statusCode());
            Assertions.assertTrue(
                SessionRestartIT.DENIED.contains(expired.get("/schools").statusCode())
            );
            Assertions.assertTrue(SessionRestartIT.DENIED.contains(active.replay(cookie)));
            Assertions.assertEquals(200, active.get("/permissions").statusCode());
            store.update(
                """
                DELETE FROM public.user_role
                WHERE user_id=(SELECT id FROM public."user" WHERE username=?)
                """,
                "restart"
            );
            Assertions.assertEquals(403, active.get("/permissions").statusCode());
            store.update("UPDATE public.\"user\" SET deleted=now() WHERE username=?", "restart");
            Assertions.assertTrue(
                SessionRestartIT.DENIED.contains(active.get("/schools").statusCode())
            );
            store.update("UPDATE public.\"user\" SET deleted=NULL WHERE username=?", "restart");
            Assertions.assertTrue(SessionRestartIT.DENIED.contains(active.replay(identity)));
        } finally {
            second.destroyForcibly().waitFor();
        }
    }

    private static ProcessBuilder application(final URI base, final String password) {
        final ProcessBuilder app = new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-jar", "target/surok.jar"
        ).redirectErrorStream(true).redirectOutput(
            ProcessBuilder.Redirect.appendTo(Path.of("target", "session-restart.log").toFile())
        );
        app.environment().put("DB_URL", SessionRestartIT.DATABASE.getJdbcUrl());
        app.environment().put("DB_USERNAME", SessionRestartIT.DATABASE.getUsername());
        app.environment().put("DB_PASSWORD", SessionRestartIT.DATABASE.getPassword());
        app.environment().put("SERVER_PORT", Integer.toString(base.getPort()));
        app.environment().put("SERVER_ADDRESS", base.getHost());
        app.environment().put("APP_SECURITY_SECURE_COOKIE", "false");
        app.environment().put("BOOTSTRAP_ADMIN_ENABLED", "true");
        app.environment().put("BOOTSTRAP_ADMIN_USERNAME", "restart");
        app.environment().put("BOOTSTRAP_ADMIN_PASSWORD", password);
        return app;
    }

    private static final class Browser {

        /** Address shared by both application runs. */
        private final URI base;

        /** Browser cookie storage. */
        private final CookieManager cookies;

        /** HTTP client with redirect following disabled. */
        private final HttpClient client;

        private Browser(final URI base, final CookieManager cookies, final HttpClient client) {
            this.base = base;
            this.cookies = cookies;
            this.client = client;
        }

        static SessionRestartIT.Browser open(final URI base) {
            final CookieManager cookies = new CookieManager();
            return new SessionRestartIT.Browser(
                base, cookies, HttpClient.newBuilder().cookieHandler(cookies).build()
            );
        }

        void awaitStartup(final Process process) {
            final HttpRequest health = this.request("/actuator/health")
                .setHeader("Accept", "application/json").build();
            try (HttpClient probe = HttpClient.newHttpClient()) {
                Awaitility.await().atMost(Duration.ofMinutes(2)).pollInterval(Duration.ofSeconds(1))
                    .ignoreExceptionsInstanceOf(IOException.class).until(
                        () -> {
                            Assertions.assertTrue(process.isAlive(), "Application exited early");
                            return probe.send(health, HttpResponse.BodyHandlers.discarding())
                                .statusCode() == 200;
                        }
                    );
            }
        }

        HttpResponse<String> get(final String path) throws IOException, InterruptedException {
            return this.client.send(
                this.request(path).GET().build(), HttpResponse.BodyHandlers.ofString()
            );
        }

        int post(final String path, final String form) throws IOException, InterruptedException {
            return this.client.send(
                this.request(path).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build(),
                HttpResponse.BodyHandlers.discarding()
            ).statusCode();
        }

        int replay(final String token) throws IOException, InterruptedException {
            try (HttpClient client = HttpClient.newHttpClient()) {
                return client.send(
                    this.request("/schools")
                        .header("Cookie", String.format("SUROK_SESSION=%s", token)).build(),
                    HttpResponse.BodyHandlers.discarding()
                ).statusCode();
            }
        }

        void login(final String password) throws IOException, InterruptedException {
            Assertions.assertEquals(
                302, this.post(
                    "/login", String.format(
                        "username=restart&password=%s&%s",
                        URLEncoder.encode(password, StandardCharsets.UTF_8),
                        this.csrf("/users/login")
                    )
                )
            );
            Assertions.assertEquals(200, this.get("/schools").statusCode());
        }

        String csrf(final String path) throws IOException, InterruptedException {
            final HttpResponse<String> page = this.get(path);
            Assertions.assertEquals(200, page.statusCode());
            final Matcher token = Pattern.compile("name=\"_csrf\"\\s+content=\"([^\"]+)\"")
                .matcher(page.body());
            Assertions.assertTrue(token.find(), "Missing CSRF token");
            return String.format(
                "_csrf=%s", URLEncoder.encode(token.group(1), StandardCharsets.UTF_8)
            );
        }

        String session() {
            return this.cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> "SUROK_SESSION".equals(cookie.getName()))
                .findFirst().orElseThrow()
                .getValue();
        }

        private HttpRequest.Builder request(final String path) {
            return HttpRequest.newBuilder(this.base.resolve(path))
                .timeout(Duration.ofSeconds(10)).header("Accept", "text/html");
        }
    }
}
