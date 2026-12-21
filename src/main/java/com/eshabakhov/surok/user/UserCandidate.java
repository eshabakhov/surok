/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.UserAccount;

/**
 * Registered account found by the school enrollment search.
 *
 * @since 0.0.1
 */
final class UserCandidate implements UserAccount {

    /** Registered account. */
    private final UserAccount origin;

    /** Login in the selection. */
    private final String username;

    /** Membership at the time of the search. */
    private final boolean enrolled;

    /**
     * New enrollment search result.
     *
     * @param origin Registered account
     * @param username Login
     * @param enrolled Whether the account belongs to the requested school
     */
    UserCandidate(
        final UserAccount origin, final String username, final boolean enrolled
    ) {
        this.origin = origin;
        this.username = username;
        this.enrolled = enrolled;
    }

    @Override
    public UserAccount permit(final String operation) throws Exception {
        this.origin.permit(operation);
        return this;
    }

    @Override
    public UserAccount permit(final String operation, final School school) throws Exception {
        this.origin.permit(operation, school);
        return this;
    }

    @Override
    public Role grant(final Roles.RoleEnum role) throws Exception {
        return this.origin.grant(role);
    }

    @Override
    public void revoke(final long identity) throws Exception {
        this.origin.revoke(identity);
    }

    @Override
    public long uid() {
        return this.origin.uid();
    }

    @Override
    public Account account() {
        return this.origin.account();
    }

    @Override
    public Roles roles() {
        return this.origin.roles();
    }

    @Override
    public Schools schools() {
        return this.origin.schools();
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        return media.attribute("id", this.uid()).attribute("enrolled", this.enrolled)
            .with("username", this.username);
    }
}
