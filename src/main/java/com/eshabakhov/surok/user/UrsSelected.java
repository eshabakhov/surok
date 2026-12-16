/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.ResultPage;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.Users;
import java.util.List;
import java.util.Set;

/**
 * One page of school accounts. Membership operations use the complete collection.
 *
 * @since 0.0.1
 */
final class UrsSelected implements Users {

    /** Complete school membership. */
    private final Users origin;

    /** Selected accounts. */
    private final List<UrAccount> users;

    /** Result pagination. */
    private final ResultPage page;

    /**
     * New school user selection.
     *
     * @param origin Complete membership
     * @param users Accounts on this page
     * @param page Result pagination
     */
    UrsSelected(final Users origin, final List<UrAccount> users, final ResultPage page) {
        this.origin = origin;
        this.users = users;
        this.page = page;
    }

    @Override
    public Users selection(
        final Set<Roles.RoleEnum> roles, final String login, final Page requested
    ) {
        return this.origin.selection(roles, login, requested);
    }

    @Override
    public Iterable<UrAccount> iterate() {
        return this.users;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return Users.super.print(media).with(this.page);
    }

    @Override
    public boolean contains(final UrAccount user) {
        return this.origin.contains(user);
    }

    @Override
    public UrAccount add(final UrAccount user) throws Exception {
        return this.origin.add(user);
    }

    @Override
    public void add(final UrAccount account, final Roles.RoleEnum position) throws Exception {
        this.origin.add(account, position);
    }

    @Override
    public Iterable<UrCandidate> search(final String query) {
        return this.origin.search(query);
    }

    @Override
    public Roles roles(final UrAccount user) {
        return this.origin.roles(user);
    }

    @Override
    public UrAccount register(final String username, final String password, final String email)
        throws Exception {
        return this.origin.register(username, password, email);
    }

    @Override
    public UrAccount identification(final String login) throws Exception {
        return this.origin.identification(login);
    }

    @Override
    public UrAccount identification(final Long id) throws Exception {
        return this.origin.identification(id);
    }

    @Override
    public UrAccount authentication(final String login) throws Exception {
        return this.origin.authentication(login);
    }

    @Override
    public void remove(final Long id) throws Exception {
        this.origin.remove(id);
    }
}
