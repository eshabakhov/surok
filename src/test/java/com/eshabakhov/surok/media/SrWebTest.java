/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import com.eshabakhov.surok.security.CsToken;
import com.eshabakhov.surok.user.Roles;
import com.eshabakhov.surok.user.UrAcRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.web.csrf.DefaultCsrfToken;

/**
 * Browser pages expose the actor and CSRF protection.
 * For example, all roles share the same page envelope.
 *
 * @since 0.0.1
 */
final class SrWebTest {

    /**
     * Prints only the actor and CSRF protection in the page envelope.
     *
     * @param role Acting role
     * @throws Exception If the page cannot be printed
     */
    @ParameterizedTest
    @EnumSource(value = Roles.RoleEnum.class, names = {"ADMIN", "TEACHER", "STUDENT"})
    void printsTheActorAndCsrfProtection(final Roles.RoleEnum role) throws Exception {
        MatcherAssert.assertThat(
            "The page envelope lost the actor, CSRF protection or included obsolete state",
            new SrWeb(
                new UrAcRole(role), new CsToken(new DefaultCsrfToken("X-CSRF", "_csrf", "токен"))
            ).print(new MdJson()).print().toString(),
            Matchers.is(
                new ObjectMapper().readTree(
                    String.format(
                        """
                        {"user":{"id":1,"role":"%s"},
                        "csrf":{"token":"токен","header":"X-CSRF","parameter":"_csrf"}}
                        """, role
                    )
                ).toString()
            )
        );
    }
}
