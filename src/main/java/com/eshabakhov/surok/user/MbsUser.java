/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.UrAccount;
import java.util.stream.StreamSupport;

/**
 * Schools to which the represented account actually belongs.
 * For example, {@code new MbsUser(admin).print(media)} omits accessible schools
 * where the administrator has no membership.
 *
 * @since 0.0.1
 */
public final class MbsUser implements Printable {

    /** Account whose memberships are represented. */
    private final UrAccount user;

    /**
     * New user memberships.
     *
     * @param user Represented account
     */
    public MbsUser(final UrAccount user) {
        this.user = user;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items(
            "membership", StreamSupport.stream(
                this.user.schools().iterate().spliterator(), false
            ).filter(school -> school.members().contains(this.user))
                .map(school -> new UrMembership(school, this.user)).toList()
        );
    }
}
