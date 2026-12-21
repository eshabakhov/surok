/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum.requirement.input;

import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Test for {@link RequirementInput}.
 *
 * @since 0.0.1
 */
final class RequirementInputTest {

    @Test
    void keepsMediaUnchanged() {
        final MediaRequirementInput media = new MediaRequirementInput().with("existing", "value");
        MatcherAssert.assertThat(
            "Empty input must return the supplied media",
            new RequirementInput().print(media),
            Matchers.sameInstance(media)
        );
    }
}
