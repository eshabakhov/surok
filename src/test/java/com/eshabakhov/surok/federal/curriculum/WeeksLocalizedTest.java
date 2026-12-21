/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import java.util.List;
import java.util.Locale;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Localized study weeks preserve domain elements and JSON collection structure.
 * For example, an untranslated language retains the default titles for both weeks.
 *
 * @since 0.0.1
 */
final class WeeksLocalizedTest {

    /**
     * Prints every week in a stable order for both representations.
     *
     * @param language Requested language
     * @throws Exception If the weeks cannot be printed
     */
    @ParameterizedTest
    @ValueSource(strings = {"ru-RU", "en-US", "de-DE"})
    void printsAllLocalizedWeeks(final String language) throws Exception {
        final Weeks weeks = new WeeksLocalized(Locale.forLanguageTag(language));
        MatcherAssert.assertThat(
            "The week collection lost a choice, its title or its representation structure",
            List.of(
                weeks.print(new MediaJson()).print().toString(),
                weeks.print(new MediaXml("weeks")).print()
            ),
            Matchers.contains(
                """
                {"items":[{"code":"FIVE_DAYS","title":"Пятидневная"},\
                {"code":"SIX_DAYS","title":"Шестидневная"}]}\
                """,
                """
                <weeks><week code="FIVE_DAYS"><title>Пятидневная</title></week>\
                <week code="SIX_DAYS"><title>Шестидневная</title></week></weeks>\
                """
            )
        );
    }
}
