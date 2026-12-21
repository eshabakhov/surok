/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.media.MediaJson;
import com.eshabakhov.surok.media.MediaXml;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import java.util.Locale;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Localized education levels preserve codes and fall back to the default catalogue.
 * For example, an untranslated language uses the Russian title.
 *
 * @since 0.0.1
 */
final class LevelLocalizedTest {

    /**
     * Verifies titles for the supported and untranslated languages.
     *
     * @param level Education level
     * @param language Requested language
     * @param title Russian title
     */
    @ParameterizedTest
    @CsvSource({
        "PRIMARY, ru-RU, Начальное общее образование",
        "BASIC, ru-RU, Основное общее образование",
        "SECONDARY, ru-RU, Среднее общее образование",
        "PRIMARY, de-DE, Начальное общее образование",
        "BASIC, en-US, Основное общее образование"
    })
    void printsTitlesWithoutChangingCodes(
        final Curriculum.Level level, final String language, final String title
    ) {
        final LevelLocalized localized = new LevelLocalized(
            level, Locale.forLanguageTag(language)
        );
        MatcherAssert.assertThat(
            "The localized education level lost its code or default title",
            List.of(
                localized.print(new MediaJson()).print(),
                localized.print(new MediaXml("level")).print()
            ),
            Matchers.contains(
                JsonNodeFactory.instance.objectNode().put("code", level.name()).put("title", title),
                String.format(
                    "<level code=\"%s\"><title>%s</title></level>", level.name(), title
                )
            )
        );
    }
}
