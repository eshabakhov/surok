/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Members;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.page.ResponsePage;
import java.util.List;
import java.util.Set;

/**
 * Read-only school membership of one account with specified local roles.
 * For example, a representative director belongs to a school without any database rows.
 *
 * @since 0.0.1
 */
public final class UsersSingle implements Members {

    /** Represented account. */
    private final UserAccount user;

    /**
     * New single-account membership.
     *
     * @param user Represented account
     */
    public UsersSingle(final UserAccount user) {
        this.user = user;
    }

    @Override
    public boolean contains(final UserAccount actor) {
        return this.user.uid() == actor.uid();
    }

    @Override
    public UserAccount add(final UserAccount actor) {
        throw new UnsupportedOperationException("Read-only membership cannot add an account");
    }

    @Override
    public void add(final UserAccount account, final Roles.RoleEnum position) {
        throw new UnsupportedOperationException("Read-only membership cannot enroll an account");
    }

    @Override
    public Iterable<UserAccount> search(final String query) {
        return List.of();
    }

    @Override
    public Users selection(final Set<Roles.RoleEnum> roles, final String login, final Page page) {
        final List<UserAccount> matching;
        if (login.isEmpty()
            && (roles.isEmpty() || roles.stream().anyMatch(this.user.roles()::contains))) {
            matching = List.of(this.user);
        } else {
            matching = List.of();
        }
        return new UsersSelected(
            this, matching.stream().skip((long) (page.offset() - 1) * page.limit())
                .limit(page.limit()).toList(), new ResponsePage(page, matching.size())
        );
    }

    @Override
    public Iterable<UserAccount> iterate() {
        return List.of(this.user);
    }

    @Override
    public UserAccount identification(final String login) {
        throw new UnsupportedOperationException("Representative membership has no account logins");
    }

    @Override
    public UserAccount identification(final Long id) throws UserNotFoundException {
        if (this.user.uid() != id) {
            throw new UserNotFoundException(String.format("User with id=%d not found", id));
        }
        return this.user;
    }

    @Override
    public void remove(final long id) {
        throw new UnsupportedOperationException(
            String.format("Read-only membership cannot remove account %d", id)
        );
    }
}
