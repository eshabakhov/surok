/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.School;
import com.eshabakhov.surok.Schools;
import com.eshabakhov.surok.UserAccount;
import java.util.List;

/**
 * An account in a global or school listing.
 * The listing supplies role names in the same scope as the account.
 *
 * @since 0.0.1
 */
final class UserAccountListed implements UserAccount {

    /** Registered account. */
    private final UserAccount origin;

    /** Login in the selection. */
    private final String username;

    /** Roles in the selected collection. */
    private final List<? extends Role> positions;

    /**
     * New account from a listing.
     *
     * @param origin Registered account
     * @param username Login
     * @param positions Roles in the listing
     */
    UserAccountListed(
        final UserAccount origin, final String username, final List<? extends Role> positions
    ) {
        this.origin = origin;
        this.username = username;
        this.positions = positions;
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
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.attribute("id", this.uid()).with("username", this.username)
            .items("role", this.positions);
    }
}
