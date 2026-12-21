/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.filter;

import com.eshabakhov.surok.Filter;
import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

/**
 * Request filters print their own parameters, for example a Cyrillic school name.
 *
 * @since 0.0.1
 */
final class FilterRequestTest {

    @Test
    void printsItsNameAndValueInBothFormats() throws Exception {
        final Filter filter = new FilterRequest("name", "Лицей №37");
        MatcherAssert.assertThat(
            "The filter lost its field name or value in its representation",
            List.of(
                filter.print(new MediaJson()).print().toString(),
                filter.print(new MediaXml("filter")).print()
            ),
            Matchers.contains(
                "{\"name\":\"name\",\"value\":\"Лицей №37\"}",
                "<filter><name>name</name><value>Лицей №37</value></filter>"
            )
        );
    }
}
