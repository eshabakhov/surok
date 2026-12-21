/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Printable;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.UserAccount;

/**
 * One school and the user's roles in it for a profile representation.
 *
 * @since 0.0.1
 */
public final class UserMembership implements Printable {

    /** School. */
    private final School school;

    /** User. */
    private final UserAccount user;

    /**
     * New membership.
     *
     * @param school School
     * @param user User
     */
    public UserMembership(final School school, final UserAccount user) {
        this.school = school;
        this.user = user;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.with("school", this.school).with("schedules", this.school.schedules())
            .with("roles", this.school.members().identification(this.user.uid()).roles());
    }
}
