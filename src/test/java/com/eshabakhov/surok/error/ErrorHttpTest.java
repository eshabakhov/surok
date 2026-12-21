/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.error;

import java.util.Map;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Error pages and data formats, including unsupported Accept headers.
 *
 * @since 0.0.1
 */
final class ErrorHttpTest {

    @ParameterizedTest
    @CsvSource(
        {
            "401, Для доступа к этой странице нужно войти в систему.",
            "403, У вас нет прав для просмотра этой страницы.",
            "404, Такой страницы не существует или она была удалена.",
            "500, Не удалось выполнить запрос. Попробуйте ещё раз позднее."
        }
    )
    void printsErrorPage(final int status, final String message) {
        MatcherAssert.assertThat(
            new ErrorHttp(ErrorHttpTest.request("text/html"), HttpStatus.valueOf(status))
                .response().getBody(),
            Matchers.allOf(
                Matchers.containsString(message),
                Matchers.not(Matchers.containsString("class=\"error-code\"")),
                Matchers.containsString("href=\"/css/main.css\""),
                Matchers.containsString("href=\"/css/error.css\""),
                Matchers.containsString("class=\"error-card\""),
                Matchers.containsString("class=\"error-footer\""),
                Matchers.not(Matchers.containsString("th:"))
            )
        );
    }

    @Test
    void pointsToTheExistingLoginPage() {
        MatcherAssert.assertThat(
            new ErrorHttp(ErrorHttpTest.request("text/html"), HttpStatus.UNAUTHORIZED)
                .response().getBody(),
            Matchers.containsString("href=\"/users/login\"")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/vnd.surok.building-v1+json"})
    void printsJsonEnvelope(final String accept) {
        final ResponseEntity<String> response = new ErrorHttp(
            ErrorHttpTest.request(accept), HttpStatus.NOT_FOUND
        ).response();
        MatcherAssert.assertThat(
            Map.of(
                "type", response.getHeaders().getContentType().toString(),
                "body", response.getBody()
            ),
            Matchers.allOf(
                Matchers.hasEntry("type", "application/json;charset=UTF-8"),
                Matchers.hasEntry(
                    "body", "{\"message\":\"Такой страницы не существует или она была удалена.\"}"
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/xml", "application/vnd.surok.cabinet-v1+xml"})
    void printsXmlEnvelope(final String accept) {
        MatcherAssert.assertThat(
            new ErrorHttp(ErrorHttpTest.request(accept), HttpStatus.FORBIDDEN).response().getBody(),
            Matchers.is(
                "<error><message>У вас нет прав для просмотра этой страницы.</message></error>"
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "application/json;q=0.9,text/html;q=0.1",
            "text/html;q=0,*/*;q=0.8"
        }
    )
    void honorsQualityAndExplicitExclusions(final String accept) {
        MatcherAssert.assertThat(
            new ErrorHttp(ErrorHttpTest.request(accept), HttpStatus.CONFLICT)
                .response().getHeaders().getContentType().toString(),
            Matchers.is("application/json;charset=UTF-8")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "image/png", "*/*;q=0"})
    void keepsStatusWithoutAnUnacceptableBody(final String accept) {
        MatcherAssert.assertThat(
            new ErrorHttp(ErrorHttpTest.request(accept), HttpStatus.NOT_ACCEPTABLE).response(),
            Matchers.allOf(
                Matchers.hasProperty("statusCode", Matchers.is(HttpStatus.NOT_ACCEPTABLE)),
                Matchers.hasProperty("body", Matchers.nullValue())
            )
        );
    }

    @Test
    void escapesPublicErrorMessage() {
        MatcherAssert.assertThat(
            new ErrorHttp(
                ErrorHttpTest.request("text/html"), HttpStatus.BAD_REQUEST,
                "<script>alert(1)</script>"
            ).response().getBody(),
            Matchers.allOf(
                Matchers.containsString("&lt;script&gt;alert(1)&lt;/script&gt;"),
                Matchers.not(Matchers.containsString("<script>alert(1)</script>"))
            )
        );
    }

    private static MockHttpServletRequest request(final String accept) {
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT, accept);
        return request;
    }
}
