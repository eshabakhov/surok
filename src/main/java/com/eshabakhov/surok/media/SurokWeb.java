/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.media;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Surok;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.security.Csrf;

/**
 * Web representation of Surok shared by browser pages.
 *
 * @since 0.0.1
 */
public final class SurokWeb implements Surok {

    /** Current user. */
    private final UserAccount user;

    /** CSRF protection. */
    private final Csrf csrf;

    /**
     * New browser representation.
     *
     * @param user Current user
     * @param csrf CSRF protection
     */
    public SurokWeb(final UserAccount user, final Csrf csrf) {
        this.user = user;
        this.csrf = csrf;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.with("user", this.user).with("csrf", this.csrf);
    }
}
