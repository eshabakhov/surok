/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.ResultPage;
import com.eshabakhov.surok.UserAccount;
import com.eshabakhov.surok.Users;
import com.eshabakhov.surok.page.ResponsePage;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.LongFunction;
import org.jooq.Record;
import org.jooq.Result;

/**
 * One page of accounts from a global or school collection.
 *
 * @since 0.0.1
 */
final class UsersSelected implements Users {

    /** Complete account collection. */
    private final Users origin;

    /** Selected accounts. */
    private final List<UserAccount> users;

    /** Result pagination. */
    private final ResultPage page;

    /**
     * A page of database rows with local or global account details.
     *
     * @param origin Full collection
     * @param rows Selected rows with total count
     * @param page Requested page
     * @param accounts Account lookup by identifier
     * @checkstyle ParameterNumberCheck (5 lines)
     */
    UsersSelected(
        final Users origin, final Result<Record> rows, final Page page,
        final LongFunction<UserAccount> accounts
    ) {
        this(
            origin, rows.stream().filter(row -> row.get("id") != null).<UserAccount>map(
                row -> new UserAccountListed(
                    accounts.apply(row.get("id", Long.class)), row.get("username", String.class),
                    Arrays.stream(row.get("roles", String[].class))
                        .map(Roles.RoleEnum::valueOf).map(RoleNamed::new).toList()
                )
            ).toList(), new ResponsePage(page, rows.getFirst().get("total", Integer.class))
        );
    }

    /**
     * New school user selection.
     *
     * @param origin Complete membership
     * @param users Accounts on this page
     * @param page Result pagination
     */
    UsersSelected(final Users origin, final List<UserAccount> users, final ResultPage page) {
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
    public Iterable<UserAccount> iterate() {
        return this.users;
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return Users.super.print(media).with(this.page);
    }

    @Override
    public boolean contains(final UserAccount user) {
        return this.origin.contains(user);
    }

    @Override
    public UserAccount identification(final String login) throws Exception {
        return this.origin.identification(login);
    }

    @Override
    public UserAccount identification(final Long id) throws UserNotFoundException {
        return this.origin.identification(id);
    }
}
