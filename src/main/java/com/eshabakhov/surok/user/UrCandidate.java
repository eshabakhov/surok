/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;

/**
 * Account found by the school enrollment search.
 *
 * @param uid Account identifier
 * @param username Public login
 * @param enrolled Membership in the requested school
 * @since 0.0.1
 */
public record UrCandidate(long uid, String username, boolean enrolled) implements Printable {

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.attribute("id", this.uid).attribute("enrolled", this.enrolled)
            .with("username", this.username);
    }
}
