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
 * Localized level collections preserve their domain elements and JSON array.
 * For example, an untranslated language retains every level with its default title.
 *
 * @since 0.0.1
 */
final class LevelsLocalizedTest {

    /**
     * Prints all levels in the same order for both representations.
     *
     * @param language Requested language
     * @throws Exception If the levels cannot be printed
     */
    @ParameterizedTest
    @ValueSource(strings = {"ru-RU", "en-US", "de-DE"})
    void printsAllLocalizedLevels(final String language) throws Exception {
        final Levels levels = new LevelsLocalized(Locale.forLanguageTag(language));
        MatcherAssert.assertThat(
            "The level collection lost a choice, its title or its representation structure",
            List.of(
                levels.print(new MediaJson()).print().toString(),
                levels.print(new MediaXml("levels")).print()
            ),
            Matchers.contains(
                """
                {"items":[{"code":"PRIMARY","title":"Начальное общее образование"},\
                {"code":"BASIC","title":"Основное общее образование"},\
                {"code":"SECONDARY","title":"Среднее общее образование"}]}\
                """,
                """
                <levels><level code="PRIMARY"><title>Начальное общее образование</title></level>\
                <level code="BASIC"><title>Основное общее образование</title></level>\
                <level code="SECONDARY"><title>Среднее общее образование</title></level></levels>\
                """
            )
        );
    }
}
