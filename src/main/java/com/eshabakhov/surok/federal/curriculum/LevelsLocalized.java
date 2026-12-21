/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.Media;
import java.util.List;
import java.util.Locale;

/**
 * All education levels translated for the requested language.
 * For example, {@code new LevelsLocalized(locale).print(media)} prints curriculum form
 * choices.
 *
 * @since 0.0.1
 */
public final class LevelsLocalized implements Levels {

    /** Requested language. */
    private final Locale locale;

    /**
     * New localized education levels.
     *
     * @param locale Requested language
     */
    public LevelsLocalized(final Locale locale) {
        this.locale = locale;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items(
            "level", List.of(Curriculum.Level.values()).stream().map(
                level -> new LevelLocalized(level, this.locale)
            ).toList()
        );
    }
}
