/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;

/**
 * User role assignment abstraction.
 *
 * @since 0.0.1
 */
public interface Role extends Printable {

    @Override
    default <T> Media<T> print(final Media<T> media) {
        return media.attribute("uid", this.uid()).with("name", this.name());
    }

    /**
     * User role assignment unique identifier.
     *
     * @return UserRole ID
     */
    long uid();

    /**
     * Role name.
     *
     * @return Role name
     */
    String name();
}
