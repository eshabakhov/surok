/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.federal.curriculum;

import com.eshabakhov.surok.Media;
import java.util.List;
import java.util.Locale;

/**
 * All study weeks translated for the requested language.
 * For example, {@code new WeeksLocalized(locale).print(media)} prints curriculum form choices.
 *
 * @since 0.0.1
 */
public final class WeeksLocalized implements Weeks {

    /** Requested language. */
    private final Locale locale;

    /**
     * New localized study weeks.
     *
     * @param locale Requested language
     */
    public WeeksLocalized(final Locale locale) {
        this.locale = locale;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items(
            "week", List.of(Curriculum.Week.values()).stream().map(
                week -> new WeekLocalized(week, this.locale)
            ).toList()
        );
    }
}
