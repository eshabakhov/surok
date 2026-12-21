/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.media.MediaJson;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Public registration fields of a user who has no account yet.
 * For example, submitted fields can be shown again without exposing credentials.
 *
 * @since 0.0.1
 */
final class UserSignupTest {

    /**
     * Prints empty and submitted public fields without an account identity.
     *
     * @throws Exception If printing fails
     */
    @Test
    void printsRegistrationFieldsWithoutCredentials() throws Exception {
        final MultiValueMap<String, String> fields = new LinkedMultiValueMap<>();
        fields.add("username", "Анна");
        fields.add("email", "anna@example.org");
        fields.add("password", "private-password");
        fields.add("confirmPassword", "private-password");
        MatcherAssert.assertThat(
            "The registration draft lost public fields or exposed account credentials",
            List.of(
                new UserSignup().print(new MediaJson()).print(),
                new UserSignup(fields).print(new MediaJson()).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().put("username", "").put("email", ""),
                JsonNodeFactory.instance.objectNode().put("username", "Анна")
                    .put("email", "anna@example.org")
            )
        );
    }
}
