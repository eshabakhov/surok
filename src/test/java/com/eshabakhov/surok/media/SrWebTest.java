/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UrAcRole;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.web.csrf.DefaultCsrfToken;

/**
 * Browser pages expose subscription navigation according to the acting account.
 * For example, administrators do not receive a personal subscription link.
 *
 * @since 0.0.1
 */
final class SrWebTest {

    /**
     * Keeps the subscription link flag in page metadata.
     *
     * @param role Acting role
     * @param available Expected link availability
     * @throws Exception If the page cannot be printed
     */
    @ParameterizedTest
    @CsvSource({"ADMIN, false", "BASIC_MAKER, true", "TEACHER, true"})
    void exposesSubscriptionAvailability(final Roles.RoleEnum role, final boolean available)
        throws Exception {
        MatcherAssert.assertThat(
            "The page did not expose the expected subscription availability",
            new SrWeb(
                new UrAcRole(role), new CsToken(new DefaultCsrfToken("X-CSRF", "_csrf", "токен"))
            ).print(new MdJson()).print().path("subscriptionAvailable").asText(),
            Matchers.is(Boolean.toString(available))
        );
    }
}
