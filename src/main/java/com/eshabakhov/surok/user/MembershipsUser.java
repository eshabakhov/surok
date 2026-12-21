/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.UserAccount;
import java.util.stream.StreamSupport;

/**
 * Schools to which the represented account actually belongs.
 * For example, {@code new MembershipsUser(admin).print(media)} omits accessible schools
 * where the administrator has no membership.
 *
 * @since 0.0.1
 */
public final class MembershipsUser implements Printable {

    /** Account whose memberships are represented. */
    private final UserAccount user;

    /**
     * New user memberships.
     *
     * @param user Represented account
     */
    public MembershipsUser(final UserAccount user) {
        this.user = user;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items(
            "membership", StreamSupport.stream(
                this.user.schools().iterate().spliterator(), false
            ).filter(school -> school.members().contains(this.user))
                .map(school -> new UserMembership(school, this.user)).toList()
        );
    }
}
