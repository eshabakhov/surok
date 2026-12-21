/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.Page;
import com.eshabakhov.surok.ResultPage;
import com.eshabakhov.surok.UrAccount;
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
final class UrsSelected implements Users {

    /** Complete account collection. */
    private final Users origin;

    /** Selected accounts. */
    private final List<UrAccount> users;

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
    UrsSelected(
        final Users origin, final Result<Record> rows, final Page page,
        final LongFunction<UrAccount> accounts
    ) {
        this(
            origin, rows.stream().filter(row -> row.get("id") != null).<UrAccount>map(
                row -> new UrAcListed(
                    accounts.apply(row.get("id", Long.class)), row.get("username", String.class),
                    Arrays.stream(row.get("roles", String[].class))
                        .map(Roles.RoleEnum::valueOf).map(RlNamed::new).toList()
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
    public UrAccount identification(final String login) throws Exception {
        return this.origin.identification(login);
    }

    @Override
    public UrAccount identification(final Long id) throws UserNotFoundException {
        return this.origin.identification(id);
    }
}
