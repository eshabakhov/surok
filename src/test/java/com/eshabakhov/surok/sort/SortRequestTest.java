/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.sort;

import com.eshabakhov.surok.Sort;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Request sorting prints its own parameters, including an inactive direction.
 *
 * @since 0.0.1
 */
final class SortRequestTest {

    /**
     * Preserves each sorting direction in both representations.
     *
     * @param direction Sorting direction
     * @throws Exception If printing fails
     */
    @ParameterizedTest
    @EnumSource(Sort.Direction.class)
    void printsItsNameAndDirectionInBothFormats(final Sort.Direction direction) throws Exception {
        final Sort sort = new SortRequest("name", direction);
        MatcherAssert.assertThat(
            "The sort lost its field name or direction in its representation",
            List.of(
                sort.print(new MediaJson()).print().toString(),
                sort.print(new MediaXml("sort")).print()
            ),
            Matchers.contains(
                String.format("{\"name\":\"name\",\"direction\":\"%s\"}", direction),
                String.format("<sort><name>name</name><direction>%s</direction></sort>", direction)
            )
        );
    }
}
